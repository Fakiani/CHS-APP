# Extrai os desenhos do PDF já girados para as coordenadas exibidas (pickle).
import pymupdf as fitz, pickle, sys
p = fitz.open(sys.argv[1])[0]
M = p.rotation_matrix
out = []
for g in p.get_drawings():
    its = []
    for it in g['items']:
        if it[0] == 'l': its.append(('l', it[1] * M, it[2] * M))
        elif it[0] == 'c': its.append(('c',) + tuple(q * M for q in it[1:5]))
        elif it[0] == 're': its.append(('qu', it[1].quad * M))
        elif it[0] == 'qu': its.append(('qu', it[1] * M))
    out.append(dict(type=g['type'], width=g.get('width'), color=g.get('color'), fill=g.get('fill'),
                    items=its, rect=fitz.Rect(g['rect'] * M).normalize()))
pickle.dump(out, open('vetores.pkl', 'wb'))
print(len(out))
