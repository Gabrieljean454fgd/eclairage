"""Photos → objets relevés (étape B, bureau) : fiches de l'appli + photos natives, rattachement par niveaux, validation humaine.

python -m session2dxf.photos link EXPORT_SESSION [--photos DOSSIER] [--clock-offset APPAREIL=SECONDES] [--synchro DOSSIER] --out photo_links.json
python -m session2dxf.photos validate photo_links.json --out decisions.json     # même écran texte que session2dxf.voice validate
python -m session2dxf.photos apply photo_links.json decisions.json --out photo_links_validated.json
python -m session2dxf PAQUET … --photo-links photo_links_validated.json           # hyperliens objet → photo dans le DXF

EXPORT_SESSION = dossier (ou .zip) de l'export ZIP de l'appli : session.json, derived/trajectory_site.ndjson,
derived/survey_points.ndjson, raw/events.ndjson, media/<photo>.json (+ photos). Aucune modification de l'appli.
La mécanique voice.py (Target, Track, speaker_at, écran de validation) est réutilisée telle quelle ; seul le score est propre aux photos.
"""
from __future__ import annotations

import argparse
import atexit
import json
import math
import shutil
import struct
import sys
import tempfile
import zipfile
from dataclasses import dataclass, field
from datetime import datetime, timedelta, timezone
from pathlib import Path

from .voice import Target, Track, iso_to_s, speaker_at

WINDOW_BEFORE_S = 180.0   # objet posé jusqu'à 180 s avant la photo…
WINDOW_AFTER_S = 20.0     # … ou 20 s après
TIME_ZERO_S = 120.0       # le score temps (2 pts à 0 s) décroît linéairement jusqu'à 0 à 120 s
MAX_DIST_M = 15.0         # photographe-objet : exclu au-delà
CONE_DEG = 35.0
MIN_COMPASS_PRECISION = 2
THRESHOLD = 1.5
MARGIN = 0.5
AMBIG_TIME_S = 20.0       # deux objets posés à moins de 20 s…
AMBIG_DIST_M = 2.0        # … ou à moins de 2 m : toujours « à valider »
BURST_S = 10.0
MONO_MAX_GAP_S = 60.0     # écart maximal entre une photo esclave et le point maître le plus proche (conversion monotone → UTC)
IMAGE_EXT = {".jpg", ".jpeg"}

CERTAIN, PROPOSED, TO_VALIDATE, NONE_, VALIDATED, REJECTED = "certain", "proposé", "à valider", "aucun", "validé", "rejeté"


# ───────────────────────────── EXIF (Python pur, JPEG) ─────────────────────────────

_TYPE_SIZE = {1: 1, 2: 1, 3: 2, 4: 4, 5: 8, 7: 1, 9: 4, 10: 8}


def _ifd(data: bytes, base: int, off: int, e: str) -> dict[int, object]:
    out: dict[int, object] = {}
    try:
        n = struct.unpack_from(e + "H", data, base + off)[0]
        for i in range(n):
            p = base + off + 2 + 12 * i
            tag, typ, cnt = struct.unpack_from(e + "HHI", data, p)
            size = _TYPE_SIZE.get(typ, 0) * cnt
            if size == 0:
                continue
            q = p + 8 if size <= 4 else base + struct.unpack_from(e + "I", data, p + 8)[0]
            raw = data[q:q + size]
            if len(raw) < size:
                continue
            if typ == 2:
                out[tag] = raw.split(b"\0")[0].decode("ascii", "replace")
            elif typ == 3:
                out[tag] = struct.unpack(e + f"{cnt}H", raw)
            elif typ == 4:
                out[tag] = struct.unpack(e + f"{cnt}I", raw)
            elif typ in (5, 10):
                f = "II" if typ == 5 else "ii"
                v = struct.unpack(e + f"{cnt * 2}{f[0]}", raw)
                out[tag] = tuple((v[2 * k] / v[2 * k + 1]) if v[2 * k + 1] else 0.0 for k in range(cnt))
            elif typ == 1 or typ == 7:
                out[tag] = raw
    except struct.error:
        pass
    return out


