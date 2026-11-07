# MedStudy 1.10.1 chiqarilishi

Paket `com.medstudy.app`, versionCode44, versionName1.10.1. Mahalliy DB sxemasi3 o‘zgarmadi.

Xavfsizlik tekshiruvi (2026-11-07) va tuzatishlar:
- **Zaxira nusxa o‘chirildi** (`allowBackup="false"`, `data_extraction_rules.xml`): kirish sessiyasi va mahalliy ma’lumotlar bulutli zaxira yoki qurilmadan qurilmaga ko‘chirish orqali chiqib ketmaydi. Eslatma: yangi telefonga o‘tganda mahalliy progress ko‘chmaydi.
- **Faqat HTTPS** (`network_security_config.xml`): Android 7–8 da ham shifrlanmagan ulanish taqiqlangan, faqat tizim sertifikatlari.
- **Ishlatilmagan `firebase-storage` kutubxonasi olib tashlandi** (Storage bucket yaratilmagan).
- **Tekshirildi, muammo topilmadi**: Firestore begonalarga yopiq (tizimga kirmagan so‘rov rad etildi); repoda parol/token/maxfiy kalit yo‘q; loglarda shaxsiy ma’lumot yo‘q; WebView yo‘q; yuklanadigan barcha fayllar SHA-256 bilan tekshiriladi.
- **Egasi qiladigan sozlamalar** — `docs/SECURITY_UZ.md`: Firestore qoidalari (`docs/firestore.rules`), API kalitni Android ilovaga cheklash, Email enumeration protection va parol siyosati.

Tekshiruv: assembleDebug, testDebugUnitTest (126/126), lintDebug (Error/Fatal yo‘q). Yangi test: SecurityConfigTest. Haqiqiy telefonda sinalmagan.
Imzo saqlandi: d3a2db4718240d86a4183ec460a4790dae8b5cb827e50d7b27af2352230afd1b.

APK SHA256: `537f2cbedc1c619aa2104dca67321b0a0bbfbe6d9f3f9ee137a3c8e75a3db2db`.
