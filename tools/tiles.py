import pymupdf as fitz, os, json, math, shutil
from PIL import Image, ImageOps
Image.MAX_IMAGE_PIXELS=None
OUT='/home/claude/chs-app/app/src/main/assets/plantas/1andar'
shutil.rmtree(OUT,ignore_errors=True); os.makedirs(OUT)
CX,CY,X1,Y1=330,150,3060,2170; W,H=X1-CX,Y1-CY
S=3.0; T=512
p=fitz.open('/mnt/user-data/uploads/d74b1eee-HR_1__ANDAR_-_REV01.pdf')[0]
pix=p.get_pixmap(matrix=fitz.Matrix(S,S),clip=fitz.Rect(CX,CY,X1,Y1),colorspace=fitz.csGRAY,alpha=False)
im=Image.frombytes('L',(pix.width,pix.height),pix.samples)
levels=[]; lv=0; cur=im; sc=S
while True:
    cur2=cur.point(lambda v: (v//16)*17)
    d=f'{OUT}/t{lv}'; os.makedirs(d)
    nx,ny=math.ceil(cur.width/T),math.ceil(cur.height/T)
    for ty in range(ny):
        for tx in range(nx):
            t=cur2.crop((tx*T,ty*T,min((tx+1)*T,cur.width),min((ty+1)*T,cur.height)))
            if t.getextrema()==(255,255): continue
            t.save(f'{d}/{tx}_{ty}.png',optimize=True,bits=4)
    levels.append(dict(nivel=lv,escala=sc,largura=cur.width,altura=cur.height,nx=nx,ny=ny))
    if cur.width<=1200: break
    cur=cur.resize((cur.width//2,cur.height//2),Image.LANCZOS); sc/=2; lv+=1
json.dump(dict(id='1andar',nome='Retaguarda',pavimento='1º andar',ordem=1,unidade='CHS – Conjunto Hospitalar de Sorocaba',origem=[CX,CY],largura=W,altura=H,tile=T,niveis=levels),open(f'{OUT}/planta.json','w'),ensure_ascii=False,indent=1)
shutil.copy('ambientes.json',f'{OUT}/ambientes.json')
print(levels)
