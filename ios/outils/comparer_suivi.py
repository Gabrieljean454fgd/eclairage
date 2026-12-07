"""Compare le suivi AR d'un Android et d'un iPhone sur un même parcours devant des cibles AprilTag.

Aucune synchro d'horloge ni calage au site : chaque téléphone est jugé dans son propre repère AR.
  - incidents de suivi : pertes, sauts et trous de plus de 2 s dans les poses, regroupés s'ils sont à moins de 10 s ;
  - écart aux cibles : de combien une même cible « bouge » d'un passage à l'autre.

Usage :
  python comparer_suivi.py --iphone visite_iphone.zip
  python comparer_suivi.py --android export.zip --journal journal.1.txt journal.txt
Dépendances côté iPhone : numpy, opencv-python (module aruco).
"""
import argparse
import collections
import datetime
import json
import math
import re
import statistics
import sys
import zipfile

NEW_VISIT_S = 20  # au-delà, c'est un nouveau passage devant la cible
INCIDENT_S = 10


def incidents(times):
    n, last = 0, None
    for t in sorted(times):
        if last is None or t - last > INCIDENT_S:
            n += 1
        last = t
    return n


def tracking_report(poses):
    """poses : [(t_s, [x, y, z], état)] triées. Mêmes seuils que PoseJump côté Android."""
    losses, jumps, gaps, path, good = [], [], [], 0.0, 0.0
    for (t0, p0, s0), (t1, p1, s1) in zip(poses, poses[1:]):
        dt, d = t1 - t0, math.dist(p0, p1)
        if dt > 2:  # application interrompue : invisible autrement
            gaps.append(t1)
        if s0 == "TRACKING" and s1 != "TRACKING":
            losses.append(t1)
        elif s0 == s1 == "TRACKING" and dt <= 0.5:
            if d > 0.5 and d / max(dt, 1e-3) > 5:
                jumps.append(t1)
            else:
                path += d
                good += dt
    dur = poses[-1][0] - poses[0][0]
    print(f"  durée {dur / 60:.1f} min, suivi normal {good / 60:.1f} min, chemin {path:.0f} m")
    print(f"  pertes {len(losses)}, sauts {len(jumps)}, trous {len(gaps)} → INCIDENTS : {incidents(losses + jumps + gaps)}")


def target_report(sightings):
    """sightings : [(t_s, cible, [x, y, z])]."""
    by_target = collections.defaultdict(list)
    for t, target, p in sorted(sightings, key=lambda s: s[0]):
        visits = by_target[target]
        if not visits or t - visits[-1][-1][0] > NEW_VISIT_S:
            visits.append([])
        visits[-1].append((t, p))
    gaps = []
    for target, visits in sorted(by_target.items()):
        centres = [[statistics.median(p[i] for _, p in v) for i in range(3)] for v in visits]
        if len(centres) < 2:
            print(f"  {target} : 1 seul passage (ne compte pas)")
            continue
        gap = max(math.dist(centres[0], c) for c in centres[1:])
        gaps.append(gap)
        print(f"  {target} : {len(centres)} passages, écart au premier {gap * 100:.0f} cm")
    if gaps:
        print(f"  ÉCART AUX CIBLES : médian {statistics.median(gaps) * 100:.0f} cm, maximum {max(gaps) * 100:.0f} cm ({len(gaps)} cibles)")
    else:
        print("  Aucune cible vue deux fois : pas de mesure d'écart.")


# --- Android ---------------------------------------------------------------------------------------

def android(zip_path, journals):
    with zipfile.ZipFile(zip_path) as z:
        rows = [json.loads(l) for l in z.read("raw/poses.ndjson").decode("utf-8").splitlines() if l.strip()]
    poses = sorted((r["t"]["utcEpochMs"] / 1000, r["p"], r["tracking"]) for r in rows)
    print(f"ANDROID : {zip_path}")
    tracking_report(poses)
    start, end = poses[0][0], poses[-1][0]
    # « par le calcul » et « située par son AprilTag » : même principe (image + optique) que le calcul fait pour l'iPhone.
    computed = re.compile(r"cible (C\d+) (?:par le calcul|située par son AprilTag).*?centre \(([-\d.]+), ([-\d.]+), ([-\d.]+)\)")
    hit = re.compile(r"cible (C\d+) vue : centre \(([-\d.]+), ([-\d.]+), ([-\d.]+)\)")
    found, restarts = {"calcul": [], "surface ARCore": []}, 0
    for f in journals:
        with open(f, encoding="utf-8", errors="replace") as fh:
            for line in fh:
                try:
                    t = datetime.datetime.strptime(line[:29], "%Y-%m-%d %H:%M:%S.%f %z").timestamp()
                except ValueError:
                    continue
                if not start - 5 <= t <= end + 5:
                    continue
                if "Session créée" in line and t > start + 5:
                    restarts += 1  # nouveau repère AR : on ne compare pas à travers
                for name, rx in (("calcul", computed), ("surface ARCore", hit)):
                    m = rx.search(line)
                    if m:
                        label = f"{m[1]} (après redémarrage {restarts})" if restarts else m[1]
                        found[name].append((t, label, [float(m[2]), float(m[3]), float(m[4])]))
    if restarts:
        print(f"  ATTENTION : {restarts} redémarrage(s) de l'AR pendant le parcours, chaque morceau est jugé à part.")
    for name, sightings in found.items():
        print(f" Cibles par {name} ({len(sightings)} lectures)")
        target_report(sightings)


