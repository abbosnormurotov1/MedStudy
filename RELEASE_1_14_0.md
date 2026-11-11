# MedStudy 1.14.0 chiqarilishi

Paket `com.medstudy.app`, versionCode52, versionName1.14.0. Mahalliy DB sxemasi3 o‘zgarmadi.

Profil, 3-paket, 9-band — «Hisob sozlamalari» (faqat hisobga kirganlar uchun; Profil pastida, «Tizimdan chiqish» ustida):
- **Email**: manzil, kirish usuli (Google / parol) va holat belgisi «Tasdiqlangan / Tasdiqlanmagan». Tasdiqlanmagan bo‘lsa — «Xat yuborish» (Firebase tasdiqlash havolasi) va «Tekshirish» (hisob qayta o‘qiladi). Google hisoblari tasdiqlangan hisoblanadi.
- **Parolni o‘zgartirish** (email + parol hisoblari): joriy parol, yangi parol (5 ta qoida ro‘yxati, ro‘yxatdan o‘tishdagidek), takrorlash. Hammasi ilovada tekshiriladi, keyin joriy parol bilan qayta kiriladi va yangi parol saqlanadi. «Joriy parolni unutdingizmi?» — tiklash xati. Google hisoblari uchun: «Parol Google hisobida boshqariladi».
- **Hisobni o‘chirish** (Google Play talabi): ikki bosqichli tasdiq kartaning ichida. Email hisobi — parol, Google hisobi — Google hisobini tanlash. Keyin: Firestore’dagi `users/{uid}` profili, Firebase hisobi va telefondagi shu hisobning barcha ma’lumotlari (testlar, kartalar, o‘yinlar, 3D, PDF belgilari, maqsad, profil, o‘qish va video joyi) o‘chiriladi va kirish ekraniga qaytiladi. Boshqa hisoblar va mehmon ma’lumotlari tegilmaydi.
- Xatolar tushunarli matnda: noto‘g‘ri parol, internet yo‘q, juda ko‘p urinish, boshqa Google hisobi tanlandi, bekor qilindi. Matnlar UZ/RU/EN.
- Firestore qoidalari o‘zgarmadi (egasi o‘z profilini o‘chira oladi).

Tekshiruv: assembleDebug, testDebugUnitTest (154/154), lintDebug (Error/Fatal yo‘q). Yangi test: AccountSettingsTest (6 ta: email tasdiqlash, parol tekshiruvi va almashtirish, noto‘g‘ri/to‘g‘ri parol bilan o‘chirish, Google hisobi, telefondagi ma’lumotlarni tozalash). Haqiqiy Firebase hisobi bilan emulyatorda sinalmagan — buni haqiqiy telefonda sinab ko‘rish kerak.
Imzo saqlandi: d3a2db4718240d86a4183ec460a4790dae8b5cb827e50d7b27af2352230afd1b.

APK SHA256: `7b19bdb8a8cf2e0eb653cdd2605efd1ad712ec605fa2f25b9f0cea2bcae0603a`.
