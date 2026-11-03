# MedStudy 1.4.0 chiqarilishi

Paket `com.medstudy.app`, versionCode30, versionName1.4.0. Mahalliy DB sxemasi3 o‘zgarmadi.

Yangi: testlar (quiz).
- Bosh sahifada “Testlar” bo‘limi; mavzuga bog‘langan test o‘sha mavzu sahifasida ham chiqadi.
- Mashq rejimi: har javobdan keyin to‘g‘ri javob va izoh. Imtihon rejimi: savol boshiga 1 daqiqa, natija va tahlil oxirida.
- Savol turlari: bitta javob, bir nechta javob, to‘g‘ri/noto‘g‘ri. Natija, eng yaxshi ball, “Xatolar ustida ishlash”.
- Natijalar har bir hisob (va mehmon) uchun alohida saqlanadi. Test o‘rtasida chiqishdan oldin tasdiq so‘raladi.
- Testlar R2 dagi `quizzes/catalog.json` dan yuklanadi va internetsiz ishlash uchun saqlanadi; noto‘g‘ri fayl yaxshi nusxani o‘chirmaydi. Har bir matn UZ/RU/EN da bo‘lishi shart.
- Namuna: “Umurtqa pog‘onasi — namuna test”, 13 savol, uch tilda. Mazmuni o‘qituvchi tomonidan tekshirilishi kerak.

Boshqa:
- Pastki menyuda yozuvlar, bosh sahifadagi “O‘rganishni boshlash” tugmasi, profildagi “Hisobga kirish” tugmasi.
- `hosting/lessons` dagi PDF/video mahalliy nusxasi o‘chirildi (R2 dagi nusxa SHA-256 bo‘yicha tekshirilgan).
- Robolectric testlarida ma’lumotlar bazasi singletoni har test uchun tozalanadi (avval 5 ta test zanjir bo‘lib yiqilardi).

Tekshiruv: assembleDebug, testDebugUnitTest (76/76), lintDebug (Error/Fatal yo‘q). Haqiqiy telefonda sinalmagan.
Imzo saqlandi: d3a2db4718240d86a4183ec460a4790dae8b5cb827e50d7b27af2352230afd1b.

APK SHA256: `86e59dc11599e060d3eadae24101078f885a2fa5dfe24dfdf85581d2694370fd`.
