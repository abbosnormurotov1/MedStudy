# MedStudy 1.2.0

versionCode14, com.medstudy.app. Oldingi debug imzo, DBschema3 o‘zgarmagan.

- Pastki ikonlar 30dp, markaziy home32dp.
- Har bir kutubxona fanida UZ/RU/EN kitob bo‘limlari; kontent tili metadata bilan belgilanadi.
- 1 256 ta PDFga bog‘langan lotincha–o‘zbekcha bosh so‘z va ibora. Ma’nolar va grammatik shakllar sahifa bilan ko‘rsatiladi.
- 161 ta original TA2 inglizcha mos nom; ruscha tarjima manbasi ushbu kitobda yo‘q va avtomatik to‘ldirilmagan.
- Eski avtomatik translations-v1.json APKda yo‘q. Lug‘at ma’lumotini yuklashda tashqi TA2 xizmatiga majburiy bog‘liqlik olib tashlandi; foydalanuvchining oldingi tarmoq mavjudligini tekshirish talabi saqlangan.
- Qo‘shimcha KSP incremental generatsiya muammosi uchun qayta generatsiya barqarorlashtirildi.

Tekshiruvlar: assembleDebug, testDebugUnitTest, lintDebug — BUILD SUCCESSFUL. 43 test, 0 failure/error/skipped. Lint: 0 errors, 3 warnings; ogohlantirishlar yangiroq dependency versiyalari haqidagi maslahatlar.

PDF hash va barcha o‘zbekcha ma’nolarning ko‘rsatilgan sahifadagi matnga mosligi tekshirildi (dictionary/book-source/EVIDENCE_CHECK.txt). Bu mustaqil to‘liq tibbiy ekspertiza degani emas. Tasvirlar: docs/previews/dictionary.png, library-languages.png, home.png. Host Robolectric/Compose testlari; haqiqiy telefondagi video apparat dekoderi/TalkBack bu ishda tekshirilmagan.

APK SHA256: d380ee3f0f664ce07b1bcf5758d167429defe416857015c56b468a8515bcce65

Manba va tahrirlash: DICTIONARY_1_2.md.
