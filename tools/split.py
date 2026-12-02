import pymupdf as fitz, pickle
dr=pickle.load(open('dr.pkl','rb'))
W,H=3370,2383
def build(sel,name):
    o=fitz.open(); q=o.new_page(width=W,height=H); s=q.new_shape(); n=0
    for g in dr:
        if not sel(g): continue
        for it in g['items']:
            if it[0]=='l': s.draw_line(it[1],it[2])
            elif it[0]=='re': s.draw_rect(it[1])
            elif it[0]=='c': s.draw_bezier(*it[1:])
            elif it[0]=='qu': s.draw_quad(it[1])
        if g['type']=='f': s.finish(color=None,fill=(0,0,0),closePath=g.get('closePath',False))
        else: s.finish(color=(0,0,0),width=g.get('width') or .3)
        n+=1
    s.commit(); o.save(name,garbage=3,deflate=True); print(name,n)
build(lambda g:g['type']=='f','text.pdf')
build(lambda g:g['type']!='f' and abs((g.get('width') or 0)-0.71)<.01,'walls.pdf')
build(lambda g:g['type']!='f','lines.pdf')
