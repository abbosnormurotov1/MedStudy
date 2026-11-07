# MedStudy 1.11.0 chiqarilishi

Paket `com.medstudy.app`, versionCode45, versionName1.11.0. Mahalliy DB sxemasi3 o‘zgarmadi.

Google orqali kirish:
- Kirish ekranida «yoki» va **«Google orqali kirish»** tugmasi (uch tilda). Android’ning hisob tanlash oynasi chiqadi — telefondagi Google hisobi bilan bir bosishda, parolsiz kiriladi (Credential Manager → Google ID token → Firebase).
- Email va parol bilan kirish, ro‘yxatdan o‘tish va mehmon rejimi avvalgidek qoladi. Bir xil email’dagi email/parol hisobi va Google hisobi Firebase’da bitta hisob bo‘ladi — progress yo‘qolmaydi.
- Xabarlar: oyna yopilsa — xabarsiz qaytadi; telefonda Google hisobi bo‘lmasa yoki sozlama yo‘q bo‘lsa — nima qilish kerakligi aytiladi.
- Firebase’da Google provayderi yoqildi va SHA-1/SHA-256 barmoq izlari qo‘shildi; yangi `google-services.json` (Web va Android OAuth mijozlari bilan). Release kalitga o‘tilganda uning barmoq izlarini ham qo‘shish kerak (docs/SECURITY_UZ.md).
- Yangi kutubxonalar: androidx.credentials 1.5.0, credentials-play-services-auth 1.5.0, googleid 1.1.1.

Tekshiruv: assembleDebug, testDebugUnitTest (131/131), lintDebug (Error/Fatal yo‘q). Yangi test: GoogleSignInTest (muvaffaqiyatli kirish, sozlanmagan holat, hisob yo‘q, oynani yopish, Web client ID). Emulyatorda tugma Google kirish oynasini ochdi va yopilganda xatosiz qaytdi; haqiqiy Google hisobi bilan kirish telefonda sinalmagan.
Imzo saqlandi: d3a2db4718240d86a4183ec460a4790dae8b5cb827e50d7b27af2352230afd1b.

APK SHA256: `b8c5b9063bb784e4aec3854730ebbcd3a7ec61e3dde89a97075da05618895d3d`.
