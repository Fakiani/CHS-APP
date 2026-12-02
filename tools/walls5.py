import numpy as np, cv2
k=lambda r:cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(2*r+1,2*r+1))
wo=np.load('wall_open.npy').astype(np.uint8); w4=np.load('wall4.npy').astype(np.uint8)
D=w4&(1-cv2.dilate(wo,k(2)))
dt=cv2.distanceTransform(D,cv2.DIST_L2,5)
zone=cv2.dilate((dt>8).astype(np.uint8),k(12))
D2=D&(1-zone)
n,lab,st,_=cv2.connectedComponentsWithStats(D2,8); D2[np.isin(lab,np.where(st[:,4]<300)[0])]=0
m=np.maximum(wo,D2)
np.save('wall5.npy',m)
cv2.imwrite('w5_s.png',cv2.resize((1-m)*255,None,fx=.36,fy=.36,interpolation=cv2.INTER_AREA))
