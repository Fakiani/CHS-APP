# Planta do térreo (Ressonância): máscara de paredes a partir dos vetores do PDF.
# Parede = segmento reto (preto 0,57 pt ou vermelho "a construir") com outro paralelo a 2,5–16 pt
# (as paredes são desenhadas em linha dupla) + hachura vermelha. Cotas, móveis, texto, fluxos,
# equipamentos e o amarelo "a demolir" ficam de fora. Portas: soleira = raio do arco até a ponta
# fechada. Cortes manuais (vãos sem porta e divisões sem parede) vêm de cortes.py.
import pymupdf as fitz, numpy as np, cv2, math, pickle, sys
from cortes import CORTES, APAGAR
PDF = sys.argv[1] if len(sys.argv) > 1 else 'rm.pdf'
Z = 2
COB = 0.25
DMAX = 25
X0, Y0, X1, Y1 = 560, 430, 2545, 1435          # recorte da planta (pt do PDF)
W, H = (X1 - X0) * Z, (Y1 - Y0) * Z
dr = fitz.open(PDF)[0].get_drawings()
col = lambda g: tuple(round(x, 2) for x in (g.get('color') or ()))
fil = lambda g: tuple(round(x, 2) for x in (g.get('fill') or ()))
wid = lambda g: round(g.get('width') or 0, 2)
def dentro(r): return not (r.x1 < X0 or r.x0 > X1 or r.y1 < Y0 or r.y0 > Y1)
P = lambda x, y: (int(round((x - X0) * Z)), int(round((y - Y0) * Z)))

segs, hach, soleiras, blocos = [], [], [], []
for g in dr:
    if not dentro(g['rect']): continue
    preto = g['type'] != 'f' and wid(g) == 0.57 and col(g) == (0, 0, 0)
    verm = g['type'] != 'f' and col(g) == (1.0, 0, 0)
    if g['type'] == 'f' and fil(g) == (1.0, 0, 0):
        hach.append(g); continue
    arco_ok = g['type'] != 'f' and wid(g) == 0.57 and col(g) in ((1.0, 0.75, 0.0), (1.0, 0.5, 0.0), (1.0, 0.25, 0.0))
    if not (preto or verm or arco_ok): continue
    for it in g['items']:
        if not (preto or verm) and it[0] != 'c': continue
        if it[0] == 'l':
            segs.append((it[1].x, it[1].y, it[2].x, it[2].y))
        elif it[0] in ('re', 'qu'):
            q = it[1].quad if it[0] == 're' else it[1]
            pts = (q.ul, q.ur, q.lr, q.ll)
            for a, b in zip(pts, pts[1:] + pts[:1]): segs.append((a.x, a.y, b.x, b.y))
            if verm:   # faixa vermelha "a construir" desenhada como retângulo: já é parede
                lados = sorted((abs(pts[1] - pts[0]), abs(pts[2] - pts[1])))
                if 2 <= lados[0] <= DMAX: blocos.append(pts)
        elif it[0] == 'c':
            p0, p1, p2, p3 = it[1:]
            d0 = (p1.x - p0.x, p1.y - p0.y); d3 = (p3.x - p2.x, p3.y - p2.y)
            n0 = (-d0[1], d0[0]); n3 = (-d3[1], d3[0])
            det = n0[0] * (-n3[1]) - n0[1] * (-n3[0])
            if abs(det) < 1e-9: continue
            bx, by = p3.x - p0.x, p3.y - p0.y
            t = (bx * (-n3[1]) - by * (-n3[0])) / det
            cx, cy = p0.x + t * n0[0], p0.y + t * n0[1]
            r0 = math.hypot(p0.x - cx, p0.y - cy)
            a = abs(math.degrees(math.atan2(p0.y - cy, p0.x - cx) - math.atan2(p3.y - cy, p3.x - cx))) % 360
            a = min(a, 360 - a)
            if 28 <= r0 <= 75 and 20 <= a <= 100:
                # soleira = raio que fica sobre a parede (a ponta mais perto de um segmento de parede é decidida depois)
                soleiras.append(((cx, cy), (p0.x, p0.y), (p3.x, p3.y)))