def read_exif(path: str | Path) -> dict:
    """{'datetime','offset','subsec','orientation','lat','lon','gps_utc'} : seules les clés présentes sont renvoyées."""
    try:
        data = Path(path).read_bytes()
    except OSError:
        return {}
    if data[:2] != b"\xff\xd8":
        return {}
    i = 2
    tiff = None
    while i + 4 <= len(data) and data[i] == 0xFF:
        marker, length = data[i + 1], struct.unpack_from(">H", data, i + 2)[0]
        if marker == 0xE1 and data[i + 4:i + 10] == b"Exif\0\0":
            tiff = i + 10
            break
        if marker == 0xDA:
            break
        i += 2 + length
    if tiff is None or data[tiff:tiff + 2] not in (b"II", b"MM"):
        return {}
    e = "<" if data[tiff:tiff + 2] == b"II" else ">"
    ifd0 = _ifd(data, tiff, struct.unpack_from(e + "I", data, tiff + 4)[0], e)
    ex = _ifd(data, tiff, ifd0[0x8769][0], e) if 0x8769 in ifd0 else {}
    gps = _ifd(data, tiff, ifd0[0x8825][0], e) if 0x8825 in ifd0 else {}
    r: dict = {}
    if 0x0112 in ifd0:
        r["orientation"] = ifd0[0x0112][0]
    dt = ex.get(0x9003) or ex.get(0x9004) or ifd0.get(0x0132)
    if isinstance(dt, str):
        r["datetime"] = dt.strip()
    for tag in (0x9011, 0x9010):
        if isinstance(ex.get(tag), str) and ex[tag].strip():
            r["offset"] = ex[tag].strip()
            break
    if isinstance(ex.get(0x9291), str) and ex[0x9291].strip().isdigit():
        r["subsec"] = ex[0x9291].strip()

    def deg(v, ref):
        if not isinstance(v, tuple) or len(v) != 3:
            return None
        x = v[0] + v[1] / 60 + v[2] / 3600
        return -x if ref in ("S", "W") else x
    la, lo = deg(gps.get(2), gps.get(1)), deg(gps.get(4), gps.get(3))
    if la is not None and lo is not None:
        r["lat"], r["lon"] = la, lo
    if isinstance(gps.get(29), str) and isinstance(gps.get(7), tuple) and len(gps[7]) == 3:
        try:
            d = datetime.strptime(gps[29].strip(), "%Y:%m:%d").replace(tzinfo=timezone.utc)
            h, m, s = gps[7]
            r["gps_utc"] = (d + timedelta(hours=h, minutes=m, seconds=s)).timestamp()
        except ValueError:
            pass
    return r


def exif_time(exif: dict, utc_offset_h: float | None) -> tuple[float | None, str]:
    """(epoch UTC, « fiable » | « fuseau supposé » | « fuseau inconnu ») ; None si pas de date."""
    if "datetime" not in exif:
        return None, "sans date"
    try:
        naive = datetime.strptime(exif["datetime"], "%Y:%m:%d %H:%M:%S")
    except ValueError:
        return None, "date illisible"
    sub = float("0." + exif["subsec"]) if exif.get("subsec") else 0.0
    off = exif.get("offset")
    if off and len(off) >= 6 and off[0] in "+-" and off[3] == ":":
        try:
            sign = 1 if off[0] == "+" else -1
            tz = timezone(sign * timedelta(hours=int(off[1:3]), minutes=int(off[4:6])))
            return naive.replace(tzinfo=tz).timestamp() + sub, "fiable"
        except ValueError:
            pass
    if "gps_utc" in exif:  # fuseau déduit de l'heure GPS (arrondi au quart d'heure)
        as_utc = naive.replace(tzinfo=timezone.utc).timestamp()
        return as_utc - round((as_utc - exif["gps_utc"]) / 900.0) * 900.0 + sub, "fiable"
    if utc_offset_h is not None:
        return naive.replace(tzinfo=timezone(timedelta(hours=utc_offset_h))).timestamp() + sub, "fuseau supposé"
    return naive.replace(tzinfo=timezone.utc).timestamp() + sub, "fuseau inconnu"


# ───────────────────────────── lecture de la session ─────────────────────────────

@dataclass
class Photo:
    name: str
    path: str | None = None            # fichier image trouvé (relatif à la session ou chemin donné)
    t: float | None = None             # epoch s, horloge de l'appareil d'origine
    device: str | None = None          # None = photo native sans fiche
    t_mono_ns: int | None = None
    cap_deg: float | None = None
    precision_boussole: int | None = None
    objet_lie: str | None = None
    reliable: bool = True              # heure fiable ?
    time_source: str = "fiche"
    notes: list[str] = field(default_factory=list)
    exif: dict = field(default_factory=dict)
    # renseignés par l'étape d'horloge
    t_common: float | None = None
    clock: str = "inconnue"            # maître | décalage | inconnue


