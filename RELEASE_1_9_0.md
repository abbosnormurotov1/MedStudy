# MedStudy 1.9.0 chiqarilishi

Paket `com.medstudy.app`, versionCode42, versionName1.9.0. Mahalliy DB sxemasi3 o‘zgarmadi.

2-bosqich, 3-qism — 3D anatomiya (interaktiv modellar):
- **Modellar** (mavzuda PDF, test va kartalardan keyin; bosh sahifada «3D anatomiya» bo‘limi ham bor):
  - Umurtqa pog‘onasi — C1–L5, dumg‘aza, umurtqalararo disklar (bo‘limlar rangi bilan) → Osteologiya › Umumiy tushunchalar;
  - Bo‘yin (C4), ko‘krak (Th6), bel (L3) umurtqalari — tana, teshik, ravoq, qirrali, ko‘ndalang va bo‘g‘im o‘siqlari belgilari bilan → tegishli bo‘limlarda;
  - Odam skeleti — 41 tuzilma (juft suyaklar birga) → Umumiy tushunchalar;
  - Yurak va toj arteriyalar — miokard, bo‘lmachalar, aorta, o‘pka poyasi, kovak venalar, klapanlar, so‘rg‘ichsimon mushaklar, o‘ng/chap toj arteriya, oldingi va orqa qorinchalararo tarmoq, diagonal va aylanma tarmoq, yurak venalari → Patologik fiziologiya › Yurak ishemik kasalliklari.
- **O‘rganish**: bir barmoq — aylantirish, ikki barmoq — kattalashtirish va surish; qism yoki belgini bosish — lotincha nomi va interfeys tilidagi tarjimasi; «Yashirish», «Faqat shu», «Hammasini ko‘rsatish», rentgen (qolganlari shaffof), ko‘rinishni tiklash, barcha tuzilmalar ro‘yxati.
- **Topib ber**: 10 ta savol, nom beriladi — modeldan topib bosish; xato bo‘lsa to‘g‘ri javob sariq ko‘rsatiladi; eng yaxshi natija hisob bo‘yicha saqlanadi, o‘yin streak’ka qo‘shiladi.
- Renderer — OpenGL ES 2.0 (tashqi kutubxonasiz, APK deyarli kattalashmadi); bosilgan qism rangli ID orqali aniqlanadi.
- Modellar R2 da (`atlas3d/`, jami ~7 MB), bir marta yuklanib SHA-256 tekshiriladi va internetsiz ochiladi. Manba: BodyParts3D, © The Database Center for Life Science, CC BY 4.0 — har bir model ekranida ko‘rsatiladi.

Tekshiruv: assembleDebug, testDebugUnitTest (115/115), lintDebug (Error/Fatal yo‘q). Yangi testlar: katalog va noto‘g‘ri kataloglar, model fayli (MSZ1) o‘qilishi, yuklash va SHA-256 tekshiruvi, internetsiz ochilish, «Topib ber» savollari va juft belgilar, rekordlar, o‘rganish va topish oqimlari, ro‘yxat ekrani. Emulyatorda (Android API 37) umurtqa pog‘onasi, bel umurtqasi, yurak va skelet ko‘rildi, tanlash va rentgen sinaldi. Haqiqiy telefonda sinalmagan.
Imzo saqlandi: d3a2db4718240d86a4183ec460a4790dae8b5cb827e50d7b27af2352230afd1b.

APK SHA256: `0363345ebacc2425703f50e2083d335e4031312246207626fd28253e2435ad54`.
