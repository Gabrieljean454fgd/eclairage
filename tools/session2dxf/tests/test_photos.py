"""Photos → objets : données synthétiques uniquement (aucune donnée de chantier)."""
import json
import os
import struct
from pathlib import Path

import pytest

from helpers import SBC, feature, make_package, make_template
from session2dxf import photos

T0 = 1_700_000_000  # époque synthétique
ISO = "%Y-%m-%dT%H:%M:%SZ"


def iso(t):
    from datetime import datetime, timezone
    return datetime.fromtimestamp(t, timezone.utc).strftime(ISO)


# ── JPEG minimal avec EXIF (little-endian) ──
def _ifd(entries, start):
    """entries : [(tag, type, count, bytes)] → octets de l'IFD placé à `start`."""
    entries = sorted(entries)
    table = struct.pack(E + "H", len(entries))
    extra = b""
    base = start + 2 + 12 * len(entries) + 4
    for tag, typ, cnt, data in entries:
        if len(data) <= 4:
            table += struct.pack(E + "HHI", tag, typ, cnt) + data.ljust(4, b"\0")
        else:
            table += struct.pack(E + "HHII", tag, typ, cnt, base + len(extra))
            extra += data + (b"\0" if len(data) % 2 else b"")
    return table + struct.pack(E + "I", 0) + extra


def _ascii(s):
    d = s.encode() + b"\0"
    return (2, len(d), d)


def _rat(vals):
    return (5, len(vals), b"".join(struct.pack(E + "II", int(round(v * 1000)), 1000) for v in vals))


E = "<"


def jpeg(path, dt=None, offset=None, orientation=None, gps=None, gps_utc=None, big=False):
    """gps = (lat, lon) ; gps_utc = (« YYYY:MM:DD », h, m, s) ; big = EXIF « MM » (gros-boutiste)."""
    global E
    E = ">" if big else "<"
    try:
        _jpeg(path, dt, offset, orientation, gps, gps_utc)
    finally:
        E = "<"


def _jpeg(path, dt, offset, orientation, gps, gps_utc):
    ex = []
    if dt:
        t = _ascii(dt); ex.append((0x9003, t[0], t[1], t[2]))
    if offset:
        t = _ascii(offset); ex.append((0x9011, t[0], t[1], t[2]))
    gp = []
    if gps:
        gp += [(1, 2, 2, b"N\0" if gps[0] >= 0 else b"S\0"), (3, 2, 2, b"E\0" if gps[1] >= 0 else b"W\0")]
        for tag, v in ((2, abs(gps[0])), (4, abs(gps[1]))):
            d = int(v); m = int((v - d) * 60); s = (v - d - m / 60) * 3600
            gp.append((tag, *_rat([d, m, s])))
    if gps_utc:
        t = _ascii(gps_utc[0]); gp.append((29, t[0], t[1], t[2]))
        gp.append((7, *_rat(list(gps_utc[1:]))))
    ifd0, ptrs = [], {}
    if orientation:
        ifd0.append((0x0112, 3, 1, struct.pack(E + "H", orientation)))
    # mise en page : IFD0 puis Exif puis GPS ; tailles calculées en deux passes
    def build(off_ex, off_gps):
        e0 = list(ifd0)
        if ex:
            e0.append((0x8769, 4, 1, struct.pack(E + "I", off_ex)))
        if gp:
            e0.append((0x8825, 4, 1, struct.pack(E + "I", off_gps)))
        return e0
    b0 = _ifd(build(0, 0), 8)
    bex = _ifd(ex, 8 + len(b0)) if ex else b""
    off_gps = 8 + len(b0) + len(bex)
    b0 = _ifd(build(8 + len(b0), off_gps), 8)
    bex = _ifd(ex, 8 + len(b0)) if ex else b""
    bgps = _ifd(gp, 8 + len(b0) + len(bex)) if gp else b""
    tiff = (b"MM\0*" if E == ">" else b"II*\0") + struct.pack(E + "I", 8) + b0 + bex + bgps
    app1 = b"Exif\0\0" + tiff
    Path(path).write_bytes(b"\xff\xd8" + b"\xff\xe1" + struct.pack(">H", len(app1) + 2) + app1 + b"\xff\xd9")