@dataclass
class Session:
    root: Path
    device: str | None
    objects: list[Target]
    tracks: list[Track]
    mono_utc: list[tuple[int, int, str | None]]   # (monotonicNs, utcEpochMs, timeBaseId) de la trajectoire maître
    root_of: dict[str, str]
    extracted: bool = False   # lu depuis un .zip : les fichiers vivent dans un dossier temporaire


def _root_dir(path: Path) -> Path:
    if path.is_file() and zipfile.is_zipfile(path):
        tmp = Path(tempfile.mkdtemp(prefix="lumisite_photos_"))
        atexit.register(shutil.rmtree, tmp, True)
        with zipfile.ZipFile(path) as z:
            z.extractall(tmp)
        path = tmp
    if (path / "session.json").exists():
        return path
    for c in path.iterdir():
        if c.is_dir() and (c / "session.json").exists():
            return c
    raise FileNotFoundError(f"session.json introuvable dans {path}")


def _ndjson(path: Path) -> list[dict]:
    out = []
    if path.exists():
        for line in path.read_text(encoding="utf-8", errors="replace").splitlines():
            try:
                out.append(json.loads(line))
            except ValueError:
                pass
    return out


def load_session(path: str | Path) -> Session:
    root = _root_dir(Path(path))
    meta = json.loads((root / "session.json").read_text(encoding="utf-8"))
    device = ((meta.get("session") or {}).get("device") or {}).get("id")
    parent: dict[str, str] = {}
    for e in _ndjson(root / "raw" / "events.ndjson"):
        if e.get("type") == "survey" and e.get("supersedes"):
            parent[e["id"]] = e["supersedes"]

    def root_of(i: str) -> str:
        seen = set()
        while i in parent and i not in seen:
            seen.add(i); i = parent[i]
        return i
    ids = {i: root_of(i) for i in set(parent) | set(parent.values())}
    objects = []
    for p in _ndjson(root / "derived" / "survey_points.ndjson"):
        s = p.get("site")
        if not s or p.get("utcEpochMs") is None:
            continue
        objects.append(Target(root_of(p["surveyEventId"]), p.get("dxfBlock") or p.get("kind") or "?", p["utcEpochMs"] / 1000.0, s["e"], s["n"]))
    traj = _ndjson(root / "derived" / "trajectory_site.ndjson")
    tracks = [Track(t["utcEpochMs"] / 1000.0, t["site"]["e"], t["site"]["n"]) for t in traj if t.get("site")]
    mono = [(t["monotonicNs"], t["utcEpochMs"], t.get("timeBaseId")) for t in traj if "monotonicNs" in t]
    return Session(root, device, objects, tracks, mono, ids, extracted=Path(path).is_file())


def _file_ref(f: Path, session: Session) -> str:
    """Chemin absolu d'une photo ; pour un export lu depuis un .zip (dossier temporaire supprimé) : media/<nom>, relatif à l'archive."""
    if session.extracted and f.parent == session.root / "media":
        return f"media/{f.name}"
    return str(f.resolve())


