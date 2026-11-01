# MedStudy 1.2.14 — lug‘at sifati tahlili

Jami **9 468** noyob so‘z va so‘z birikmasi saqlandi. Barcha yozuvlar va uchala tarjima maydoni uchun manba holati qayd etildi. Bu butun korpusning mustaqil tibbiy ekspertizasi emas.

## Amalda bajarilgan o‘zgarishlar

- **858 ta ruscha** tarjima o‘zgartirildi.
- **64 ta mavjud o‘zbekcha** tarjima tuzatildi.
- Faqat ruscha bo‘lgan **100 ta** atamaga manbaga tayangan o‘zbekcha muqobil qo‘shildi.
- Jami **1 022 ta tarjima maydoni**, **997 ta atama** o‘zgardi.
- **1 285 ta tarjima maydoni** manbadagi atama yoki aniq muallif sinonimi bilan moslashtirildi: 186 UZ va 1 099 RU. Bularning hammasi yangi tuzatish emas; avvaldan mos bo‘lganlari ham bor.
- Siz yuborgan 3 512 ta UZ va 4 115 ta RU ustuvor izoh, barcha Latin bosh so‘zlar, barcha EN izohlar va asl kitob ma’nolari o‘zgartirilmadi.

| Til qamrovi | Avval | Hozir |
|---|---:|---:|
| O‘zbekcha muqobil bor | 7 814 | 7 914 |
| Ruscha muqobil bor | 9 468 | 9 468 |
| Inglizcha muqobil bor | 7 814 | 7 814 |
| Faqat ruscha muqobil bor | 1 654 | 1 554 |
| O‘zbekcha va ruscha bor, EN yo‘q | 0 | 100 |

Yangi UZ–RU atamalar o‘zbekcha va ruscha rejimlarda, to‘g‘ri va teskari qidiruvda ishlaydi. Ularga inglizcha izoh taxmin bilan yozilmadi. EN mavjud bo‘lmasa, solishtirish qatori ko‘rsatilmaydi. “5000+” yorlig‘i va boshqa ilova funksiyalari saqlandi.

## Tuzatilgan ayrim misollar

| Lotincha | Avval | Hozir |
|---|---|---|
| abductor brevis pollicis | похититель полицис бревис | Короткая мышца, отводящая большой палец кисти |
| helicotrema | вертолет | Отверстие улитки; геликотрема |
| corona radiata | радиоактивная корона | Лучистый венец |
| intumescentia cervicalis | расширение шейки матки | Шейное утолщение |
| bronchus principalis | main bronx | Bosh bronx |
| supercilium | eiebrov | Qosh |
| chirurgia | UZ yo‘q | Jarrohlik |

## Hali yechilmagan qism — muhim

- **3 160 ta** mavjud UZ izohi ushbu bosqichda manba bilan semantik tasdiqlanmagan.
- **4 254 ta** mavjud RU izohi ushbu bosqichda manba bilan semantik tasdiqlanmagan.
- **1 554 ta** atamaning UZ muqobili hali yo‘q.
- Bu uch sonni “noyob atamalar” deb qo‘shib bo‘lmaydi: bitta atama bir nechta til bo‘yicha navbatda bo‘lishi mumkin.
- Muallif yuborganligi yoki kitobda borligi ham mustaqil ekspert tasdig‘i degani emas. Source-aligned holati ham tibbiy mutaxassis ekspertizasi o‘rnini bosmaydi.
- Manbalar ko‘rildi, lekin qamrovsiz qolgan yozuvlarga taxminiy tarjima qo‘shilmadi. Qolgan mavjud tarjimalar tasdiqlangan deb belgilanmadi.

## Tekshirish tartibi va cheklovlar

Ruscha uchun RNIМU saytida berilgan Latin–Russian–English Terminologia Anatomica jadvali ishlatildi. Latin va mavjud EN bir qatordagi atamaga mos kelishi talab qilindi. Standart qisqartmalar (M., Lig., A., V., N. va ko‘pliklari) ochildi; noaniq taxminiy/fuzzy moslik ishlatilmadi. Bir xil ruscha matnning o‘zi ikki Latin atamani tenglashtirish uchun yetarli deb olinmadi: masalan processus mamillaris va processus mastoideus birlashtirilmadi.

O‘zbekcha uchun A. Qosimov va M. Qosimovaning 2006-yilgi uch tilli anatomik lug‘ati va A. Usmanxodjayev hamda hammualliflarning 2021-yilgi “Tibbiy atamalar izohli lug‘ati”dagi qisqa ekvivalentlar ishlatildi. Kirilldan lotinga o‘tkazish tarjima emas; nashrdagi ma’no saqlandi. Aniqlangan OCR va imlo kamchiliklari tahrir qilindi. Uzun ta’riflar, davolash tavsiyalari va tashxis mezonlari ilovaga ko‘chirilmagan.

Ayrim PDF qatorlarida tibbiy ma’no toraygan yoki xato bo‘lgan: sepsisni oddiy “qonda mikroblar borligi” bilan tenglashtirish, scarlatina uchun “qizilcha”, noaniq occlusio, delirium, enuresis, laparotomia kabi holatlar UZ tarjima sifatida qabul qilinmadi. Qo‘shilib ketgan, uzilgan, noaniq va tegishli mavjud to‘g‘ri muqobilni yomonlashtiradigan jami 56 nomzod qabul qilinmadi. Bu 56 ta atamaning hammasi xato degani emas; ba’zilarida avvalgi to‘g‘riroq izoh saqlandi.

## Keyingi tahlil uchun fayllar

- `dictionary/quality-1.2.14/corrections.csv`: barcha oldingi va yangi izohlar, manba va sahifa.
- `dictionary/quality-1.2.14/remaining-review.csv`: qolgan tekshiruv navbati. Jami 8 968 til maydoni, 6 993 noyob atama. `priority=1` — 214 shubhali yozuv (masalan, RU ichida Latin harflari yoki anatomiyaga mos kelmaydigan oddiy ma’no); `priority=2` — UZ yetishmaydigan 1 554 yozuv; `priority=3` — qolgan 7 200 tekshirilmagan izoh. Bu avtomatik saralash xato borligini isbotlamaydi; inson tekshiruvining tartibini belgilaydi.
- `dictionary/quality-1.2.14/complete-audit.csv`: 9 468 × 3 til bo‘yicha to‘liq holat jadvali.
- `dictionary/quality-1.2.14/rejected-candidates.json`: qabul qilinmagan nomzodlar va sabablar.
- `dictionary/quality-1.2.14/sources.json`: ichki manbalar, havolalar va PDF SHA256.
- `dictionary/quality-1.2.14/audit.py`: 1.2.13 source ZIP bilan barcha o‘zgarmas maydonlarni solishtiruvchi tekshiruv.

Manba va usul belgilari ilova interfeysiga qo‘shilmadi; audit faqat loyiha hujjatlarida saqlanadi. NLLB, Google Translate yoki boshqa avtomatik tarjima xizmati bu yangilanishda ishlatilmadi. Tarjima tayyorlash skriptlarining arxiv nusxasi tarix uchun qoldi; ular runtime yoki ushbu tahrirda ishlatilmaydi.