def jpeg_without_exif(path):
    Path(path).write_bytes(b"\xff\xd8\xff\xd9")


# ── session synthétique (export ZIP de l'appli) ──
def make_session(root: Path, objects, track=None, device="dev-m", events=()):
    """objects = [(id, t_s, e, n)] ; track = [(t_s, e, n)] ; events = lignes raw/events.ndjson (supersedes)."""
    (root / "derived").mkdir(parents=True); (root / "raw").mkdir(); (root / "media").mkdir()
    (root / "session.json").write_text(json.dumps({"format": "lumisite.session", "session": {"id": "s", "device": {"id": device}}}), encoding="utf-8")
    (root / "derived" / "survey_points.ndjson").write_text("".join(json.dumps(
        {"surveyEventId": i, "kind": "LUMINAIRE", "monotonicNs": int((t - T0) * 1e9) + 5_000_000_000, "utcEpochMs": int(t * 1000), "site": {"e": e, "n": n, "u": 0.0}, "dxfBlock": "spot"}) + "\n"
        for i, t, e, n in objects), encoding="utf-8")
    (root / "derived" / "trajectory_site.ndjson").write_text("".join(json.dumps(
        {"monotonicNs": int((t - T0) * 1e9) + 5_000_000_000, "utcEpochMs": int(t * 1000), "timeBaseId": "tb-1", "site": {"e": e, "n": n, "u": 0.0}, "tracking": "TRACKING"}) + "\n"
        for t, e, n in (track or [])), encoding="utf-8")
    (root / "raw" / "events.ndjson").write_text("".join(json.dumps(e) + "\n" for e in events), encoding="utf-8")
    return root


def sidecar(root, name, t=None, device="dev-m", folder="media", **kw):
    d = {"photo": f"media/{name}", "device_id": device, **kw}
    if t is not None:
        d["heure_utc"] = iso(t)
    (root / folder).mkdir(exist_ok=True)
    (root / folder / (name + ".json")).write_text(json.dumps(d), encoding="utf-8")
    jpeg_without_exif(root / folder / name)


def run_link(root, **kw):
    ses = photos.load_session(root)
    ph = photos.read_photos(ses, kw.get("photos_dir"), kw.get("exif_utc_offset_h"))
    photos.apply_clocks(ph, ses, kw.get("offsets", {}), kw.get("synchro", []))
    res = photos.link(ph, ses)
    return {l["photo"]: l for l in res["liens"]}, res


def walk(t0, n=400, e=0.0, nn=0.0):
    return [(t0 + i, e, nn) for i in range(n)]


# ── EXIF ──
def test_exif_reader_time_gps_orientation(tmp_path):
    jpeg(tmp_path / "a.jpg", dt="2026:03:04 10:20:30", offset="+02:00", orientation=6, gps=(10.5, -20.25))
    x = photos.read_exif(tmp_path / "a.jpg")
    assert x["orientation"] == 6 and abs(x["lat"] - 10.5) < 1e-3 and abs(x["lon"] + 20.25) < 1e-3
    t, q = photos.exif_time(x, None)
    assert q == "fiable" and iso(t) == "2026-03-04T08:20:30Z"


def test_exif_without_timezone_is_unreliable_unless_declared_or_gps(tmp_path):
    jpeg(tmp_path / "a.jpg", dt="2026:03:04 10:20:30")
    x = photos.read_exif(tmp_path / "a.jpg")
    assert photos.exif_time(x, None)[1] == "fuseau inconnu"
    assert photos.exif_time(x, 1.0) == (photos.exif_time(x, 1.0)[0], "fuseau supposé")
    jpeg(tmp_path / "b.jpg", dt="2026:03:04 10:20:30", gps_utc=("2026:03:04", 8, 20, 30))
    t, q = photos.exif_time(photos.read_exif(tmp_path / "b.jpg"), None)
    assert q == "fiable" and iso(t) == "2026-03-04T08:20:30Z"