def read_photos(session: Session, photos_dir: str | Path | None = None, exif_utc_offset_h: float | None = None) -> list[Photo]:
    """Fiches media/<photo>.json de l'appli + photos natives (media/ et dossier fourni). Une fiche et son JPEG sont réunis par le nom de fichier."""
    sidecars: dict[str, dict] = {}
    files: dict[str, Path] = {}
    media = session.root / "media"
    for folder in [media, Path(photos_dir)] if photos_dir else [media]:  # fiches et photos d'un esclave : même lecture que celles du maître
        if not folder.is_dir():
            continue
        for j in sorted(folder.glob("*.json")):
            try:
                d = json.loads(j.read_text(encoding="utf-8"))
            except ValueError:
                continue
            if isinstance(d, dict) and "photo" in d:
                sidecars.setdefault(Path(d["photo"]).name.lower(), d)
        for f in sorted(folder.iterdir()):
            if f.suffix.lower() in IMAGE_EXT:
                files.setdefault(f.name.lower(), f)
    out = []
    for key in sorted(set(sidecars) | set(files)):
        sc, f = sidecars.get(key), files.get(key)
        ph = Photo(name=(f.name if f else Path(sc["photo"]).name), path=_file_ref(f, session) if f else None)
        ph.exif = read_exif(f) if f else {}
        et, quality = exif_time(ph.exif, exif_utc_offset_h)
        if sc:
            ph.device = sc.get("device_id")
            ph.t_mono_ns = sc.get("t_mono_ns")
            ph.cap_deg, ph.precision_boussole, ph.objet_lie = sc.get("cap_deg"), sc.get("precision_boussole"), sc.get("objet_lie")
            if sc.get("heure_utc"):
                ph.t, ph.time_source = iso_to_s(sc["heure_utc"]), "fiche"
        if ph.t is None and et is not None:
            ph.t, ph.time_source = et, f"EXIF ({quality})"
            ph.reliable = quality != "fuseau inconnu"
            if not ph.reliable:
                ph.notes.append("heure EXIF sans fuseau (OffsetTime/GPS absents) : heure peu fiable")
        elif ph.t is None and f is not None:
            ph.t, ph.time_source, ph.reliable = f.stat().st_mtime, "date du fichier", False
            ph.notes.append("pas d'EXIF : heure du fichier, peu fiable")
        if ph.t is None:
            ph.reliable = False
            ph.notes.append("aucune heure")
        out.append(ph)
    return out


# ───────────────────────────── horloge ─────────────────────────────

def read_synchro(path: str | Path) -> dict:
    """synchro_header.json (SynchroArchive) d'un esclave → {deviceId, offset_ns, timeBaseId}. offset_ns = monotone_esclave − monotone_maître
    (ClockAlign.sample : ((slaveRx − masterTx) + (slaveTx − masterRx)) / 2, renvoyé à l'esclave par ClockInfo) ; time_base = celle de l'esclave."""
    p = Path(path)
    p = p / "synchro_header.json" if p.is_dir() else p
    h = json.loads(p.read_text(encoding="utf-8"))
    return {"device": h.get("deviceId"), "offset_ns": h.get("clockOffsetNs"), "time_base": h.get("timeBaseId"), "role": h.get("role")}


def apply_clocks(photos: list[Photo], session: Session, utc_offsets_s: dict[str, float], synchro: list[dict]) -> None:
    """Ramène chaque photo à l'horloge du maître (celle de la trajectoire et des objets).
    1. appareil de la session : aucun décalage (même horloge que la trajectoire) ;
    2. --clock-offset APPAREIL=S (domaine UTC, ex. chirps) : ajouté à l'heure ; « natif » = photos sans fiche ;
    3. --synchro (esclave) : décalage MONOTONE (esclave − maître) → t_mono_ns de la fiche − décalage, puis conversion en UTC par la trajectoire du maître ;
    sinon horloge inconnue : la photo ne peut être que « à valider »."""
    by_dev = {s["device"]: s for s in synchro if s.get("device") and s.get("offset_ns") is not None}
    for ph in photos:
        if ph.t is None:
            continue
        key = ph.device or "natif"
        if ph.device is not None and ph.device == session.device:
            ph.t_common, ph.clock = ph.t, "maître"
        elif key in utc_offsets_s:
            ph.t_common, ph.clock = ph.t + utc_offsets_s[key], "décalage"
        elif ph.device in by_dev and ph.t_mono_ns is not None and session.mono_utc:
            s = by_dev[ph.device]
            m = ph.t_mono_ns - s["offset_ns"]  # offsetNs = esclave − maître (ClockAlign.sample, NearbyMesh.kt) ; sa timeBaseId est celle de l'esclave
            near = min(session.mono_utc, key=lambda p: abs(p[0] - m))
            if abs(near[0] - m) / 1e9 > MONO_MAX_GAP_S:
                ph.t_common = ph.t
                ph.notes.append(f"photo à plus de {MONO_MAX_GAP_S:.0f} s de la trajectoire du maître : conversion monotone impossible")
            else:
                ph.t_common, ph.clock = (near[1] + (m - near[0]) / 1e6) / 1000.0, "décalage"
        else:
            ph.t_common = ph.t
            ph.notes.append("horloge inconnue : aucun décalage pour cet appareil (--clock-offset / --synchro)")


# ───────────────────────────── rattachement ─────────────────────────────

