"""Compare the active catalog with the 1.2.13 source ZIP and the explicit review patch.
Usage: python3 audit.py /absolute/path/MedStudy-1.2.13-source.zip
This checks preservation and provenance, not medical expert correctness.
"""
import json,sys,zipfile,collections,csv
from pathlib import Path
here=Path(__file__).resolve().parent;project=here.parent.parent
now=json.loads((project/'app/src/main/assets/dictionary/catalog-v3.json').read_text())
with zipfile.ZipFile(sys.argv[1]) as z:old=json.loads(z.read('MedStudy/app/src/main/assets/dictionary/catalog-v3.json'))
patch=json.loads((here/'corrections.json').read_text());changes={(x['id'],x['language']):x for x in patch};oldby={x['id']:x for x in old['entries']}
assert len(now['entries'])==len(oldby)==9468
seen=set();reviewids=set()
for e in now['entries']:
 a=oldby[e['id']];assert e['id'] not in seen;seen.add(e['id'])
 for k in ['id','latin','origin','en','enSourceId','senses','userUz','userSourceSha256','userRu','userRuSourceSha256']:
  assert e.get(k)==a.get(k),(e['latin'],k)
 for lang in ['uz','ru']:
  c=changes.get((e['id'],lang))
  if c:
   assert (a[lang],e[lang])==(c['before'],c['after'])
   assert not a.get('userUz' if lang=='uz' else 'userRu')
   if lang=='uz':assert a['origin']!='book'
  else:assert a[lang]==e[lang],(e['latin'],lang)
 for lang,item in e.get('reviewedTranslations',{}).items():
  assert item['value']==e[lang] and item['reviewId'] not in reviewids
  assert item['sourceId'] in {'kolesnikov-ta98','qosimov-2006','usmanxodjayev-2021','author-glossary'}
  reviewids.add(item['reviewId'])
 if e.get('translationScope')=='UZ_RU':assert e['uz'] and not e['en'] and e['ru']==e['userRu'] and 'uz' in e['reviewedTranslations']
 if e.get('translationScope')=='RU':assert not e['uz'] and not e['en'] and e['ru']==e['userRu']
assert len(reviewids)==now['translationReview']['alignedCells']==1285
assert len(patch)==1022
assert sum(bool(e['uz']) for e in now['entries'])==7914
assert sum(e.get('translationScope')=='RU' for e in now['entries'])==1554
assert sum(e.get('translationScope')=='UZ_RU' for e in now['entries'])==100
assert sum(bool(e.get('userUz')) for e in now['entries'])==3512
assert sum(bool(e.get('userRu')) for e in now['entries'])==4115
with (here/'complete-audit.csv').open() as f:assert sum(1 for _ in csv.DictReader(f))==9468*3
print('PASS: every head/language audited; all Latin/English/author/book data preserved; exactly 1022 authorized cell edits; no speculative missing glosses filled.')
