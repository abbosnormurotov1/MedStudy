# MedStudy media hosting — R2 sinovi

Fayllar ilovaning APKsiga kiritilmaydi. Bu papkadagi `lessons` katalogi alohida Cloudflare R2 Standard bucketga joylanadi. 2026-10-25 kuni R2 aktivlashtirildi, `medstudy-lessons` Standard bucket yaratildi va dars fayllari `lessons/` ichiga yuklandi. 2026-11-03: eski `anatomy_intro.pdf/.mp4` R2 dan o'chirildi (zaxira nusxasi: MedStudy-1.3.0-source.zip); o'rniga uch tilli `human_body_uz/ru/en.pdf` yuklandi. Ommaviy sinov manzili: `https://pub-8a1e868751c145b6b3d72fcf0f2ea1cb.r2.dev`. To'liq GET, SHA-256, Content-Type va Range/206 tekshirildi. Quyidagi qadamlar yangi hosting ulash yoki ko'chirish uchun saqlandi.

## Ulanish

1. Cloudflare Dashboard → Storage & databases → R2 Object Storage.
2. R2 uchun karta va billing ma'lumotlarini hisob egasi o'zi kiritadi. Boshlang'ich to'lov $0, ammo bepul limitdan oshsa hisob-kitob qilinadi. Mutlaq bepul yoki avtomatik xarajat to'xtatuvchi limit deb hisoblamang.
3. `medstudy-lessons` nomli yangi, faqat o'quv fayllari uchun bucket yarating. Standard saqlash turini tanlang.
4. Bucketda `lessons/` katalogini yarating va unda dars fayllarini yuklang. PDF Content-Type `application/pdf`, video `video/mp4` (faststart H.264/AAC).
5. Sinov uchun Settings → Public Development URL → Enable. Bucketdagi ushbu o'quv fayllari havolasi bor barchaga ochiq bo'ladi. Ilovaga S3 API kaliti yoki maxfiy token kiritilmaydi.
6. `https://pub-....r2.dev/lessons/human_body_uz.pdf` kabi fayllar autentifikatsiyasiz GET bilan ochilishi kerak. Video seek uchun Range so'rovi `206 Partial Content` qaytishini tekshiring.
7. APK yig'ishda bucketning ildiz HTTPS manzilini `-PmedstudyMediaBaseUrl=https://pub-....r2.dev` qilib bering. Oxiriga `/lessons` qo'shmang.
8. Butun faylni yuklab tekshirganda hajm va SHA-256 qiymatlarini `SHA256SUMS` bilan solishtiring. Telefon sinovi: onlayn video seek; PDF; har birini yuklash; samolyot rejimida Yuklanganlar orqali ochish; o'chirish; qayta yuklash.

`r2.dev` faqat sinov uchun, tezlik/so'rov cheklovlari bor. Keng ommaga chiqarishdan oldin R2 bucketga o'zingizga tegishli domenni ulang. Domeyn kerak bo'lsa uning narxi alohida; hozirgi sinovga domen sotib olish shart emas.

Bepul limitlar (2026-10-25 tekshirildi): Standard 10 GB-month, Class A 1 million/oy, Class B 10 million/oy; internetga uzatish uchun egress haqi yo'q. Boshqa xizmatlar/ortiqcha operatsiyalar alohida xarajat keltirishi mumkin. Bulut billing bildirishnomalari o'z-o'zidan xarajatni qat'iy to'xtatmaydi.

Rasmiy manbalar:
- https://developers.cloudflare.com/r2/pricing/
- https://developers.cloudflare.com/r2/get-started/
- https://developers.cloudflare.com/r2/buckets/public-buckets/

## Fayllar

| Yo'l | Bayt |
|---|---:|
| lessons/human_body_uz.pdf | 287204 |
| lessons/human_body_ru.pdf | 310968 |
| lessons/human_body_en.pdf | 285941 |
| lessons/osteology_uz.pdf | 603367 |
| lessons/osteology_ru.pdf | 614957 |
| lessons/osteology_en.pdf | 600574 |
| lessons/cardiac_pathology_uz.pdf | 500226 |
| lessons/cardiac_pathology_ru.pdf | 520409 |
| lessons/cardiac_pathology_en.pdf | 498601 |