# ── rattachement ──
def test_certain_through_objet_lie_even_for_a_revised_object(tmp_path):
    ev = [{"type": "survey", "id": "s1"}, {"type": "survey", "id": "s1b", "supersedes": "s1"}]
    make_session(tmp_path, [("s1b", T0, 0, 3)], walk(T0 - 50), events=ev)
    sidecar(tmp_path, "p.jpg", T0 + 900, objet_lie="s1")  # très loin dans le temps : objet_lie suffit
    r, res = run_link(tmp_path)
    assert r["p.jpg"]["niveau"] == "certain" and r["p.jpg"]["objet"] == "s1" and "s1" not in res["objets_sans_photo"]


def test_unknown_objet_lie_goes_to_validation(tmp_path):
    make_session(tmp_path, [("o1", T0, 0, 3)], walk(T0 - 50))
    sidecar(tmp_path, "p.jpg", T0 + 5, objet_lie="zzz")
    r, _ = run_link(tmp_path)
    assert r["p.jpg"]["niveau"] == "à valider" and r["p.jpg"]["objet"] is None and "absent" in r["p.jpg"]["raisons"][0]


def test_proposed_score_and_reasons(tmp_path):
    make_session(tmp_path, [("o1", T0, 0, 3)], walk(T0 - 50))
    sidecar(tmp_path, "p.jpg", T0 + 10, cap_deg=10.0, precision_boussole=3)
    l = run_link(tmp_path)[0]["p.jpg"]
    assert l["niveau"] == "proposé" and l["objet"] == "o1"
    assert abs(l["score"] - (2 * (1 - 10 / 120) + (1 - 3 / 15) + 0.5)) < 1e-3
    assert any("cap" in x for x in l["raisons"])


def test_compass_ignored_when_precision_low_and_distance_excludes(tmp_path):
    make_session(tmp_path, [("near", T0, 0, 3), ("far", T0, 0, 40)], walk(T0 - 50))
    sidecar(tmp_path, "p.jpg", T0 + 10, cap_deg=0.0, precision_boussole=1)
    l = run_link(tmp_path)[0]["p.jpg"]
    assert l["objet"] == "near" and not any("cap" in x for x in l["raisons"]) and [c["objet"] for c in l["candidats"]] == ["near"]


def test_window_boundaries(tmp_path):
    make_session(tmp_path, [("late", T0 + 25, 0, 3), ("old", T0 - 200, 0, 3)], walk(T0 - 300, 700))
    sidecar(tmp_path, "p.jpg", T0)
    l, res = run_link(tmp_path)
    assert l["p.jpg"]["niveau"] == "aucun" and res["photos_sans_objet"] == ["p.jpg"] and res["objets_sans_photo"] == ["late", "old"]


def test_two_close_objects_are_always_to_validate(tmp_path):
    make_session(tmp_path, [("a", T0, 0, 3), ("b", T0 + 8, 1.0, 3)], walk(T0 - 50))
    sidecar(tmp_path, "p.jpg", T0 + 4)
    l = run_link(tmp_path)[0]["p.jpg"]
    assert l["niveau"] == "à valider" and l["objet"] is None and len(l["candidats"]) == 2


def test_two_objects_posed_within_20s_far_apart_in_space_are_still_ambiguous(tmp_path):
    make_session(tmp_path, [("a", T0, 0, 3), ("b", T0 + 15, 6, 3)], walk(T0 - 50))
    sidecar(tmp_path, "p.jpg", T0 + 2)
    assert run_link(tmp_path)[0]["p.jpg"]["niveau"] == "à valider"


def test_burst_is_one_group_first_is_principal(tmp_path):
    make_session(tmp_path, [("o1", T0, 0, 3)], walk(T0 - 50))
    for i, n in enumerate(["b1.jpg", "b2.jpg", "b3.jpg"]):
        sidecar(tmp_path, n, T0 + 10 + 4 * i)
    sidecar(tmp_path, "other.jpg", T0 + 60)
    r, _ = run_link(tmp_path)
    assert {r[n]["groupe"] for n in ("b1.jpg", "b2.jpg", "b3.jpg")} == {r["b1.jpg"]["groupe"]} != {r["other.jpg"]["groupe"]}
    assert [r[n]["principale"] for n in ("b1.jpg", "b2.jpg", "b3.jpg")] == [True, False, False]
    assert r["b2.jpg"]["objet"] == r["b1.jpg"]["objet"] == "o1" and "rafale" in r["b2.jpg"]["raisons"][0]


