import numpy as np, cv2, json, collections
from seeds import S
Z=2; CX,CY=330,150
wall=np.load('wall5.npy'); F=np.load('foot.npy')
n,lab,st,_=cv2.connectedComponentsWithStats(wall,8)
small=np.isin(lab,np.where(st[:,4]<300)[0]); wall=wall.copy(); wall[small]=0
k=lambda r:cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(2*r+1,2*r+1))
wc=cv2.morphologyEx(wall,cv2.MORPH_CLOSE,k(18))
free=(F>0)&(wc==0)
H,W=free.shape
L=np.full((H,W),-1,np.int32)
q=collections.deque()
for i,(nm,x,y) in enumerate(S):
    px,py=int((x-CX)*Z),int((y-CY)*Z)
    if not free[py,px]:
        ys,xs=np.nonzero(free[max(0,py-30):py+30,max(0,px-30):px+30])
        if len(xs)==0: print('SEM ESPACO',nm); continue
        j=np.argmin((xs-30)**2+(ys-30)**2); px,py=max(0,px-30)+xs[j],max(0,py-30)+ys[j]
    if L[py,px]>=0: print('CONFLITO',nm,S[L[py,px]][0])
    L[py,px]=i; q.append((py,px))
while q:
    y,x=q.popleft(); v=L[y,x]
    for dy,dx in ((1,0),(-1,0),(0,1),(0,-1)):
        yy,xx=y+dy,x+dx
        if 0<=yy<H and 0<=xx<W and free[yy,xx] and L[yy,xx]<0:
            L[yy,xx]=v; q.append((yy,xx))
np.save('labels.npy',L)
out=[]
for i,(nm,x,y) in enumerate(S):
    m=(L==i).astype(np.uint8)
    # devolve a meia-parede para a sala (fecha frestas da porta)
    m=cv2.morphologyEx(m,cv2.MORPH_CLOSE,k(3))
    cs,_=cv2.findContours(m,cv2.RETR_EXTERNAL,cv2.CHAIN_APPROX_SIMPLE)
    polys=[]
    for c in cs:
        if cv2.contourArea(c)<60: continue
        a=cv2.approxPolyDP(c,2.0,True).reshape(-1,2)
        polys.append([[round(p[0]/Z+CX,1),round(p[1]/Z+CY,1)] for p in a])
    area=m.sum()/(Z*Z)/(31.515**2)
    out.append(dict(id=i+1,nome=nm,x=x,y=y,poligonos=polys,area_m2=round(area,1)))
    if area<1: print('PEQUENA',nm,round(area,2))
json.dump(out,open('ambientes.json','w'),ensure_ascii=False)
# imagem de conferência
rng=np.random.default_rng(3); col=rng.integers(60,255,(len(S),3))
vis=np.full((H,W,3),255,np.uint8); vis[L>=0]=col[L[L>=0]]; vis[wall>0]=0
for i,(nm,x,y) in enumerate(S):
    cv2.putText(vis,str(i+1),(int((x-CX)*Z)-10,int((y-CY)*Z)+5),cv2.FONT_HERSHEY_SIMPLEX,0.7,(0,0,0),2)
cv2.imwrite('vis.png',vis)
print('ok',len(out),'nao atribuido %',round(100*((L<0)&free).sum()/free.sum(),2))
