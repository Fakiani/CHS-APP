# Imagem de conferência: planta + ambientes coloridos com número; legenda ao lado.
import pymupdf as fitz, json, sys, numpy as np
from PIL import Image, ImageDraw, ImageFont
from paredes_cfg import X0, Y0, X1, Y1
PDF, OUT = sys.argv[1], sys.argv[2]
S = 1.0
pix = fitz.open(PDF)[0].get_pixmap(matrix=fitz.Matrix(S, S), clip=fitz.Rect(X0, Y0, X1, Y1))
base = Image.frombytes('RGB', (pix.width, pix.height), pix.samples).convert('RGBA')
amb = json.load(open('ambientes.json'))
ov = Image.new('RGBA', base.size, (0, 0, 0, 0)); d = ImageDraw.Draw(ov)
rng = np.random.default_rng(7)
fn = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 15)
fl = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf', 15)
for a in amb:
    c = tuple(int(v) for v in rng.integers(60, 230, 3))
    for p in a['poligonos']:
        pts = [((x - X0) * S, (y - Y0) * S) for x, y in p]
        d.polygon(pts, fill=c + (95,), outline=c + (255,))
img = Image.alpha_composite(base, ov)
d = ImageDraw.Draw(img)
for a in amb:
    x, y = (a['x'] - X0) * S, (a['y'] - Y0) * S
    t = str(a['id']); w = d.textlength(t, font=fn)
    d.ellipse((x - 13, y - 13, x + 13, y + 13), fill=(20, 33, 61, 255))
    d.text((x - w / 2, y - 9), t, font=fn, fill=(255, 255, 255, 255))
# legenda
lw = 360
out = Image.new('RGB', (img.width + lw, img.height), 'white'); out.paste(img.convert('RGB'), (0, 0))
d = ImageDraw.Draw(out)
yy = 12
for a in amb:
    d.text((img.width + 14, yy), f"{a['id']:>2}  {a['nome']}", font=fl, fill=(0, 0, 0)); yy += 21
out.save(OUT)
print(out.size)