# --- iPhone ----------------------------------------------------------------------------------------

def rotate(q, v):
    x, y, z, w = q
    tx, ty, tz = 2 * (y * v[2] - z * v[1]), 2 * (z * v[0] - x * v[2]), 2 * (x * v[1] - y * v[0])
    return [v[0] + w * tx + y * tz - z * ty, v[1] + w * ty + z * tx - x * tz, v[2] + w * tz + x * ty - y * tx]


def read_targets(gray, intrinsics):
    """Cibles de l'image : [(cible, repère dans la caméra OpenCV [x droite, y bas, z avant], erreur px)]. Mêmes règles que TagTargets."""
    import cv2
    import numpy as np
    fx, fy, cx, cy = intrinsics
    k = np.array([[fx, 0, cx], [0, fy, cy], [0, 0, 1]], float)
    params = cv2.aruco.DetectorParameters()
    params.cornerRefinementMethod = cv2.aruco.CORNER_REFINE_SUBPIX
    detector = cv2.aruco.ArucoDetector(cv2.aruco.getPredefinedDictionary(cv2.aruco.DICT_APRILTAG_36h11), params)
    corners, ids, _ = detector.detectMarkers(gray)
    out = []
    for c, tag in zip(corners, [] if ids is None else ids.flatten()):
        pts = c.reshape(4, 2).astype(float)
        if not 1 <= tag <= 99 or min(np.linalg.norm(pts[i] - pts[(i + 1) % 4]) for i in range(4)) < 24:
            continue
        side = 0.064 if tag <= 30 else 0.144
        h = side / 2
        obj = np.array([[-h, h, 0], [h, h, 0], [h, -h, 0], [-h, -h, 0]], float)  # ordre imposé par IPPE_SQUARE
        ok, rvec, tvec = cv2.solvePnP(obj, pts, k, None, flags=cv2.SOLVEPNP_IPPE_SQUARE)
        if not ok:
            continue
        err = float(np.sqrt(np.mean(np.sum((cv2.projectPoints(obj, rvec, tvec, k, None)[0].reshape(4, 2) - pts) ** 2, axis=1))))
        if err > 1.5:
            continue
        # Petites cibles : repère = centre du QR, 55 mm à droite et 130 mm au-dessus du centre du tag.
        ref = np.array([0.055, 0.130, 0.0] if tag <= 30 else [0.0, 0.0, 0.0])
        p = cv2.Rodrigues(rvec)[0] @ ref + tvec.ravel()
        out.append((f"C{tag:02d}", [float(a) for a in p], err))
    return out


def iphone(zip_path):
    import cv2
    import numpy as np
    poses, images = [], []
    with zipfile.ZipFile(zip_path) as z:
        names = set(z.namelist())
        for name in sorted(n for n in names if n.startswith("captation/") and n.endswith(".jsonl")):
            for line in z.read(name).decode("utf-8", "replace").splitlines():
                try:
                    e = json.loads(line)
                except ValueError:
                    continue
                if e["type"] == "pose":
                    poses.append((e["t_mono_ns"] / 1e9, e["v"]["p"], e["v"]["tracking"]))
                elif e["type"] == "image":
                    images.append((e["t_mono_ns"] / 1e9, e["v"]))
        print(f"IPHONE : {zip_path}")
        if len(poses) > 1:
            poses.sort(key=lambda p: p[0])
            tracking_report(poses)
        sightings, skipped = [], 0
        for t, v in images:
            if v.get("tracking") != "TRACKING" or v["path"] not in names:
                skipped += 1
                continue
            gray = cv2.imdecode(np.frombuffer(z.read(v["path"]), np.uint8), cv2.IMREAD_GRAYSCALE)
            for target, cam, _ in read_targets(gray, v["intrinsics"]):
                # Caméra ARKit : y vers le haut, z vers l'arrière (image capteur en paysage).
                w = rotate(v["q"], [cam[0], -cam[1], -cam[2]])
                sightings.append((t, target, [a + b for a, b in zip(v["p"], w)]))
    print(f" Cibles par calcul ({len(sightings)} lectures sur {len(images)} images, {skipped} écartées sans suivi)")
    target_report(sightings)


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    ap = argparse.ArgumentParser()
    ap.add_argument("--iphone", help="ZIP d'une visite LumiSite Capteur")
    ap.add_argument("--android", help="ZIP d'export d'une session LumiSite Android")
    ap.add_argument("--journal", nargs="*", default=[], help="fichiers journal*.txt de l'Android")
    a = ap.parse_args()
    if not (a.iphone or a.android):
        ap.error("--iphone ou --android")
    if a.android:
        android(a.android, a.journal)
    if a.iphone:
        iphone(a.iphone)
