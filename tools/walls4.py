import pymupdf as fitz, numpy as np, cv2
Z=2; CX,CY,X1,Y1=330,150,3060,2170
p=fitz.open('walls.pdf')[0]; pix=p.get_pixmap(matrix=fitz.Matrix(Z,Z),clip=fitz.Rect(CX,CY,X1,Y1),colorspace=fitz.csGRAY)
w=(np.frombuffer(pix.samples,np.uint8).reshape(pix.height,pix.width)<215).astype(np.uint8)
k=lambda r:cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(2*r+1,2*r+1))
m=cv2.morphologyEx(w,cv2.MORPH_CLOSE,k(6))
m=cv2.morphologyEx(m,cv2.MORPH_OPEN,k(3))
n,lab,st,_=cv2.connectedComponentsWithStats(m,8)
m[np.isin(lab,np.where(st[:,4]<500)[0])]=0
np.save('wall4.npy',m)
cv2.imwrite('w4_s.png',cv2.resize((1-m)*255,None,fx=.36,fy=.36,interpolation=cv2.INTER_AREA))
