"""Planche PDF des grandes cibles LumiSite C31..C40 : un AprilTag 36h11 de 144 mm par page A4 (cases de 18 mm), lisible à 5-6 m.
Le numéro du tag est celui de la cible ; le repère est le CENTRE du tag (croix dans les marges). Pas de QR : il ne se lit pas à
cette distance. Usage : python generer_grandes_cibles.py sortie.pdf [premier] [dernier]"""
import sys
import cv2
from reportlab.lib.pagesizes import A4
from reportlab.lib.units import mm
from reportlab.pdfgen import canvas

OUT = sys.argv[1]
FIRST = int(sys.argv[2]) if len(sys.argv) > 2 else 31
LAST = int(sys.argv[3]) if len(sys.argv) > 3 else 40
assert 31 <= FIRST <= LAST <= 99, "les grandes cibles portent les numéros 31 à 99 (1 à 30 : planche d'origine, tag de 64 mm)"
TAG_MM = 144.0
CELL = TAG_MM / 8 * mm
APRIL = cv2.aruco.getPredefinedDictionary(cv2.aruco.DICT_APRILTAG_36h11)
W, H = A4

c = canvas.Canvas(OUT, pagesize=A4)
c.setTitle("LumiSite - grandes cibles C%02d-C%02d" % (FIRST, LAST))
c.setAuthor("LumiSite")
for i in range(FIRST, LAST + 1):
    tag = APRIL.generateImageMarker(i, 8)
    x0 = (W - TAG_MM * mm) / 2          # marge blanche de 33 mm de chaque côté (il en faut au moins une case, 18 mm)
    ytop = 262 * mm
    c.setFillColorRGB(0, 0, 0)
    for r in range(8):
        k = 0
        while k < 8:
            if tag[r, k] < 128:
                e = k
                while e < 8 and tag[r, e] < 128: e += 1
                c.rect(x0 + k * CELL, ytop - (r + 1) * CELL, (e - k) * CELL, CELL, stroke=0, fill=1); k = e
            else: k += 1
    cx, cy = W / 2, ytop - TAG_MM * mm / 2
    # repères du centre dans les marges (hors de la zone blanche obligatoire d'une case autour du tag)
    c.setLineWidth(0.3 * mm)
    for dx in (-1, 1):
        c.line(cx + dx * (TAG_MM / 2 + 22) * mm, cy, cx + dx * (TAG_MM / 2 + 30) * mm, cy)
    c.line(cx, ytop + 22 * mm, cx, ytop + 30 * mm)
    c.line(cx, ytop - (TAG_MM + 22) * mm, cx, ytop - (TAG_MM + 27) * mm)
    # flèche rouge : haut de la cible
    c.setFillColorRGB(0.85, 0, 0)
    p = c.beginPath(); p.moveTo(cx + 12 * mm, ytop + 22 * mm); p.lineTo(cx + 17 * mm, ytop + 30 * mm); p.lineTo(cx + 22 * mm, ytop + 22 * mm); p.close()
    c.drawPath(p, stroke=0, fill=1)
    c.setFillColorRGB(0, 0, 0)
    # règle de contrôle : 150 mm
    y = 78 * mm; xr = (W - 150 * mm) / 2
    c.setLineWidth(0.25 * mm); c.line(xr, y, xr + 150 * mm, y)
    for k in range(16):
        c.line(xr + k * 10 * mm, y, xr + k * 10 * mm, y + (4 if k % 5 == 0 else 2.5) * mm)
    c.setFont("Helvetica", 7); c.drawString(xr, y - 4 * mm, "0"); c.drawRightString(xr + 150 * mm, y - 4 * mm, "150 mm")
    # identifiant et consignes
    c.setFont("Helvetica-Bold", 54); c.drawString(20 * mm, 40 * mm, "C%02d" % i)
    c.setFont("Helvetica", 8.5)
    for j, t in enumerate([
        "LumiSite — grande cible (AprilTag 36h11 · numéro %d · côté du cadre noir %d mm)" % (i, TAG_MM),
        "Repère = centre du carré noir (traits dans les marges). Flèche rouge = haut.",
        "Garder le blanc autour du carré. À plat, sans pli, ne pas déplacer.",
        "Échelle : la règle doit mesurer 150 mm. Imprimer en « Taille réelle / 100 % », papier mat.",
    ]):
        c.drawString(72 * mm, (56 - j * 4.6) * mm, t)
    c.showPage()
c.save()
print("ok", OUT)
