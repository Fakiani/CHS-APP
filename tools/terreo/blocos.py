# Blocos de imagem (tiles) da planta do térreo + planta.json + cópia do ambientes.json para o app.
import pymupdf as fitz, os, json, math, shutil, sys
from PIL import Image
from paredes_cfg import X0, Y0, X1, Y1
Image.MAX_IMAGE_PIXELS = None
PDF = sys.argv[1]
ID = 'terreo-rm'
OUT = os.path.join(os.path.dirname(__file__), '..', '..', 'app/src/main/assets/plantas', ID)
shutil.rmtree(OUT, ignore_errors=True); os.makedirs(OUT)
W, H = X1 - X0, Y1 - Y0
S = 3.0; T = 512
p = fitz.open(PDF)[0]
pix = p.get_pixmap(matrix=fitz.Matrix(S, S), clip=fitz.Rect(X0, Y0, X1, Y1), colorspace=fitz.csGRAY, alpha=False)
im = Image.frombytes('L', (pix.width, pix.height), pix.samples)
levels = []; lv = 0; cur = im; sc = S
while True:
    cur2 = cur.point(lambda v: (v // 16) * 17)
    d = f'{OUT}/t{lv}'; os.makedirs(d)
    nx, ny = math.ceil(cur.width / T), math.ceil(cur.height / T)
    for ty in range(ny):
        for tx in range(nx):
            t = cur2.crop((tx * T, ty * T, min((tx + 1) * T, cur.width), min((ty + 1) * T, cur.height)))
            if t.getextrema() == (255, 255): continue
            t.save(f'{d}/{tx}_{ty}.png', optimize=True, bits=4)
    levels.append(dict(nivel=lv, escala=sc, largura=cur.width, altura=cur.height, nx=nx, ny=ny))
    if cur.width <= 1200: break
    cur = cur.resize((cur.width // 2, cur.height // 2), Image.LANCZOS); sc /= 2; lv += 1
json.dump(dict(id=ID, nome='Ressonância magnética', pavimento='Térreo', ordem=0,
               unidade='CHS – Conjunto Hospitalar de Sorocaba', origem=[X0, Y0], largura=W, altura=H, tile=T, niveis=levels),
          open(f'{OUT}/planta.json', 'w'), ensure_ascii=False, indent=1)
shutil.copy('ambientes.json', f'{OUT}/ambientes.json')
print(levels)
