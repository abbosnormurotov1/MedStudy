import json,re,collections
from pathlib import Path
p=Path('/workspace/scratch/575aeebb0aeb/tmp/dictionary-5000')
words=json.loads((p/'uz-words.json').read_text());phrases=json.loads((p/'uz-phrases.json').read_text());doc=json.loads((p/'work-reviewed-en.json').read_text())
lex={k.lower():v for k,v in words.items()}
# Reuse short, unambiguous textbook glosses as vocabulary constraints. Clinical overrides below disambiguate anatomy.
for e in doc['entries']:
 if e['origin']=='book' and ';' not in e['en'] and ';' not in e['uz'] and len(e['en'].split())<=3 and len(e['uz'].split())<=4:
  lex[e['en'].lower()]=e['uz']
manual=dict(line.split('\t',1) for line in (p/'medical_uz.tsv').read_text().splitlines());lex.update(manual)
# Low-resource MT can hallucinate rare scientific stems; preserve a scientific loanword instead.
for _word in words:
 if _word not in manual and not any(_word==e['en'].lower() and e['origin']=='book' and ';' not in e['uz'] and len(e['uz'].split())<=4 for e in doc['entries']):
  _v=_word.replace('ph','f').replace('th','t').replace('ch','x').replace('rh','r').replace('qu','kv').replace('y','i').replace('w','v').replace('ck','k')
  _v=re.sub(r'c(?=[ei])','s',_v).replace('c','k')
  lex[_word]=_v
lex.update({'thyroid':'qalqonsimon','crura':'oyoqchalar','crus':'oyoqcha','aditus':'kirish','epicondyle':'bo‘g‘im usti bo‘rtig‘i','phalanx':'falanga','phalanges':'falangalar','hallux':'oyoq bosh barmog‘i','pollex':'qo‘l bosh barmog‘i','digit':'barmoq','digits':'barmoqlar','constrictor':'toraytiruvchi mushak','cartilages':'tog‘aylar','condyles':'bo‘g‘im bo‘rtiqlari','tubules':'naychalar','aortic':'aorta','coracoid':'tumshuqsimon','pisiform':'no‘xatsimon','sphenoid':'ponasimon suyak','sacrum':'dumg‘aza suyagi','coccyx':'dum suyagi','inguinal':'chov','gluteal':'dumba','dental':'tish','labial':'lab','orbital':'ko‘z kosasi','vestibular':'dahliz','perineal':'oraliq','palpebral':'qovoq','metacarpal':'kaft','metatarsal':'oyoq kafti','cystic':'qovuq','vaginal':'qin','uterine':'bachadon','ovarian':'tuxumdon','testicular':'moyak','mesenteric':'ichaktutqich','splenic':'taloq','cephalic':'bosh','cecum':'ko‘richak','caecum':'ko‘richak','diaphragm':'diafragma','mediastinal':'ko‘ks oralig‘i','mediastinum':'ko‘ks oralig‘i','bronchial':'bronx','thalamic':'talamus','hypothalamic':'gipotalamus','optic':'ko‘ruv','olfactory':'hid biluv','auditory':'eshituv','trochlear':'g‘altaksimon','oculomotor':'ko‘zni harakatlantiruvchi','recurrent':'qaytuvchi','fibularis':'kichik boldir','adductor hallucis':'oyoq bosh barmog‘ini yaqinlashtiruvchi mushak','abductor hallucis':'oyoq bosh barmog‘ini uzoqlashtiruvchi mushak','adductor pollicis':'qo‘l bosh barmog‘ini yaqinlashtiruvchi mushak','abductor digiti minimi of hand':'qo‘l jimjilog‘ini uzoqlashtiruvchi mushak','abductor digiti minimi of foot':'oyoq jimjilog‘ini uzoqlashtiruvchi mushak'})
nounmods=set('renal hepatic pulmonary gastric cardiac cerebral cerebellar pharyngeal laryngeal lingual facial meningeal pelvic humeral femoral tibial fibular ulnar radial nasal spinal vertebral cervical thoracic frontal parietal occipital temporal ethmoidal sacral lumbar iliac brachial palatine palmar plantar suprarenal jugular carotid coronary parotid pancreatic prostatic urinary inguinal gluteal dental labial orbital vestibular perineal palpebral metacarpal metatarsal cystic vaginal uterine ovarian testicular mesenteric splenic cephalic mediastinal bronchial thalamic hypothalamic'.split())
nounmods.update('colic buccal corneal scrotal glossopharyngeal corneal conjunctival subclavian subscapular suprascapular iliolumbar calcaneofibular calcaneotibial brachioradial iliofemoral ischiofemoral pubofemoral ischial palpebral suprameatal auricular axillary carpal digital umbilical mandibular zygomatic medullary cranial scalp mammary costal diaphragmatic sublingual mastoid coccygeal bone muscle nerve artery vein heart lung kidney liver skin blood lymph eye ear nose mouth tongue tooth hand foot neck tendon gland rib cartilage bladder penis testis uterus'.split())
possessed=('si','sı','gi','g‘i','yi','ti','ri','zi','mi','li')
def poss(s):
 # Existing compound possessives, including anatomical bone names, do not take a second suffix.
 if s.endswith(possessed) or s.endswith('lari'):return s
 last=s.split()[-1]
 if last.endswith('q'):return s[:-1]+'g‘i'
 if last.endswith('k') and last not in {'chok','yuk'}:return s[:-1]+'gi'
 return s+('si' if s[-1:].lower() in 'aeiou‘' else 'i')
