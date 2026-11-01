import json,copy,hashlib,collections,csv
from pathlib import Path
p=Path(__file__).parent
before=json.loads((p/'before.json').read_text());a=copy.deepcopy(before);rs=json.loads((p/'review-rows.json').read_text());new=json.loads((p/'new-uz.json').read_text());dec={};fix={}
for f in p.glob('decisions-*.txt'):
 for l in f.read_text().splitlines():
  n,ks,why=l.split('|',2)
  for k in ks.split(','):
   key=(int(n),k);assert key not in dec,key;dec[key]=why
for l in (p/'fixes-protected.txt').read_text().splitlines():
 n,k,v=l.split('|',2);fix[int(n),k]=v
# Ranges were read individually, English reviewed separately in all 3909 rows.
assert len(rs)==6991
assert all(k=='latin' or k in rs[n-1]['check'] for (n,k) in dec)
by={e['id']:e for e in a['entries']};removed={};cleared=[];ledger=[]
for n,r in enumerate(rs,1):
 e=by[r['id']];protected=bool(e.get('userUz') or e.get('userRu') or e['origin']=='book')
 bad={k:why for (i,k),why in dec.items() if i==n}
 if bad and not protected:removed[e['id']]={'entry':copy.deepcopy(e),'decisions':bad,'reviewOrdinal':n}
 for k in r['check']:
  reason=bad.get(k);action='kept'
  if e['id'] in removed:action='entry-removed'
  elif reason:
   assert not (k=='uz' and (e.get('userUz') or e['origin']=='book'))
   assert not (k=='ru' and e.get('userRu'))
   replacement=fix.get((n,k),'');action='replaced' if replacement else 'cleared'
   cleared.append({'id':e['id'],'latin':e['latin'],'language':k,'before':e[k],'after':replacement,'reason':reason})
   e[k]=replacement
  ledger.append({'ordinal':n,'id':e['id'],'latin':e['latin'],'language':k,'before':r[k],'action':action,'after':e[k] if e['id'] not in removed else '', 'reason':reason or ('Another translation of this entry was rejected' if action=='entry-removed' else 'Medical meaning accepted in individual assistant review')})
 # Malformed Latin decisions are retained in archive; no protected Latin is modified.
for e in new:
 t=by[e['id']];assert t['uz']=='' and t.get('userRu') and e['id'] not in removed;t['uz']=e['uz']
 ledger.append({'ordinal':'new-'+str(e['ordinal']),'id':e['id'],'latin':t['latin'],'language':'uz','before':'','action':'added','after':t['uz'],'reason':'Missing Uzbek translated medically from supplied Russian'})
a['entries']=[e for e in a['entries'] if e['id'] not in removed]
reviewed=collections.defaultdict(dict)
for l in ledger:
 if l['action'] in ['kept','replaced','added'] and l['id'] not in removed:
  reviewed[l['id']][l['language']]={'value':l['after'],'reviewId':f"A130-{l['ordinal']}-{l['language']}",'method':'assistant-medical-semantic-review'}
for e in a['entries']:
 e.pop('translationScope',None)
 langs=[k.upper() for k in ['uz','ru','en'] if e.get(k,'').strip()]
 e['availableLanguages']=langs
 if len(langs)!=3:e['translationScope']='_'.join(langs)
 if reviewed[e['id']]:e['assistantReviewedTranslations']=reviewed[e['id']]
 assert e['uz'].strip(),e['id']
for original in before['entries']:
 if original.get('userUz') or original.get('userRu') or original['origin']=='book':
  e=by[original['id']];assert original['id'] not in removed
  for k in ['latin','senses','userUz','userRu','userSourceSha256','userRuSourceSha256']:
   assert e.get(k)==original.get(k),(e['id'],k)
  if original.get('userUz') or original['origin']=='book':assert e['uz']==original['uz']
  if original.get('userRu'):assert e['ru']==original['ru'] and e['uz'].strip()
c=a['coverage'];es=a['entries'];count=lambda f:sum(bool(f(e)) for e in es)
c.update(entries=len(es),bookEntries=count(lambda e:e['origin']=='book'),englishEntries=count(lambda e:e['en']),uzbekEntries=count(lambda e:e['uz']),russianEntries=count(lambda e:e['ru']),russianOnlyEntries=0,uzbekRussianEntries=count(lambda e:e.get('translationScope')=='UZ_RU'),englishBasedUzbekEntries=count(lambda e:e['origin']=='english' and not e.get('userUz') and not e.get('reviewedTranslations',{}).get('uz')),sourceAlignedUzbekEntries=count(lambda e:e.get('reviewedTranslations',{}).get('uz')),sourceAlignedRussianEntries=count(lambda e:e.get('reviewedTranslations',{}).get('ru')))
a['russianOnlyEntryCount']=0;a['uzbekRussianEntryCount']=c['uzbekRussianEntries'];a['schema']=4
a['translationReview']['alignedCells']=sum(len(e.get('reviewedTranslations',{})) for e in es)
def sha(v):return hashlib.sha256(json.dumps(v,ensure_ascii=False,sort_keys=True,separators=(',',':')).encode()).hexdigest()
a['assistantReview']={'edition':'1.3.0','kind':'individual-medical-semantic-review','expertValidated':False,'sourceRequired':False,'reviewedOriginalEntries':len(rs),'reviewedOriginalCells':sum(len(e['check']) for e in rs),'addedUzbekTranslations':len(new),'removedEntries':len(removed),'clearedTranslations':sum(x['after']=='' for x in cleared),'replacedTranslations':len(fix),'activeReviewedCells':sum(len(e.get('assistantReviewedTranslations',{})) for e in es),'ledgerSha256':sha(ledger),'originalCatalogSha256':hashlib.sha256((p/'before.json').read_bytes()).hexdigest(),'reviewDate':'2026-10-29'}
for name,obj in [('catalog-v4.json',a),('removed-entries.json',list(removed.values())),('cleared-translations.json',cleared),('review-ledger.json',ledger)]:
 (p/name).write_text(json.dumps(obj,ensure_ascii=False,indent=2)+'\n')
with (p/'review-ledger.csv').open('w') as f:
 w=csv.DictWriter(f,fieldnames=list(ledger[0]));w.writeheader();w.writerows(ledger)
print(json.dumps({'coverage':c,'review':a['assistantReview']},ensure_ascii=False,indent=2))