def test_burst_of_certain_photo_is_inherited_as_proposed(tmp_path):
    make_session(tmp_path, [("o1", T0, 0, 3)], walk(T0 - 50))
    sidecar(tmp_path, "b1.jpg", T0 + 10, objet_lie="o1"); sidecar(tmp_path, "b2.jpg", T0 + 13)
    r, _ = run_link(tmp_path)
    assert r["b1.jpg"]["niveau"] == "certain" and r["b2.jpg"]["niveau"] == "proposé" and r["b2.jpg"]["objet"] == "o1"


def test_photo_without_exif_uses_file_time_and_is_unreliable(tmp_path):
    make_session(tmp_path, [("o1", T0, 0, 3)], walk(T0 - 50))
    jpeg_without_exif(tmp_path / "media" / "n.jpg")
    os.utime(tmp_path / "media" / "n.jpg", (T0 + 5, T0 + 5))
    r, _ = run_link(tmp_path, offsets={"natif": 0.0})
    l = r["n.jpg"]
    assert l["source_heure"] == "date du fichier" and l["heure_fiable"] is False and l["niveau"] == "à valider" and l["objet"] is None
    assert any("peu fiable" in x for x in l["raisons"])


# ── horloge ──
def _native(tmp_path, t_local):
    jpeg(tmp_path / "media" / "n.jpg", dt=iso(t_local).replace("T", " ").replace("-", ":")[:-1], offset="+00:00")


def test_clock_offset_is_applied_before_matching(tmp_path):
    make_session(tmp_path, [("o1", T0, 0, 3)], walk(T0 - 50))
    _native(tmp_path, T0 + 10 + 100)  # appareil photo en avance de 100 s
    no_off, _ = run_link(tmp_path)
    assert no_off["n.jpg"]["niveau"] == "à valider" and no_off["n.jpg"]["horloge"] == "inconnue"
    assert any("horloge de l'appareil inconnue" in x for x in no_off["n.jpg"]["raisons"])
    ok, _ = run_link(tmp_path, offsets={"natif": -100.0})
    assert ok["n.jpg"]["niveau"] == "proposé" and ok["n.jpg"]["objet"] == "o1" and ok["n.jpg"]["horloge"] == "décalage"


def test_master_device_needs_no_offset_but_other_devices_do(tmp_path):
    make_session(tmp_path, [("o1", T0, 0, 3)], walk(T0 - 50))
    sidecar(tmp_path, "m.jpg", T0 + 10); sidecar(tmp_path, "s.jpg", T0 + 110, device="dev-s")
    r, _ = run_link(tmp_path)
    assert r["m.jpg"]["niveau"] == "proposé" and r["m.jpg"]["horloge"] == "maître"
    assert r["s.jpg"]["niveau"] == "à valider" and r["s.jpg"]["horloge"] == "inconnue"
    r2, _ = run_link(tmp_path, offsets={"dev-s": -100.0})
    assert r2["s.jpg"]["niveau"] == "proposé"


