# MedStudy xavfsizligi

2026-11-07 tekshiruvi natijasi va qolgan qadamlar.

## Ilovada (1.10.1 dan)
- Zaxira nusxa o‘chirilgan (`allowBackup="false"`, `data_extraction_rules.xml`): kirish sessiyasi va mahalliy ma’lumotlar bulutli zaxira yoki qurilmadan qurilmaga ko‘chirish orqali chiqib ketmaydi. Natijada yangi telefonga o‘tganda mahalliy progress (testlar, kartalar, belgilar) ko‘chmaydi.
- Tarmoq: `network_security_config.xml` — barcha Android versiyalarida faqat HTTPS, faqat tizim sertifikatlari.
- Ishlatilmagan `firebase-storage` kutubxonasi olib tashlangan (Storage bucket yaratilmagan).
- Yuklanadigan fayllar (PDF, matn qatlami, 3D model) SHA-256 bilan tekshiriladi; loglarda shaxsiy ma’lumot yo‘q; WebView yo‘q.

## Firebase Console’da (egasi qiladi)
1. **Firestore qoidalari** — `docs/firestore.rules` matnini Firebase Console → Firestore Database → Rules ga joylab, Publish. Har bir talaba faqat o‘z profilini (`users/{uid}`) o‘qiy va yoza oladi, qolgan hammasi yopiq.
2. **API kalitni cheklash** — Google Cloud Console → APIs & Services → Credentials → Android key (`google-services.json` dagi kalit): Application restrictions = Android apps, paket `com.medstudy.app`, imzo SHA-1 `93:74:3D:4E:2F:86:55:38:B4:0C:52:B2:84:4E:E6:9C:87:7E:5A:EE` (hozirgi imzo; release kalitga o‘tilganda uning SHA-1 i ham qo‘shiladi). API restrictions: faqat Identity Toolkit, Token Service, Cloud Firestore, Firebase Installations.
3. **Authentication → Settings**: Email enumeration protection — yoqish; Password policy — kamida 8 belgi.

## Keyingi qadam
Release imzo (maxfiy kalit, repoga kirmaydi) va R8 bilan release APK — keng tarqatish va Play Market’dan oldin.
