# MedStudy 1.5.0 chiqarilishi

Paket `com.medstudy.app`, versionCode37, versionName1.5.0. Mahalliy DB sxemasi3 o‘zgarmadi.

Testlar savol banklariga aylandi (foydalanuvchi so‘rovi):
- «Odam organizmi — test»: 33 → 106 savol. «Osteologiya — test»: 34 → 106 savol. Banklar alohida, birlashtirilmagan; har biri o‘z PDFining barcha bo‘limlarini qamrab oladi, uch tilda.
- Har urinishda bankdan 30 ta savol beriladi (`perAttempt`). Imtihon rejimi 30 daqiqa.
- Tanlov: avval hali ko‘rilmagan savollar, keyin oldin xato qilinganlari, so‘ng qolganlari — bir necha urinishda butun bank ko‘rib chiqiladi; keyin xatolar takrorlanadi.
- Test oynasida «Ko‘rib chiqilgan: N / 106» va progress chizig‘i ko‘rsatiladi. Har bir savol bo‘yicha ko‘rilgan va xato holati har bir hisob (va mehmon) uchun saqlanadi; keyingi to‘g‘ri javob xatoni o‘chiradi.

R2: yangilangan `quizzes/catalog.json` yuklandi, SHA-256 tekshirildi. Eski (1.4.x) ilovalar `perAttempt` ni bilmaydi va bankni to‘liq ko‘rsatadi — 1.5.0 ga yangilash tavsiya etiladi.

Tekshiruv: assembleDebug, testDebugUnitTest (84/84), lintDebug (Error/Fatal yo‘q). Yangi testlar: bank hajmi va takrorlanmaslik, 30 talik tanlov va ustuvorlik, ko‘rilgan/xato holatini saqlash, test oynasida qamrov va «Savol 1 / 30». Haqiqiy telefonda sinalmagan.
Imzo saqlandi: d3a2db4718240d86a4183ec460a4790dae8b5cb827e50d7b27af2352230afd1b.

APK SHA256: `7caa96417fa0bd41fc5e1d6cd24b4c4c5c7b1e1a6fe2b1bd3d60d4e0c8730880`.
