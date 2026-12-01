import sys, fitz, numpy as np, cv2
doc = fitz.open(sys.argv[1])
qr = cv2.QRCodeDetector()
ap = cv2.aruco.ArucoDetector(cv2.aruco.getPredefinedDictionary(cv2.aruco.DICT_APRILTAG_36h11))
ok = 0
for i, page in enumerate(doc, 1):
    pix = page.get_pixmap(dpi=150, colorspace=fitz.csGRAY)
    img = np.frombuffer(pix.samples, np.uint8).reshape(pix.h, pix.w)
    if i == 1:
        cv2.imwrite(sys.argv[2], img)
    small = cv2.resize(img, None, fx=0.5, fy=0.5, interpolation=cv2.INTER_AREA)
    txt, pts, _ = qr.detectAndDecode(small)
    corners, ids, _ = ap.detectMarkers(img)
    idl = [] if ids is None else ids.flatten().tolist()
    good = txt == "LUMISITE-CIBLE:C%02d" % i and idl == [i]
    ok += good
    if not good:
        print("page", i, repr(txt), idl)
print("pages", len(doc), "ok", ok, "taille page mm", round(doc[0].rect.width / 72 * 25.4, 2), round(doc[0].rect.height / 72 * 25.4, 2))
