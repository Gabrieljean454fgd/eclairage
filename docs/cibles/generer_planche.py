"""Planche PDF des cibles LumiSite C01..C30 : QR (ISO/IEC 18004) + AprilTag 36h11 + règles de contrôle d'échelle."""
import random, sys
import cv2
from reportlab.lib.pagesizes import A4
from reportlab.lib.units import mm
from reportlab.pdfgen import canvas
from reportlab.graphics.barcode import qrencoder

OUT = sys.argv[1]
N_CIBLES = 30
TARGET_MM = 180.0          # côté total de la cible (anneau texturé compris)
TAG_MM = 64.0              # côté de l'AprilTag (bord noir compris, 8 cellules de 8 mm)
APRIL = cv2.aruco.getPredefinedDictionary(cv2.aruco.DICT_APRILTAG_36h11)

c = canvas.Canvas(OUT, pagesize=A4)
c.setTitle("LumiSite - cibles de calibrage C01-C%02d" % N_CIBLES)
c.setAuthor("LumiSite")
W, H = A4


def qr_matrix(text):
    q = qrencoder.QRCode(2, qrencoder.QRErrorCorrectLevel.M)
    q.addData(text); q.make()
    n = q.getModuleCount()
    return [[q.isDark(r, k) for k in range(n)] for r in range(n)]


def cell(x0, ytop, s, col, row, w=1):
    c.rect(x0 + col * s, ytop - (row + 1) * s, s * w, s, stroke=0, fill=1)


def grid(x0, ytop, s, rows):
    """rows : liste de listes de booléens ; dessine chaque suite de cases noires d'une ligne en un seul rectangle."""
    for r, row in enumerate(rows):
        k = 0
        while k < len(row):
            if row[k]:
                e = k
                while e < len(row) and row[e]: e += 1
                cell(x0, ytop, s, k, r, e - k); k = e
            else:
                k += 1


def ruler_h(x0, y, cm):
    """Règle horizontale : traits vers le bas depuis y, graduée en mm, chiffres en cm."""
    c.setLineWidth(0.25 * mm)
    c.line(x0, y, x0 + cm * 10 * mm, y)
    for i in range(cm * 10 + 1):
        L = 5 if i % 10 == 0 else 3.5 if i % 5 == 0 else 2
        c.line(x0 + i * mm, y, x0 + i * mm, y - L * mm)
        if i % 10 == 0:
            c.setFont("Helvetica", 7); c.drawCentredString(x0 + i * mm, y - 8.5 * mm, str(i // 10))
    c.setFont("Helvetica", 7)
    c.drawString(x0 + cm * 10 * mm + 2 * mm, y - 4 * mm, "cm (= %d mm)" % (cm * 10))


def ruler_v(x, y0, cm):
    """Règle verticale : traits vers la gauche depuis x, de y0 vers le haut."""
    c.setLineWidth(0.25 * mm)
    c.line(x, y0, x, y0 + cm * 10 * mm)
    for i in range(cm * 10 + 1):
        L = 5 if i % 10 == 0 else 3.5 if i % 5 == 0 else 2
        c.line(x, y0 + i * mm, x - L * mm, y0 + i * mm)
        if i % 10 == 0:
            c.setFont("Helvetica", 7); c.drawRightString(x - 6 * mm, y0 + i * mm - 1.2 * mm, str(i // 10))


for i in range(1, N_CIBLES + 1):
    cid = "C%02d" % i
    payload = "LUMISITE-CIBLE:" + cid

    # --- règle horizontale (haut de page)
    c.setFillColorRGB(0, 0, 0); c.setStrokeColorRGB(0, 0, 0)
    ruler_h(20 * mm, 287 * mm, 15)

    # --- cible : QR + zone blanche 4 modules + anneau texturé 6 modules
    m = qr_matrix(payload)
    n = len(m); Q = 4; R = 6; N = n + 2 * Q + 2 * R
    s = TARGET_MM / N * mm
    x0 = (W - TARGET_MM * mm) / 2; ytop = 274 * mm
    rnd = random.Random(1000 + i * 7919)
    rows = []
    for y in range(N):
        rows.append([])
        for x in range(N):
            ring = x < R or y < R or x >= N - R or y >= N - R
            if ring:
                edge = x < 2 or y < 2 or x >= N - 2 or y >= N - 2
                black = ((x + y) % 2 == 0 or x == 0 or y == 0 or x == N - 1 or y == N - 1) if edge else rnd.random() < 0.5
            else:
                qx, qy = x - R - Q, y - R - Q
                black = 0 <= qx < n and 0 <= qy < n and m[qy][qx]
            rows[-1].append(bool(black))
    grid(x0, ytop, s, rows)
    # flèche rouge (haut de la cible) dans l'anneau supérieur
    cx = x0 + N / 2 * s
    p = c.beginPath()
    p.moveTo(cx - 2.5 * s, ytop - (R - 0.6) * s); p.lineTo(cx, ytop - 2.2 * s); p.lineTo(cx + 2.5 * s, ytop - (R - 0.6) * s); p.close()
    c.setFillColorRGB(0.85, 0, 0); c.setStrokeColorRGB(1, 1, 1); c.setLineWidth(0.4 * s)
    c.drawPath(p, stroke=1, fill=1)
    c.setFillColorRGB(0, 0, 0); c.setStrokeColorRGB(0, 0, 0)

    # --- AprilTag 36h11 même numéro (bas gauche), avec marge blanche
    tag = APRIL.generateImageMarker(i, 8)   # 8x8 cellules, 1 px / cellule
    ts = TAG_MM / 8 * mm
    tx0, tytop = 18 * mm, 86 * mm
    grid(tx0, tytop, ts, [[tag[r, k] < 128 for k in range(8)] for r in range(8)])
    c.setFont("Helvetica", 7.5)
    c.drawString(tx0, tytop - TAG_MM * mm - 5 * mm, "AprilTag 36h11 · id %d · côté %d mm" % (i, TAG_MM))

    # --- identifiant et consignes
    tx = 92 * mm
    c.setFont("Helvetica-Bold", 54); c.drawString(tx, 62 * mm, cid)
    c.setFont("Helvetica", 8.5)
    lines = [
        "LumiSite — cible de calibrage   (QR : %s)" % payload,
        "Cible : carré texturé de %d mm de côté. Repère = centre du QR." % TARGET_MM,
        "Flèche rouge = haut de la cible. À plat, sans pli, ne pas déplacer.",
        "Échelle : la règle du haut doit mesurer 150 mm, celle de droite 70 mm.",
        "Imprimer en « Taille réelle / 100 % », papier mat.",
    ]
    for j, t in enumerate(lines):
        c.drawString(tx, (50 - j * 4.6) * mm, t)
    # --- règle verticale (bas droite) : contrôle de l'échelle verticale
    ruler_v(196 * mm, 15 * mm, 7)
    c.showPage()

c.save()
print("ok", OUT)