def score_photo(t: float, cap: float | None, prec: int | None, obj: Target, tracks: list[Track]) -> tuple[float | None, list[str]]:
    dt = obj.t - t
    if not (-WINDOW_BEFORE_S <= dt <= WINDOW_AFTER_S):
        return None, []
    st = max(0.0, 2.0 * (1.0 - abs(dt) / TIME_ZERO_S))
    why = [f"posé {abs(dt):.0f} s {'avant' if dt < 0 else 'après'} la photo (+{st:.2f})"]
    s = st
    sp = speaker_at(tracks, t)
    if sp is None:
        why.append("pas de trajectoire à cette heure : distance et cap non évalués")
        return s, why
    d = math.hypot(obj.x - sp.x, obj.y - sp.y)
    if d > MAX_DIST_M:
        return None, []
    sd = 1.0 - d / MAX_DIST_M
    s += sd
    why.append(f"photographe à {d:.1f} m (+{sd:.2f})")
    if cap is not None and prec is not None and prec >= MIN_COMPASS_PRECISION:
        bearing = math.degrees(math.atan2(obj.x - sp.x, obj.y - sp.y)) % 360
        gap = abs(bearing - cap) % 360
        if min(gap, 360 - gap) <= CONE_DEG:
            s += 0.5
            why.append("cap dans ±35° (+0.50)")
    return s, why


def _decide(t: float | None, cap, prec, objects: list[Target], tracks: list[Track]) -> dict:
    cands = []
    if t is not None:
        for o in objects:
            sc, why = score_photo(t, cap, prec, o, tracks)
            if sc is not None:
                cands.append((o, sc, why))
    cands.sort(key=lambda c: -c[1])
    res = {"candidats": [{"objet": o.id, "score": round(sc, 3)} for o, sc, _ in cands[:5]], "objet": None, "score": None, "raisons": []}
    if not cands:
        res["niveau"] = NONE_
        res["raisons"] = ["aucun objet posé dans la fenêtre (−180 s / +20 s) et à moins de 15 m"]
        return res
    top, sc, why = cands[0]
    res["score"], res["raisons"] = round(sc, 3), why
    ambiguous = False
    for o, _, _ in cands[1:]:
        if abs(o.t - top.t) < AMBIG_TIME_S:
            ambiguous = True; res["raisons"].append(f"objet {o.id} posé à moins de {AMBIG_TIME_S:.0f} s")
        elif math.hypot(o.x - top.x, o.y - top.y) < AMBIG_DIST_M:
            ambiguous = True; res["raisons"].append(f"objet {o.id} à moins de {AMBIG_DIST_M:.0f} m")
    if len(cands) > 1 and sc - cands[1][1] < MARGIN:
        ambiguous = True; res["raisons"].append(f"écart avec le 2e candidat < {MARGIN}")
    if sc >= THRESHOLD and not ambiguous:
        res["niveau"], res["objet"] = PROPOSED, top.id
    else:
        res["niveau"] = TO_VALIDATE
        if sc < THRESHOLD:
            res["raisons"].append(f"score < {THRESHOLD}")
    return res