def eixo(s):
    x0, y0, x1, y1 = s
    if abs(y1 - y0) < 0.3 and abs(x1 - x0) > 2: return 'h', y0, min(x0, x1), max(x0, x1)
    if abs(x1 - x0) < 0.3 and abs(y1 - y0) > 2: return 'v', x0, min(y0, y1), max(y0, y1)
    return None
ax = [eixo(s) for s in segs]
img = np.zeros((H, W), np.uint8)
idx = {'h': [], 'v': []}
for i, e in enumerate(ax):
    if e: idx[e[0]].append(i)
npar = 0
for d in 'hv':
    L = idx[d]
    for i in L:
        _, c, s0, s1 = ax[i]; cob = 0.0; pares = []
        if s1 - s0 < 4: continue
        for j in L:
            if j == i: continue
            dc = abs(ax[j][1] - c)
            if not (2.5 <= dc <= DMAX): continue
            a0, a1 = max(s0, ax[j][2]), min(s1, ax[j][3])
            if a1 > a0: cob += a1 - a0; pares.append((ax[j][1], a0, a1))
        if cob < COB * (s1 - s0): continue
        npar += 1
        x0, y0, x1, y1 = segs[i]; cv2.line(img, P(x0, y0), P(x1, y1), 1, 2)
        for c2, a0, a1 in pares:   # parede maciça entre as duas linhas
            if d == 'h': cv2.rectangle(img, P(a0, min(c, c2)), P(a1, max(c, c2)), 1, -1)
            else: cv2.rectangle(img, P(min(c, c2), a0), P(max(c, c2), a1), 1, -1)
# segmentos inclinados longos (parede em ângulo) entram se tiverem par paralelo — raro aqui; ignorados
for g in hach:
    for it in g['items']:
        if it[0] == 're':
            r = it[1]; cv2.rectangle(img, P(r.x0, r.y0), P(r.x1, r.y1), 1, -1)
        elif it[0] == 'qu':
            q = it[1]; cv2.fillPoly(img, [np.array([P(q.ul.x, q.ul.y), P(q.ur.x, q.ur.y), P(q.lr.x, q.lr.y), P(q.ll.x, q.ll.y)], np.int32)], 1)
        elif it[0] == 'l':
            cv2.line(img, P(it[1].x, it[1].y), P(it[2].x, it[2].y), 1, 2)
for pts in blocos: cv2.fillPoly(img, [np.array([P(p.x, p.y) for p in pts], np.int32)], 1)
k = lambda r: cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (2 * r + 1, 2 * r + 1))
img = cv2.morphologyEx(img, cv2.MORPH_CLOSE, k(3))
# soleira: os raios do arco (folha aberta e folha fechada) viram barreira; a folha fechada fecha o vão.
# Os raios são esticados um pouco além da ponta e da dobradiça para encostar nos batentes.
sol = []
for c, p0, p3 in soleiras:
    for p in (p0, p3):
        dx, dy = p[0] - c[0], p[1] - c[1]; n = math.hypot(dx, dy); ux, uy = dx / n, dy / n
        a = (c[0] - 4 * ux, c[1] - 4 * uy); b = (p[0] + 10 * ux, p[1] + 10 * uy)
        sol.append((a, b)); cv2.line(img, P(*a), P(*b), 1, 5)
for (xa, ya, xb, yb) in APAGAR: cv2.rectangle(img, P(xa, ya), P(xb, yb), 0, -1)
for (xa, ya, xb, yb) in CORTES: cv2.line(img, P(xa, ya), P(xb, yb), 1, 5)
np.save('parede.npy', img)
pickle.dump(sol, open('soleiras.pkl', 'wb'))
cv2.imwrite('parede.png', (1 - img) * 255)
print('segmentos', len(segs), 'parede', npar, 'soleiras', len(sol))
