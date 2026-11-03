# MedStudy 1.4.2 chiqarilishi

Paket `com.medstudy.app`, versionCode32, versionName1.4.2. Mahalliy DB sxemasi3 o‘zgarmadi.

Foydalanuvchi telefonda sinab ko‘rgach so‘ragan tuzatishlar:
- Anatomiyada yangi birinchi bo‘lim: «Anatomiyaga kirish» (RU «Введение в анатомию», EN «Introduction to anatomy»), Osteologiyadan oldin.
- «Odam organizmi — PDF» shu bo‘limga ko‘chirildi. 1.4.1 dan yangilanganda dars o‘sha id bilan ko‘chadi — xatcho‘p, «o‘qildi» belgisi va o‘qish joyi saqlanadi. «Umumiy tushunchalar» endi bo‘sh.
- «Odam organizmi — test» ham shu bo‘limda va endi PDFdan keyin turadi (avval o‘qish, keyin test).
- PDF (va video) to‘liq ekran rejimi butun ekranni egallaydi: oyna kamera kesigi (notch) zonasiga ham chiqadi, tepada bo‘sh joy qoldirilmaydi.

R2: `quizzes/catalog.json` yangi bo‘limga bog‘lab qayta yuklandi, SHA-256 tekshirildi.

Tekshiruv: assembleDebug, testDebugUnitTest (79/79), lintDebug (Error/Fatal yo‘q). Yangi tekshiruvlar: bo‘limlar tartibi (Anatomiyaga kirish → Osteologiya), PDF testdan oldin, 1.4.1 dan ko‘chirishda dars id saqlanishi. To‘liq ekran tuzatishi Robolectric'da ko‘rinmaydi — telefonda tekshirilishi kerak.
Imzo saqlandi: d3a2db4718240d86a4183ec460a4790dae8b5cb827e50d7b27af2352230afd1b.

APK SHA256: `c13d4400f63466793c82a55bf58be0c66863b811b41c2a023030a58003d1e3a2`.
