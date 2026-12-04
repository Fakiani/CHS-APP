# Ambientes da planta do térreo: preenchimento a partir das sementes sobre a máscara de paredes.
# Bolsões fechados por linhas finas (cotas, móveis) vão para o ambiente vizinho; por fim as paredes
# são divididas entre os ambientes dos dois lados (o toque na parede cai no ambiente mais perto).
import numpy as np, cv2, json, collections
from sementes import S
from cfg import Z, X0, Y0, PT_M, ENV
wall = np.load('parede.npy').astype(np.uint8)
H, W = wall.shape
k = lambda r: cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (2 * r + 1, 2 * r + 1))
# contorno do prédio: fecha portas/janelas externas com um fechamento grande e preenche o miolo;
# o que fica fora do contorno vira "parede" (não recebe ambiente)
fech = cv2.morphologyEx(wall | np.load('janelas.npy').astype(np.uint8), cv2.MORPH_CLOSE, k(ENV * Z))
cs, _ = cv2.findContours(fech, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_NONE)
env = np.zeros_like(wall)
for c in cs:
    if cv2.contourArea(c) > 20000 * Z * Z: cv2.drawContours(env, [c], -1, 1, -1)
env = cv2.erode(env, k(2))
wall = wall | (1 - env)
np.save('envoltoria.npy', env)
free = wall == 0
# fora = espaço livre ligado à borda do recorte
n, comp = cv2.connectedComponents(free.astype(np.uint8), connectivity=4)
borda = set(np.unique(np.concatenate([comp[0], comp[-1], comp[:, 0], comp[:, -1]]))) - {0}
fora = np.isin(comp, list(borda)) & free
nomes = []
for nm, _, _ in S:
    if nm not in nomes: nomes.append(nm)
L = np.full((H, W), -1, np.int32)
q = collections.deque()
for nm, x, y in S:
    i = nomes.index(nm)
    px, py = int((x - X0) * Z), int((y - Y0) * Z)
    if not free[py, px]:
        ys, xs = np.nonzero(free[max(0, py - 30):py + 30, max(0, px - 30):px + 30])
        if len(xs) == 0: print('SEM ESPACO', nm); continue
        j = np.argmin((xs - 30) ** 2 + (ys - 30) ** 2); px, py = max(0, px - 30) + xs[j], max(0, py - 30) + ys[j]
    if fora[py, px]: print('VAZOU (semente ligada ao lado de fora)', nm)
    if L[py, px] >= 0 and L[py, px] != i: print('CONFLITO', nm, nomes[L[py, px]])
    L[py, px] = i; q.append((py, px))
while q:
    y, x = q.popleft(); v = L[y, x]
    for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        yy, xx = y + dy, x + dx
        if 0 <= yy < H and 0 <= xx < W and free[yy, xx] and L[yy, xx] < 0:
            L[yy, xx] = v; q.append((yy, xx))
# bolsões: componentes livres sem rótulo e fora do "fora", separados só por linha fina (<= 3 px)
for _ in range(6):
    sem = (free & (L < 0) & ~fora).astype(np.uint8)
    n, comp, st, _ = cv2.connectedComponentsWithStats(sem, connectivity=4)
    mud = 0
    for c in range(1, n):
        x, y, w, h, a = st[c]
        x0, y0, x1, y1 = max(0, x - 5), max(0, y - 5), min(W, x + w + 5), min(H, y + h + 5)
        m = (comp[y0:y1, x0:x1] == c).astype(np.uint8)
        anel = cv2.dilate(m, k(4)) & (1 - m)
        lab = L[y0:y1, x0:x1][anel > 0]; lab = lab[lab >= 0]
        if len(lab) == 0: continue
        v = np.bincount(lab).argmax()
        L[y0:y1, x0:x1][m > 0] = v; mud += 1
    if not mud: break
# paredes e cantos: cresce os rótulos até 14 pt (~25 cm) para dentro das paredes (fora fica de fora)
alvo = ~fora
for _ in range(28):
    vazio = (L < 0) & alvo
    if not vazio.any(): break
    grow = L.copy()
    for dy, dx in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        sh = np.full_like(L, -1)
        ys = slice(max(dy, 0), H + min(dy, 0)); yd = slice(max(-dy, 0), H + min(-dy, 0))
        xs = slice(max(dx, 0), W + min(dx, 0)); xd = slice(max(-dx, 0), W + min(-dx, 0))
        sh[ys, xs] = L[yd, xd]
        pega = vazio & (grow < 0) & (sh >= 0)
        grow[pega] = sh[pega]
    L = grow
np.save('rotulos.npy', L)
out = []
livre_m2 = []
for i, nm in enumerate(nomes):
    m = (L == i).astype(np.uint8)
    cs, _ = cv2.findContours(m, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)
    polys = []
    for c in cs:
        if cv2.contourArea(c) < 60: continue
        a = cv2.approxPolyDP(c, 2.0, True).reshape(-1, 2)
        polys.append([[round(p[0] / Z + X0, 1), round(p[1] / Z + Y0, 1)] for p in a])
    util = ((L == i) & free).sum() / (Z * Z) / (PT_M ** 2)   # área de piso (sem as paredes)
    xs = [s for s in S if s[0] == nm][0]
    out.append(dict(id=i + 1, nome=nm, x=xs[1], y=xs[2], poligonos=polys, area_m2=round(util, 2)))
json.dump(out, open('ambientes.json', 'w'), ensure_ascii=False)
for o in out: print(f"{o['id']:3d} {o['nome']:32s} {o['area_m2']:7.2f} m²  partes={len(o['poligonos'])}")
print('livre sem ambiente (dentro) %:', round(100 * ((L < 0) & free & ~fora).sum() / max(1, (free & ~fora).sum()), 2))
rng = np.random.default_rng(3); col = rng.integers(70, 255, (len(nomes), 3))
vis = np.full((H, W, 3), 255, np.uint8); vis[L >= 0] = col[L[L >= 0]]; vis[wall > 0] = (vis[wall > 0] * 0.45).astype(np.uint8)
vis[fora] = (235, 235, 235)
for nm, x, y in S:
    i = nomes.index(nm)
    cv2.putText(vis, str(i + 1), (int((x - X0) * Z) - 12, int((y - Y0) * Z) + 8), cv2.FONT_HERSHEY_SIMPLEX, 0.9, (0, 0, 0), 2)
cv2.imwrite('vis.png', vis)
