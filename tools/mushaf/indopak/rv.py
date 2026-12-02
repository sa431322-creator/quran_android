# Review sheet for moves.txt: the printed pages P1 (right) and P2 (left) side by side in rv.png,
# and the line ends inside an ayah of the automatic split (the layout written with moves.txt
# emptied, copied to .cache/base_pages.json), to compare with the print by eye.
#
#   python tools/mushaf/indopak/rv.py 10 11
import json, os, sys, cv2, numpy as np, sqlite3
C=os.path.join(os.path.dirname(os.path.abspath(__file__)), '.cache') + os.sep
L=json.load(open(C+'base_pages.json',encoding='utf8'))['pages']
db=sqlite3.connect(C+'ayahinfo.db')
def crop(p):
  im=cv2.imread(C+f'print/{p}.png',cv2.IMREAD_UNCHANGED)
  a=im[:,:,3:4]/255.0; rgb=im[:,:,:3]*a+255*(1-a)
  c=rgb[60:1990,60:1222].astype(np.uint8)
  c=cv2.resize(c,(c.shape[1]*55//100,c.shape[0]*55//100),interpolation=cv2.INTER_AREA)
  for i in range(15):  # line numbers on the right margin
    y=int((i+0.6)*c.shape[0]/15)
  return c
ps=[int(x) for x in sys.argv[1:]]
ims=[crop(p) for p in ps]
gap=np.full((ims[0].shape[0],14,3),255,np.uint8)
out=ims[0] if len(ims)==1 else np.hstack([ims[1],gap,ims[0]])  # right = first page (RTL)
cv2.imwrite(C+'rv.png',out)
for p in ps:
  page=L[p-1]; lines={l:t.split('|') for l,t in page['l']}
  rows=list(db.execute('select line_number,sura_number,ayah_number from glyphs where page_number=?',(p+1,)))
  ay={}
  for l,s,a in rows: ay.setdefault(l,[]).append(f'{s}:{a}')
  ls=sorted(lines); outl=[]
  for i,l in enumerate(ls[:-1]):
    n=ls[i+1]
    if ay.get(l,[''])[-1]==ay.get(n,['x'])[0] and p not in (1,2,136,137):
      outl.append(f'{l}: …{" ".join(lines[l][-2:])} | {" ".join(lines[n][:2])}…')
  print(f'== {p} (right)' if p==ps[0] and len(ps)>1 else f'== {p}' + (' (left)' if len(ps)>1 else ''))
  print('\n'.join(outl))