def link(photos: list[Photo], session: Session) -> dict:
    """Résultat complet : liens, objets sans photo, photos sans objet."""
    known = {o.id for o in session.objects}
    ordered = sorted(photos, key=lambda p: (p.device or "", p.t_common if p.t_common is not None else math.inf, p.name))
    groups: dict[str, tuple[str, bool]] = {}
    principal: dict[str, Photo] = {}
    n, prev = 0, None
    for ph in ordered:
        if prev is None or prev.device != ph.device or prev.t_common is None or ph.t_common is None or ph.t_common - prev.t_common >= BURST_S:
            n += 1
            groups[ph.name] = (f"g{n}", True)
            principal[f"g{n}"] = ph
        else:
            groups[ph.name] = (f"g{n}", False)
        prev = ph
    results: dict[str, dict] = {}

    def own(ph: Photo) -> dict:
        if ph.objet_lie:
            root = session.root_of.get(ph.objet_lie, ph.objet_lie)
            if root in known:
                return {"objet": root, "niveau": CERTAIN, "score": None, "raisons": ["objet_lie de la fiche de l'appli"], "candidats": []}
            r = _decide(ph.t_common, ph.cap_deg, ph.precision_boussole, session.objects, session.tracks)
            r["raisons"].insert(0, f"objet_lie « {ph.objet_lie} » absent des points relevés")
            r["niveau"], r["objet"] = TO_VALIDATE, None
            return r
        r = _decide(ph.t_common, ph.cap_deg, ph.precision_boussole, session.objects, session.tracks)
        forced = []
        if ph.t_common is None:
            forced.append("aucune heure")
        if ph.clock == "inconnue":
            forced.append("horloge de l'appareil inconnue (aucun étalon ni décalage)")
        if not ph.reliable:
            forced.append("heure peu fiable")
        if forced and r["niveau"] in (PROPOSED, NONE_):  # une horloge ou une heure douteuse ne prouve pas l'absence d'objet
            r["niveau"], r["objet"] = TO_VALIDATE, None
        r["raisons"] += forced
        return r

    for ph in ordered:
        g, first = groups[ph.name]
        r = own(ph) if (first or ph.objet_lie) else None
        inherited = r is None
        if inherited:
            p = results[principal[g].name]
            r = {"objet": p["objet"], "niveau": PROPOSED if p["niveau"] == CERTAIN else p["niveau"], "score": p["score"],
                 "raisons": [f"rafale < {BURST_S:.0f} s : suit la photo principale {principal[g].name}"] + p["raisons"], "candidats": p["candidats"]}
        r.update(photo=ph.name, chemin=ph.path, groupe=g, principale=first, herite=inherited, horloge=ph.clock, heure_fiable=ph.reliable,
                 heure_commune_utc=None if ph.t_common is None else datetime.fromtimestamp(ph.t_common, timezone.utc).isoformat(),
                 source_heure=ph.time_source, notes=ph.notes)
        results[ph.name] = r
    liens = [results[p.name] for p in ordered]
    seen = {l["objet"] for l in liens if l["objet"]} | {c["objet"] for l in liens for c in l["candidats"]}
    return {"schema": "lumisite-photo-links/1", "appareil_maitre": session.device, "liens": liens, "objets": sorted(known),
            "objets_sans_photo": sorted(known - seen), "photos_sans_objet": [l["photo"] for l in liens if l["niveau"] == NONE_ and not l["objet"]]}


# ───────────────────────────── validation humaine ─────────────────────────────

def validation_proposals(result: dict) -> list[dict]:
    """Mêmes champs que voice.propose : voice validate les lit sans modification."""
    return [{"segment_id": l["photo"], "t": l["heure_commune_utc"], "text": f"photo {l['photo']} ({l['groupe']})", "extracted": {},
             "status": l["niveau"], "object_id": l["objet"], "raisons": l["raisons"],
             "candidates": [{"id": c["objet"], "block": "", "score": c["score"]} for c in l["candidats"]]}
            for l in result["liens"] if l["niveau"] in (PROPOSED, TO_VALIDATE) and not l.get("herite")]  # les membres d'une rafale suivent leur principale


def apply_decisions(result: dict, decisions: list[dict]) -> dict:
    """accept / correct → validé (objet proposé ou donné) ; reassign → validé (objet choisi) ; reject → rejeté. Une photo sans décision reste telle quelle."""
    by = {l["photo"]: l for l in result["liens"]}
    out = json.loads(json.dumps(result))
    new = {l["photo"]: l for l in out["liens"]}
    for d in decisions:
        l = by.get(d["segment_id"])
        if l is None:
            continue
        t = new[l["photo"]]
        if d["action"] == "reject":
            t.update(objet=None, niveau=REJECTED)
            continue
        oid = d.get("object_id") if d["action"] == "reassign" else d.get("object_id") or l.get("objet")
        if not oid:
            raise ValueError(f"photo {l['photo']} : « {d['action']} » sans objet (niveau « {l['niveau']} ») : choisissez l'objet avec « réattribuer »")
        if oid not in result["objets"]:
            raise ValueError(f"photo {l['photo']} : objet {oid} absent de la session")
        t.update(objet=oid, niveau=VALIDATED)
        t["raisons"] = t["raisons"] + [f"validé par l'opérateur ({d['action']})"]
    decided = {d["segment_id"] for d in decisions}
    head = {l["groupe"]: l for l in out["liens"] if l["principale"]}
    for l in out["liens"]:  # la décision sur la principale s'étend aux membres de la rafale sans décision propre
        p = head.get(l["groupe"])
        if l.get("herite") and l["photo"] not in decided and p and p["niveau"] in (VALIDATED, REJECTED):
            l.update(objet=p["objet"], niveau=p["niveau"], raisons=l["raisons"] + [f"décision de la photo principale {p['photo']} étendue à la rafale"])
    out["photos_sans_objet"] = [l["photo"] for l in out["liens"] if l["niveau"] in (NONE_, REJECTED) and not l["objet"]]
    linked = {l["objet"] for l in out["liens"] if l["objet"]}
    out["objets_sans_photo"] = sorted(set(out["objets"]) - linked - {c["objet"] for l in out["liens"] if l["niveau"] not in (VALIDATED, REJECTED) for c in l["candidats"]})
    return out