Har bir PDF yonida uning matn qatlami turadi: `lessons/<nom>.words.json` (har bet uchun `ratio` va so'zlar `[chap, yuqori, o'ng, past, "matn"]`, sahifaga nisbatan 0..1). Ilova uni bir marta yuklab, SHA-256 ni tekshiradi; so'zni bosish (lug'at), belgilash, izoh va qidiruv shu qatlam orqali ishlaydi. PDF almashtirilsa, matn qatlami ham qayta yasalishi va `PdfText.kt` dagi `textLayerSpecs` yangilanishi kerak.

| Yo'l | Bayt |
|---|---:|
| lessons/human_body_uz.words.json | 128767 |
| lessons/human_body_ru.words.json | 147653 |
| lessons/human_body_en.words.json | 144358 |
| lessons/osteology_uz.words.json | 114828 |
| lessons/osteology_ru.words.json | 129803 |
| lessons/osteology_en.words.json | 128841 |
| lessons/cardiac_pathology_uz.words.json | 298850 |
| lessons/cardiac_pathology_ru.words.json | 345234 |
| lessons/cardiac_pathology_en.words.json | 313628 |

Bir dars bir nechta tilda bo'lsa, `BundledLessons.kt` dagi `files` xaritasi har bir interfeys tiliga (UZ/RU/EN) o'z faylini bog'laydi; Sozlamalarda til o'zgarsa, dars o'sha tildagi faylni ochadi.

2026-11-03: R2 dagi nusxalar SHA-256 bo'yicha tekshirildi va mahalliy `hosting/lessons` nusxasi o'chirildi — asl nusxa endi faqat R2 da. Test PDF nusxasi faqat `src/test/resources` ichida bo'lib, APKga kirmaydi.

## Testlar (quiz)

`quizzes/catalog.json` — barcha testlar bitta faylda, R2 bucket ildizidan `quizzes/catalog.json` manzilida. Ilova uni ochilganda yuklab, internetsiz ishlash uchun saqlab qo'yadi. Noto'g'ri fayl yuklansa ilova eski nusxani o'chirmaydi.

Har bir matn (`text`, `options`, `explanation`, `title`) `uz`, `ru`, `en` uchala tilda bo'lishi shart. Savol turlari: `single` (bitta javob, `correct: [i]`), `multiple` (bir nechta, `correct: [i, j]`), `truefalse` (`answer: true/false`). Ixtiyoriy `perAttempt` — bir urinishda nechta savol beriladi (bo‘lmasa — hammasi); ilova avval ko‘rilmagan, keyin xato qilingan savollarni tanlaydi. `subject` — fanning o'zbekcha nomi, `topic` — mavzuning o'zbekcha nomi (bo'sh bo'lsa, fan sahifasida chiqadi). Yuklashdan oldin `./gradlew :app:testDebugUnitTest --tests com.medstudy.app.QuizTest` faylni tekshiradi.

Yuklash (bir marta `npx wrangler login` dan keyin):

    npx wrangler r2 object put medstudy-lessons/quizzes/catalog.json --file hosting/quizzes/catalog.json --content-type "application/json; charset=utf-8" --remote

## Flesh-kartalar

`flashcards/decks.json` — mavzu deck'lari (R2 da `flashcards/decks.json`). Har bir atama: `id`, `latin`, `uz`, `ru`, `en` (uchala til shart). Deck: `id`, `subject`, `topic` (mavzuning o'zbekcha nomi — deck shu mavzuda PDF va testdan keyin chiqadi), `title`, `newPerDay` (kuniga yangi kartalar, standart 10). «Butun lug'at» deck'i ilova ichidagi lug'atdan yasaladi va bu faylga kirmaydi.

    npx wrangler r2 object put medstudy-lessons/flashcards/decks.json --file hosting/flashcards/decks.json --content-type "application/json; charset=utf-8" --remote

## 3D anatomiya

`atlas3d/catalog.json` — 3D modellar ro'yxati (R2 da shu yo'lda). Har bir model: `id`, `subject`, `topic` (model shu mavzuda PDF, test va kartalardan keyin chiqadi), `title`, `file` (`atlas3d/<id>.msm`), `bytes`, `sha256`, `credit`, `parts` (har bir qism: `id`, `latin`, `name` uch tilda, `color`) va ixtiyoriy `pins` (sirtdagi belgilar: `x`, `y`, `z` model koordinatalarida; bir xil lotincha nomli juft belgilar «Topib ber»da bitta savol). Ilova modelni bir marta yuklab, SHA-256 ni tekshiradi va internetsiz ochadi.

`.msm` fayli: `MSZ1` + zlib; ichida qismlar, har qism bo'laklardan (16-bit koordinatalar, 8-bit normallar, 16-bit indekslar) iborat. Manba: BodyParts3D, © The Database Center for Life Science, CC BY 4.0 (dbarchive.biosciencedbc.jp/en/bodyparts3d). Koordinatalar: Y — yuqoriga, Z — oldinga, X — bemorning chap tomoniga, millimetrda.

| Yo'l | Bayt |
|---|---:|
| atlas3d/spine-column.msm | 1141466 |
| atlas3d/vertebra-cervical.msm | 37020 |
| atlas3d/vertebra-thoracic.msm | 42023 |
| atlas3d/vertebra-lumbar.msm | 120854 |
| atlas3d/heart-coronary.msm | 1264743 |
| atlas3d/skeleton.msm | 4476255 |

    npx wrangler r2 object put medstudy-lessons/atlas3d/catalog.json --file hosting/atlas3d/catalog.json --content-type "application/json; charset=utf-8" --remote
