"""Ajoute l'encadré NE PAS TOUCHER + coordonnées à la planche corrigée, puis la version compensée Brother."""
import io, sys
from reportlab.pdfgen import canvas
from reportlab.lib.pagesizes import A4
from reportlab.lib.units import mm
from reportlab.pdfbase.pdfmetrics import stringWidth
from pypdf import PdfReader, PdfWriter, Transformation
src, out, out_comp = sys.argv[1:4]
SX = (150 / 143.0) * (150 / 149.0); SY = 70 / 66.9   # mesures sur Brother MFC-L2827DW
buf = io.BytesIO(); c = canvas.Canvas(buf, pagesize=A4)
x0, x1, yt, yb = 132, 183, 214, 241
c.setLineWidth(1.2 * mm); c.rect(x0 * mm, (297 - yb) * mm, (x1 - x0) * mm, (yb - yt) * mm)
for txt, yc in (("MESURE EN COURS", yt + 11), ("NE PAS TOUCHER", yt + 22)):
    fs = min(30, (x1 - x0 - 5) * mm / stringWidth(txt, "Helvetica-Bold", 1))
    c.setFont("Helvetica-Bold", fs); c.drawCentredString((x0 + x1) / 2 * mm, (297 - yc) * mm, txt)
c.setFont("Helvetica", 7.5)
c.drawString(92 * mm, (297 - 276) * mm, "En cas de perte ou de déplacement de cette cible, merci de contacter :")
c.setFont("Helvetica-Bold", 7.5)
c.drawString(92 * mm, (297 - 280) * mm, "Stinville Éclairage Technique · sebastien@stinville.com")
c.showPage(); c.save()
over = PdfReader(io.BytesIO(buf.getvalue())).pages[0]
for path, comp in ((out, False), (out_comp, True)):
    r = PdfReader(src); w = PdfWriter()
    for p in r.pages:
        p.merge_page(over)
        if comp:
            cx = float(p.mediabox.width) / 2; cy = float(p.mediabox.height) / 2
            p.add_transformation(Transformation().translate(-cx, -cy).scale(SX, SY).translate(cx, cy))
        w.add_page(p)
    w.add_metadata({"/Title": "LumiSite - cibles C01-C30" + (" (compense Brother x%.5f y%.5f)" % (SX, SY) if comp else ""),
                    "/Author": "Stinville Eclairage Technique"})
    w.write(path)
print("ok")