def links_for_dxf(result: dict, include_proposed: bool = False) -> dict[str, list[dict]]:
    """objet → liens retenus pour le DXF : certain et validé (+ proposé si demandé). Une photo secondaire de rafale suit son objet."""
    ok = {CERTAIN, VALIDATED} | ({PROPOSED} if include_proposed else set())
    out: dict[str, list[dict]] = {}
    for l in result["liens"]:
        if l["niveau"] in ok and l["objet"]:
            out.setdefault(l["objet"], []).append(l)
    return out


# ───────────────────────────── CLI ─────────────────────────────

def _parse_offsets(items: list[str] | None) -> dict[str, float]:
    out = {}
    for it in items or []:
        k, _, v = it.rpartition("=")
        if not k:
            raise SystemExit(f"--clock-offset attend APPAREIL=SECONDES (reçu « {it} »)")
        out[k] = float(v)
    return out


def main(argv=None) -> int:
    ap = argparse.ArgumentParser(prog="session2dxf.photos")
    sub = ap.add_subparsers(dest="cmd", required=True)
    a = sub.add_parser("link")
    a.add_argument("session", help="export ZIP de l'appli (dossier ou .zip) : session.json, derived/, media/")
    a.add_argument("--photos", help="dossier de photos natives supplémentaires (lues par EXIF)")
    a.add_argument("--clock-offset", action="append", metavar="APPAREIL=S",
                   help="secondes à ajouter à l'heure de l'appareil pour obtenir celle du maître (« natif » = photos sans fiche) ; répétable")
    a.add_argument("--synchro", action="append", help="synchro_header.json (ou son dossier) d'un esclave : décalage monotone appliqué via t_mono_ns")
    a.add_argument("--exif-utc-offset-h", type=float, help="fuseau des EXIF sans OffsetTime (heures, ex. 2) ; sans lui ces photos restent peu fiables")
    a.add_argument("--out", required=True)
    b = sub.add_parser("validate"); b.add_argument("links"); b.add_argument("--out", required=True)
    c = sub.add_parser("apply"); c.add_argument("links"); c.add_argument("decisions"); c.add_argument("--out", required=True)
    args = ap.parse_args(argv)
    if args.cmd == "link":
        ses = load_session(args.session)
        photos = read_photos(ses, args.photos, args.exif_utc_offset_h)
        apply_clocks(photos, ses, _parse_offsets(args.clock_offset), [read_synchro(s) for s in args.synchro or []])
        if not ses.tracks:
            print("aucune trajectoire (derived/trajectory_site.ndjson) : distance et cap inactifs", file=sys.stderr)
        res = link(photos, ses)
        Path(args.out).write_text(json.dumps(res, ensure_ascii=False, indent=1), encoding="utf-8")
        from collections import Counter
        print(json.dumps(dict(Counter(l["niveau"] for l in res["liens"])), ensure_ascii=False), file=sys.stderr)
    elif args.cmd == "validate":
        from . import voice
        res = json.loads(Path(args.links).read_text(encoding="utf-8"))
        tmp = Path(tempfile.mkdtemp(prefix="lumisite_photos_"))
        try:
            (tmp / "p.json").write_text(json.dumps(validation_proposals(res), ensure_ascii=False), encoding="utf-8")
            voice.main(["validate", str(tmp / "p.json"), "--out", args.out])
        finally:
            shutil.rmtree(tmp, True)
    else:
        res = apply_decisions(json.loads(Path(args.links).read_text(encoding="utf-8")), json.loads(Path(args.decisions).read_text(encoding="utf-8")))
        Path(args.out).write_text(json.dumps(res, ensure_ascii=False, indent=1), encoding="utf-8")
    return 0


if __name__ == "__main__":
    sys.exit(main())
