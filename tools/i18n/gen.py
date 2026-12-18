"""Generates app/src/main/res/values*/strings.xml from the tab-separated tables in this folder.

Each line: key<TAB>English<TAB>Russian. Run: python3 tools/i18n/gen.py
"""
import sys,glob,os,re
ROOT=os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','..'))
from xml.sax.saxutils import escape
rows=[]
for f in sorted(glob.glob(os.path.join(os.path.dirname(os.path.abspath(__file__)),'*.tsv'))):
    for line in open(f,encoding='utf-8'):
        line=line.rstrip('\n')
        if not line.strip() or line.startswith('#'): continue
        parts=line.split('\t')
        if len(parts)!=3: sys.exit(f"bad line in {f}: {line!r}")
        rows.append(parts)
names=[r[0] for r in rows]
dups={n for n in names if names.count(n)>1}
if dups: sys.exit(f"dups: {dups}")
def esc(t):
    import re as _re
    if not _re.search(r"%\d+\$", t): t=t.replace("%%","%")
    t=escape(t).replace("'","\\'").replace('"','\\"')
    if t.startswith('@') or t.startswith('?'): t='\\'+t
    return t
def write(path,idx):
    os.makedirs(os.path.dirname(path),exist_ok=True)
    with open(path,'w',encoding='utf-8') as o:
        o.write('<?xml version="1.0" encoding="utf-8"?>\n<!-- Generated from translation tables; keep keys in sync across locales. -->\n<resources>\n')
        for r in rows:
            plain = '%' in r[idx] and not re.search(r'%\d+\$', r[1] + r[2])
            attr = ' formatted="false"' if plain else ''
            o.write(f'    <string name="{r[0]}"{attr}>{esc(r[idx])}</string>\n')
        o.write('</resources>\n')
write(os.path.join(ROOT,'app/src/main/res/values/strings.xml'),1)
write(os.path.join(ROOT,'app/src/main/res/values-ru/strings.xml'),2)
print(len(rows),"strings")