def test_slave_monotonic_offset_converted_through_master_trajectory(tmp_path):
    make_session(tmp_path, [("o1", T0, 0, 3)], walk(T0 - 50))
    # offsetNs = esclave − maître (ClockAlign.sample) : l'horloge monotone de l'esclave AVANCE de 7 s, donc maître = esclave − 7 s.
    # La fiche et la photo de l'esclave sont lues dans un dossier à part (--photos) ; son heure UTC est fausse.
    mono_master = int((T0 + 10 - T0) * 1e9) + 5_000_000_000
    sidecar(tmp_path, "s.jpg", T0 + 99999, device="dev-s", folder="slave", t_mono_ns=mono_master + 7_000_000_000)
    syn = {"device": "dev-s", "offset_ns": 7_000_000_000, "time_base": "tb-esclave"}
    l = run_link(tmp_path, synchro=[syn], photos_dir=tmp_path / "slave")[0]["s.jpg"]
    assert l["horloge"] == "décalage" and l["niveau"] == "proposé" and l["heure_commune_utc"].startswith(iso(T0 + 10)[:-1])
    assert run_link(tmp_path, photos_dir=tmp_path / "slave")[0]["s.jpg"]["horloge"] == "inconnue"
    far = run_link(tmp_path, synchro=[{**syn, "offset_ns": -900_000_000_000}], photos_dir=tmp_path / "slave")[0]["s.jpg"]
    assert far["niveau"] == "à valider" and far["horloge"] == "inconnue"


def test_zip_input_keeps_media_relative_paths(tmp_path):
    import zipfile
    make_session(tmp_path / "ses", [("o1", T0, 0, 3)], walk(T0 - 50))
    sidecar(tmp_path / "ses", "p.jpg", T0 + 10)
    z = tmp_path / "ses.zip"
    with zipfile.ZipFile(z, "w") as zf:
        for f in (tmp_path / "ses").rglob("*"):
            if f.is_file():
                zf.write(f, f.relative_to(tmp_path / "ses"))
    assert run_link(z)[0]["p.jpg"]["chemin"] == "media/p.jpg"
    assert Path(run_link(tmp_path / "ses")[0]["p.jpg"]["chemin"]).is_absolute()


def test_no_trajectory_still_works_on_time_alone(tmp_path):
    make_session(tmp_path, [("o1", T0, 0, 3)], [])
    sidecar(tmp_path, "p.jpg", T0 + 5)
    l = run_link(tmp_path)[0]["p.jpg"]
    assert l["niveau"] == "proposé" and any("pas de trajectoire" in x for x in l["raisons"])


# ── validation humaine et DXF ──
def test_validation_proposals_use_voice_shape_and_decisions_apply(tmp_path):
    make_session(tmp_path, [("a", T0, 0, 3), ("b", T0 + 8, 1.0, 3)], walk(T0 - 50))
    sidecar(tmp_path, "p.jpg", T0 + 4); sidecar(tmp_path, "q.jpg", T0 + 500)
    _, res = run_link(tmp_path)
    props = photos.validation_proposals(res)
    assert [p["segment_id"] for p in props] == ["p.jpg"] and {"text", "status", "object_id", "extracted", "candidates"} <= set(props[0])
    with pytest.raises(ValueError, match="réattribuer"):
        photos.apply_decisions(res, [{"segment_id": "p.jpg", "action": "accept", "object_id": None}])
    out = photos.apply_decisions(res, [{"segment_id": "p.jpg", "action": "reassign", "object_id": "b"}])
    l = {x["photo"]: x for x in out["liens"]}
    assert l["p.jpg"]["niveau"] == "validé" and l["p.jpg"]["objet"] == "b" and "a" in out["objets_sans_photo"]
    assert photos.links_for_dxf(out) == {"b": [l["p.jpg"]]} and photos.links_for_dxf(res) == {}


def test_decision_on_burst_principal_extends_to_members_and_rejection_is_listed(tmp_path):
    make_session(tmp_path, [("a", T0, 0, 3), ("b", T0 + 8, 1.0, 3)], walk(T0 - 50))
    for i, n in enumerate(["b1.jpg", "b2.jpg"]):
        sidecar(tmp_path, n, T0 + 4 + 3 * i)
    sidecar(tmp_path, "z.jpg", T0 + 100)
    _, res = run_link(tmp_path)
    assert [p["segment_id"] for p in photos.validation_proposals(res)] == ["b1.jpg", "z.jpg"]  # b2 suit b1 : une seule question
    out = photos.apply_decisions(res, [{"segment_id": "b1.jpg", "action": "reassign", "object_id": "a"}, {"segment_id": "z.jpg", "action": "reject"}])
    l = {x["photo"]: x for x in out["liens"]}
    assert l["b2.jpg"]["niveau"] == "validé" and l["b2.jpg"]["objet"] == "a" and "z.jpg" in out["photos_sans_objet"]


