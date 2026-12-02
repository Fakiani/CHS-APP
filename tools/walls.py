import pymupdf as fitz, numpy as np, cv2
Z=2; CX,CY,X1,Y1=330,150,3060,2170
def ren(f,z):
    p=fitz.open(f)[0]; pix=p.get_pixmap(matrix=fitz.Matrix(z,z),clip=fitz.Rect(CX,CY,X1,Y1),colorspace=fitz.csGRAY)
    return np.frombuffer(pix.samples,np.uint8).reshape(pix.height,pix.width).copy()
w=ren('walls.pdf',Z)<160
k=lambda r:cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(2*r+1,2*r+1))
m=cv2.morphologyEx(w.astype(np.uint8),cv2.MORPH_CLOSE,k(2))
m=cv2.morphologyEx(m,cv2.MORPH_OPEN,k(3))
cv2.imwrite('wall_open.png',(1-m)*255)
np.save('wall_open.npy',m)
# footprint from all lines
a=ren('lines.pdf',Z)<200
fp=cv2.dilate(a.astype(np.uint8),k(6))
cnts,_=cv2.findContours(fp,cv2.RETR_EXTERNAL,cv2.CHAIN_APPROX_SIMPLE)
F=np.zeros_like(fp); cv2.drawContours(F,[c for c in cnts if cv2.contourArea(c)>200000],-1,1,-1)
F=cv2.erode(F,k(6))
np.save('foot.npy',F); cv2.imwrite('foot.png',F*255)
print(m.shape, F.sum())
