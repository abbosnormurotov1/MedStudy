# MedStudy xavfsizligi

2026-11-07 tekshiruvi natijasi va qolgan qadamlar.

## Ilovada (1.10.1 dan)
- Zaxira nusxa (`data_extraction_rules.xml`, Android 11 va eskisi uchun `backup_rules.xml`): o‘qish progressi (testlar, kartalar, belgilar, rekordlar, sozlamalar) Google zaxirasi orqali yangi telefonga ko‘chadi. Firebase kirish sessiyasi esa zaxiraga kirmaydi — yangi telefonda talaba hisobiga qayta kiradi. Progress hisob ID’si bo‘yicha saqlangani uchun kirgach o‘z joyida bo‘ladi. Yuklangan darslar va modellar qayta yuklanadi. Sessiya fayli nomi `google-services.json` dagi ilova ID’siga bog‘liq: Firebase loyihasi almashsa, qoidalar yangilanishi kerak (SecurityConfigTest buni tekshiradi).
- Tarmoq: `network_security_config.xml` — barcha Android versiyalarida faqat HTTPS, faqat tizim sertifikatlari.
- Ishlatilmagan `firebase-storage` kutubxonasi olib tashlangan (Storage bucket yaratilmagan).
- Yuklanadigan fayllar (PDF, matn qatlami, 3D model) SHA-256 bilan tekshiriladi; loglarda shaxsiy ma’lumot yo‘q; WebView yo‘q.

## Firebase Console’da (egasi qiladi)
1. **Firestore qoidalari** — `docs/firestore.rules` matnini Firebase Console → Firestore Database → Rules ga joylab, Publish. Har bir talaba faqat o‘z profilini (`users/{uid}`) o‘qiy va yoza oladi, qolgan hammasi yopiq.
2. **API kalitni cheklash** — Google Cloud Console → APIs & Services → Credentials → Android key (`google-services.json` dagi kalit): Application restrictions = Android apps, paket `com.medstudy.app`, imzo SHA-1 `93:74:3D:4E:2F:86:55:38:B4:0C:52:B2:84:4E:E6:9C:87:7E:5A:EE` (hozirgi imzo; release kalitga o‘tilganda uning SHA-1 i ham qo‘shiladi). API restrictions: faqat Identity Toolkit, Token Service, Cloud Firestore, Firebase Installations.
3. **Authentication → Settings**: Email enumeration protection — yoqilgan (2026-11-07 tekshirildi); Password policy — ENFORCE: kamida 8 belgi, katta va kichik harf, raqam, maxsus belgi. Ilova ro‘yxatdan o‘tishda xuddi shu qoidalarni ko‘rsatadi va tekshiradi (`passwordRules`, AuthRepository.kt); siyosat o‘zgarsa, ikkalasi birga yangilanadi.

## Google orqali kirish (1.11.0)
Firebase → Authentication → Sign-in method → Google yoqilgan; Project settings → Android ilova barmoq izlari: SHA-1 `93:74:3D:4E:2F:86:55:38:B4:0C:52:B2:84:4E:E6:9C:87:7E:5A:EE`, SHA-256 `D3:A2:DB:47:18:24:0D:86:A4:18:3E:C4:60:A4:79:0D:AE:8D:CB:82:7E:50:D7:B2:7A:F2:35:22:30:AF:D1:B`. Release kalitga o‘tilganda (va Play App Signing kaliti uchun) ularning barmoq izlari ham shu yerga qo‘shilishi va yangi `google-services.json` olinishi kerak, aks holda Google orqali kirish ishlamaydi.

## Keyingi qadam
Release imzo (maxfiy kalit, repoga kirmaydi) va R8 bilan release APK — keng tarqatish va Play Market’dan oldin.
