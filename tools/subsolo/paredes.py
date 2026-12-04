# Máscara de paredes do Subsolo: poché cinza (preenchimento 0,5) + contorno preto 0,48 pt +
# contorno laranja-avermelhado (alvenaria a construir). Portas = raios dos arcos de 90°.
# Cortes/apagar manuais em cortes.py.
import numpy as np, cv2, math, pickle, collections
from cfg import Z, X0, Y0, X1, Y1
from cortes import CORTES, APAGAR
W, H = (X1 - X0) * Z, (Y1 - Y0) * Z
dr = pickle.load(open('vetores.pkl', 'rb'))
r2 = lambda v: tuple(round(x, 2) for x in (v or ()))
P = lambda x, y: (int(round((x - X0) * Z)), int(round((y - Y0) * Z)))
Pp = lambda p: P(p.x, p.y)
img = np.zeros((H, W), np.uint8)
jan = np.zeros((H, W), np.uint8)   # janelas (linhas duplas 0,24 pt): só para o contorno do prédio
arcos = collections.defaultdict(list)
for g in dr:
    r = g['rect']
    if r.x1 < X0 or r.x0 > X1 or r.y1 < Y0 or r.y0 > Y1: continue
    fill, colr, w = r2(g['fill']), r2(g['color']), round(g['width'] or 0, 2)
    if 'f' in g['type'] and fill == (0.5, 0.5, 0.5):
        pts = []
        for it in g['items']:
            if it[0] == 'l': pts += [Pp(it[1]), Pp(it[2])]
            elif it[0] == 'c': pts += [Pp(it[1]), Pp(it[4])]
            elif it[0] == 'qu':
                q = it[1]; cv2.fillPoly(img, [np.array([Pp(q.ul), Pp(q.ur), Pp(q.lr), Pp(q.ll)], np.int32)], 1)
        if len(pts) > 2: cv2.fillPoly(img, [np.array(pts, np.int32)], 1)
        continue
    if g['type'] != 's': continue
    parede = (w == 0.48 and colr == (0, 0, 0)) or colr == (1.0, 0.25, 0.0)
    janela = w == 0.24 and colr == (0, 0, 0)
    for it in g['items']:
        if janela and it[0] == 'l' and abs(it[1] - it[2]) >= 15:
            cv2.line(jan, Pp(it[1]), Pp(it[2]), 1, 2)
        if parede:
            if it[0] == 'l': cv2.line(img, Pp(it[1]), Pp(it[2]), 1, 2)
            elif it[0] == 'qu':
                q = it[1]; cv2.polylines(img, [np.array([Pp(q.ul), Pp(q.ur), Pp(q.lr), Pp(q.ll)], np.int32)], True, 1, 2)
        if it[0] == 'c' and colr not in ((0.29, 0.44, 0.58), (1.0, 0.75, 0.5)):
            p0, p1, p2, p3 = it[1:]
            d0 = (p1.x - p0.x, p1.y - p0.y); d3 = (p3.x - p2.x, p3.y - p2.y)
            n0 = (-d0[1], d0[0]); n3 = (-d3[1], d3[0])
            det = n0[0] * (-n3[1]) - n0[1] * (-n3[0])
            if abs(det) < 1e-12: continue
            t = ((p3.x - p0.x) * (-n3[1]) - (p3.y - p0.y) * (-n3[0])) / det
            cx, cy = p0.x + t * n0[0], p0.y + t * n0[1]
            r0 = math.hypot(p0.x - cx, p0.y - cy)
            if 18 <= r0 <= 40 and abs(r0 - math.hypot(p3.x - cx, p3.y - cy)) < 1:
                arcos[(round(cx), round(cy), round(r0))].append((p0, p3))
k = lambda r: cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (2 * r + 1, 2 * r + 1))
img = cv2.morphologyEx(img, cv2.MORPH_CLOSE, k(3))
# junta arcos partidos em vários trechos e pega as duas pontas (folha aberta e fechada)
chaves = list(arcos); usado = set(); portas = []
for kk in chaves:
    if kk in usado: continue
    grp = [c for c in chaves if c not in usado and abs(c[0] - kk[0]) <= 2 and abs(c[1] - kk[1]) <= 2 and abs(c[2] - kk[2]) <= 2]
    usado.update(grp)
    pts = [p for c in grp for seg in arcos[c] for p in seg]
    cx, cy, rr = kk
    ang = sorted(math.atan2(p.y - cy, p.x - cx) % (2 * math.pi) for p in pts)
    gaps = [((ang[(i + 1) % len(ang)] - ang[i]) % (2 * math.pi), i) for i in range(len(ang))]
    g, i = max(gaps)
    span = math.degrees(2 * math.pi - g)
    if not (70 <= span <= 110): continue
    a1, a2 = ang[(i + 1) % len(ang)], ang[i]
    portas.append(((cx, cy), rr, a1, a2))
for (cx, cy), rr, a1, a2 in portas:
    for a in (a1, a2):
        ux, uy = math.cos(a), math.sin(a)
        A = (cx - 3 * ux, cy - 3 * uy); B = (cx + (rr + 6) * ux, cy + (rr + 6) * uy)
        cv2.line(img, P(*A), P(*B), 1, 5)
# vãos: linhas finas retas (folha de porta fechada, soleira, caixilho) de 12 a 55 pt com as duas
# pontas encostadas em parede fecham o vão
base = img.copy()
dist = cv2.distanceTransform((1 - base).astype(np.uint8), cv2.DIST_L2, 3) / Z
def perto(x, y):
    px, py = P(x, y)
    if not (0 <= px < W and 0 <= py < H): return False
    return dist[py, px] <= 3.0
nv = 0
for g in dr:
    r = g['rect']
    if g['type'] != 's' or r.x1 < X0 or r.x0 > X1 or r.y1 < Y0 or r.y0 > Y1: continue
    if round(g['width'] or 0, 2) not in (0.12, 0.24) or r2(g['color']) not in ((0, 0, 0), (0.5, 0.5, 0.5)): continue
    for it in g['items']:
        segs = []
        if it[0] == 'l': segs = [(it[1], it[2])]
        elif it[0] == 'qu':
            q = it[1]; a, b = abs(q.ur - q.ul), abs(q.ll - q.ul)
            if min(a, b) <= 6: segs = [((q.ul + q.ll) / 2, (q.ur + q.lr) / 2)] if b <= a else [((q.ul + q.ur) / 2, (q.ll + q.lr) / 2)]
        for a, b in segs:
            L = abs(b - a)
            if not (12 <= L <= 55): continue
            if abs(a.x - b.x) > 0.5 and abs(a.y - b.y) > 0.5: continue
            u = (b - a) / L
            pa, pb = a - u * 1.5, b + u * 1.5
            if perto(pa.x, pa.y) and perto(pb.x, pb.y):
                cv2.line(img, P(a.x, a.y), P(b.x, b.y), 1, 3); nv += 1
print('vãos fechados por linha', nv)
for (xa, ya, xb, yb) in APAGAR: cv2.rectangle(img, P(xa, ya), P(xb, yb), 0, -1)
for (xa, ya, xb, yb) in CORTES: cv2.line(img, P(xa, ya), P(xb, yb), 1, 5)
np.save('parede.npy', img)
np.save('janelas.npy', jan)
pickle.dump(portas, open('portas.pkl', 'wb'))
print('portas', len(portas))
