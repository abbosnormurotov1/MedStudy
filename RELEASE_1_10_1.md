# MedStudy 1.10.1 chiqarilishi

Paket `com.medstudy.app`, versionCode44, versionName1.10.1. Mahalliy DB sxemasi3 o‘zgarmadi.

Xavfsizlik tekshiruvi (2026-11-07) va tuzatishlar:
- **Zaxira nusxa xavfsizroq**: o‘qish progressi (testlar, kartalar, belgilar, rekordlar, sozlamalar) Google zaxirasi bilan yangi telefonga ko‘chadi, lekin Firebase kirish sessiyasi zaxiraga kirmaydi — yangi telefonda hisobga qayta kiriladi va progress o‘z joyida bo‘ladi (`data_extraction_rules.xml`, `backup_rules.xml`).
- **Faqat HTTPS** (`network_security_config.xml`): Android 7–8 da ham shifrlanmagan ulanish taqiqlangan, faqat tizim sertifikatlari.
- **Ishlatilmagan `firebase-storage` kutubxonasi olib tashlandi** (Storage bucket yaratilmagan).
- **Tekshirildi, muammo topilmadi**: Firestore begonalarga yopiq (tizimga kirmagan so‘rov rad etildi); repoda parol/token/maxfiy kalit yo‘q; loglarda shaxsiy ma’lumot yo‘q; WebView yo‘q; yuklanadigan barcha fayllar SHA-256 bilan tekshiriladi.
- **Egasi qiladigan sozlamalar** — `docs/SECURITY_UZ.md`: Firestore qoidalari (`docs/firestore.rules`), API kalitni Android ilovaga cheklash, Email enumeration protection va parol siyosati.

Tekshiruv: assembleDebug, testDebugUnitTest (127/127), lintDebug (Error/Fatal yo‘q). Yangi test: SecurityConfigTest. Haqiqiy telefonda sinalmagan.
Imzo saqlandi: d3a2db4718240d86a4183ec460a4790dae8b5cb827e50d7b27af2352230afd1b.

APK SHA256: `28461105af182519568084beb9ea8d7654d9796a53035f86d9ba8f8cf3a28b57`.
