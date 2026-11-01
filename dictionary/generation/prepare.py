from pathlib import Path
import json,re,unicodedata,collections
root=Path('/workspace/scratch/575aeebb0aeb');p=root/'tmp/dictionary-5000'
book=json.loads((root/'project/MedStudy/app/src/main/assets/dictionary/book-glossary-v2.json').read_text());raw=json.loads((p/'ta2-records.json').read_text())
def key(s):return re.sub(r'\s+',' ',''.join(c for c in unicodedata.normalize('NFD',s.lower()) if not unicodedata.combining(c))).strip()
chosen={key(e['latin']):dict(e,uz='; '.join(dict.fromkeys(x['uz'] for x in e['senses'])),ru='',origin='book',id='book:'+key(e['latin'])) for e in book['entries']}
remote={}
for x in raw:
 t=x.get('term',{});la=t.get('la','').strip();en=t.get('en','').strip();k=key(la)
 if not la or not en or x['level'].startswith('H') or not re.fullmatch('[A-Za-zÀ-ž -]+',la) or len(la.split())>14:continue
 if k not in chosen and k not in remote:remote[k]={'latin':la,'en':en,'uz':'','ru':'','senses':[],'origin':'english','id':'ta2:'+str(x['id']),'enSourceId':x['id']}
remaining=list(remote.items());singles=[(k,v) for k,v in remaining if ' ' not in k];chosen.update(singles)
remaining=[(k,v) for k,v in remaining if k not in chosen];needed=5000-len(chosen)
for i in range(needed):k,v=remaining[i*len(remaining)//needed];chosen[k]=v
assert len(chosen)==5000
es=sorted(chosen.values(),key=lambda e:key(e['latin']))
(p/'work.json').write_text(json.dumps({'schema':3,'bookSource':book['source'],'entries':es},ensure_ascii=False,indent=2))
words=collections.Counter(w.lower() for e in es if e['origin']=='english' for w in re.findall(r"[A-Za-z]+(?:'[a-z]+)?",e['en']))
(p/'english-vocabulary.txt').write_text('\n'.join(f'{w}\t{n}' for w,n in words.most_common()))
print('rows',len(es),'book',sum(e['origin']=='book' for e in es),'EN missing',sum(not e['en'] for e in es),'vocab',len(words));print(words.most_common(200))