def gen(s):return s if s.endswith('ning') else s+'ning'
def clean(s):
 s=s.replace("'",'‘').replace('’','‘').replace(' ⁇ ',' ').strip(' .')
 return re.sub(r'\s+',' ',s)
maxlen=max(len(k.split()) for k in lex)
def translate(text,depth=0):
 text=re.sub(r'\s+',' ',text.lower().strip())
 if text in lex:return clean(lex[text])
 if depth>10:return clean(phrases.get(text,words.get(text,text)))
 if ' of ' not in text:
  m=re.match(r'^(abductor|adductor|flexor|extensor|levator|depressor) (.+)$',text)
  if m:
   rest=m[2];obj=None
   for pattern,target in [('digiti minimi','jimjiloq'),('pollicis','qo‘l bosh barmog‘i'),('hallucis','oyoq bosh barmog‘i'),('digitorum','barmoqlar'),('carpi','bilak'),('labii','lab'),('palpebrae','qovoq')]:
    if pattern in rest:obj=target;break
   if obj:
    descriptors=[lex[v] for v in ['longus','brevis','magnus','minimus'] if v in rest]
    action=manual[m[1]].removesuffix(' mushak')
    return obj+'ni '+action+(' '+' '.join(descriptors) if descriptors else '')+' mushak'
 if ' of ' in text:
  a,b=text.split(' of ',1);return gen(translate(b,depth+1))+' '+poss(translate(a,depth+1))
 for pre,suffix,relation in [(' to ','ga','boruvchi'),(' for ','uchun',''),(' from ','dan','keluvchi')]:
  if pre in text:
   a,b=text.split(pre,1);target=translate(b,depth+1);return target+(' '+suffix if suffix=='uchun' else suffix)+(' '+relation if relation else '')+' '+translate(a,depth+1)
 if ' and ' in text:return ' va '.join(translate(t,depth+1) for t in text.split(' and '))
 if ' between ' in text:
  a,b=text.split(' between ',1);return translate(b,depth+1)+' orasidagi '+translate(a,depth+1)
 if ' in ' in text:
  a,b=text.split(' in ',1);return translate(b,depth+1)+'dagi '+translate(a,depth+1)
 # Contextual noun phrases are composed with a constrained medical lexicon; rare unhandled clauses use MT.
 if ' accompanying ' in text:
  a,b=text.split(' accompanying ',1);return translate(b,depth+1)+' bilan birga o‘tuvchi '+translate(a,depth+1)
 if ' containing ' in text:
  a,b=text.split(' containing ',1);return translate(b,depth+1)+' saqlovchi '+translate(a,depth+1)
 tokens=text.split();parts=[];i=0;hasmodifier=False
 while i<len(tokens):
  if tokens[i]=='the':i+=1;continue
  chosen=None
  for n in range(min(maxlen,len(tokens)-i),0,-1):
   k=' '.join(tokens[i:i+n])
   if k in lex:chosen=(k,lex[k],n);break
  if chosen:
   k,v,n=chosen;parts.append(clean(v))
   if i+n<len(tokens) and (tokens[i] in nounmods):hasmodifier=True
   i+=n
  else:parts.append(tokens[i]);i+=1
 result=' '.join(parts)
 if hasmodifier:result=poss(result)
 return clean(result)
updates=[]
for e in doc['entries']:
 if e['origin']=='english':
  e['uz']=translate(e['en']);e['uzMethod']='english-medical-glossary+NLLB'
  updates.append((e['en'],e['uz']))
(p/'work-uz.json').write_text(json.dumps(doc,ensure_ascii=False,indent=2))
(p/'uz-composition-review.tsv').write_text('\n'.join(a+'\t'+b for a,b in updates))
print('Prepared English-based Uzbek glosses',len(updates))
for x in updates[::max(1,len(updates)//25)]:print(x)