def test_exif_big_endian(tmp_path):
    jpeg(tmp_path / "m.jpg", dt="2026:03:04 10:20:30", offset="+01:00", orientation=3, gps=(-5.5, 7.25), big=True)
    x = photos.read_exif(tmp_path / "m.jpg")
    assert x["orientation"] == 3 and abs(x["lat"] + 5.5) < 1e-3 and abs(x["lon"] - 7.25) < 1e-3 and iso(photos.exif_time(x, None)[0]) == "2026-03-04T09:20:30Z"


def test_cli_link_validate_apply_roundtrip(tmp_path, monkeypatch):
    make_session(tmp_path / "ses", [("o1", T0, 0, 3)], walk(T0 - 50))
    sidecar(tmp_path / "ses", "p.jpg", T0 + 10)
    out = tmp_path / "links.json"
    assert photos.main(["link", str(tmp_path / "ses"), "--out", str(out)]) == 0
    monkeypatch.setattr("builtins.input", lambda *_: "a")
    assert photos.main(["validate", str(out), "--out", str(tmp_path / "dec.json")]) == 0
    assert photos.main(["apply", str(out), str(tmp_path / "dec.json"), "--out", str(tmp_path / "ok.json")]) == 0
    res = json.loads((tmp_path / "ok.json").read_text(encoding="utf-8"))
    assert res["liens"][0]["niveau"] == "validé" and res["liens"][0]["objet"] == "o1"


def test_dxf_hyperlink_only_with_option_and_audit_clean(tmp_path):
    import argparse
    import ezdxf
    from session2dxf import cli
    tpl = make_template(tmp_path / "t.dxf")
    pkg = make_package(tmp_path, {("devA", "s1"): [feature("o1", "spot", SBC[0], SBC[1]), feature("o2", "spot", SBC[0] + 0.0001, SBC[1], event_id="o2b")]})
    links = tmp_path / "links.json"
    links.write_text(json.dumps({"liens": [
        {"photo": "p1.jpg", "chemin": str(tmp_path / "media" / "p1.jpg"), "objet": "o1", "niveau": "certain", "groupe": "g1"},
        {"photo": "p2.jpg", "chemin": None, "objet": "o2b", "niveau": "proposé", "groupe": "g2"},
        {"photo": "p3.jpg", "chemin": None, "objet": "inconnu", "niveau": "validé", "groupe": "g3"}], "objets_sans_photo": ["o2"], "photos_sans_objet": []}), encoding="utf-8")

    def args(**kw):
        return argparse.Namespace(packages=[str(pkg)], template=str(tpl), out=str(tmp_path / kw.pop("out")), presentation=None, xref=None, homologous=None,
                                  homologous_frame="dessin", free_scale=False, no_osm=True, apply_pending_renames=False, default_sigma=0.5, validated=None,
                                  oda=None, photo_links=kw.get("photo_links"), photo_links_proposed=kw.get("proposed", False))
    base = cli.run(args(out="a.dxf"))
    assert "photos" not in base and not any(i.has_xdata("PE_URL") for i in ezdxf.readfile(tmp_path / "a.dxf").modelspace().query("INSERT"))
    rep = cli.run(args(out="b.dxf", photo_links=str(links)))
    doc = ezdxf.readfile(tmp_path / "b.dxf")
    hl = [i.get_hyperlink() for i in doc.modelspace().query("INSERT") if i.has_xdata("PE_URL")]
    assert len(hl) == 1 and hl[0][0] == "media/p1.jpg" and hl[0][1] == "p1.jpg"
    assert rep["photos"]["hyperliens_ecrits"] == 1 and rep["photos"]["liens_sans_objet_dans_le_paquet"] == ["inconnu"] and rep["audit_erreurs"] == 0
    assert cli.run(args(out="c.dxf", photo_links=str(links), proposed=True))["photos"]["hyperliens_ecrits"] == 2
