import json,time,re,os
from pathlib import Path
import ctranslate2,sentencepiece as spm
root=Path('/workspace/scratch/575aeebb0aeb');p=root/'tmp/dictionary-5000';sp=spm.SentencePieceProcessor(model_file='/tmp/medstudy-nllb/sentencepiece.bpe.model');t=ctranslate2.Translator('/tmp/medstudy-nllb',compute_type='int8',inter_threads=2,intra_threads=4)
cachefile=p/'mt-cache.json';cache=json.loads(cachefile.read_text()) if cachefile.exists() else {}
def translate(values,src,tgt):
 vals=list(dict.fromkeys(v for v in values if v.strip()));todo=[v for v in vals if src+'|'+tgt+'|'+v not in cache]
 for a in range(0,len(todo),64):
  batch=todo[a:a+64];start=time.monotonic()
  tokens=[[src]+sp.encode(v,out_type=str)+['</s>'] for v in batch]
  result=t.translate_batch(tokens,target_prefix=[[tgt]]*len(batch),beam_size=3,max_batch_size=32,max_decoding_length=96,repetition_penalty=1.1,no_repeat_ngram_size=4)
  for text,out in zip(batch,result):cache[src+'|'+tgt+'|'+text]=sp.decode(out.hypotheses[0][1:]).strip()
  tmp=cachefile.with_suffix('.tmp');tmp.write_text(json.dumps(cache,ensure_ascii=False));tmp.replace(cachefile)
  print(src,tgt,a+len(batch),'/',len(todo),'batch sec',round(time.monotonic()-start,1),flush=True)
 return {v:cache[src+'|'+tgt+'|'+v] for v in vals}
doc=json.loads((p/'work.json').read_text());es=doc['entries']
# PDF Uzbek is immutable. Only its missing English comparison gloss is filled here.
missing=[e for e in es if not e['en']];eng=translate([e['uz'] for e in missing],'uzn_Latn','eng_Latn')
for e in missing:e['en']=eng[e['uz']];e['enMethod']='from-book-uz'
(p/'work-en.json').write_text(json.dumps(doc,ensure_ascii=False,indent=2));print('EN COMPLETE',flush=True)
ru=translate([e['en'] for e in es],'eng_Latn','rus_Cyrl')
for e in es:e['ru']=ru[e['en']]
(p/'work-en-ru.json').write_text(json.dumps(doc,ensure_ascii=False,indent=2));print('RU COMPLETE',flush=True)
words=[line.split('\t')[0] for line in (p/'english-vocabulary.txt').read_text().splitlines()]
uzwords=translate(words,'eng_Latn','uzn_Latn');(p/'uz-words.json').write_text(json.dumps(uzwords,ensure_ascii=False,indent=2));print('VOCAB COMPLETE',flush=True)
# Full-phrase translations are retained as a fallback for clauses outside the controlled noun-phrase grammar.
extra=[e['en'] for e in es if e['origin']=='english'];uz=translate(extra,'eng_Latn','uzn_Latn');(p/'uz-phrases.json').write_text(json.dumps(uz,ensure_ascii=False,indent=2));print('ALL TRANSLATIONS COMPLETE',flush=True)
