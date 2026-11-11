# MedStudy 1.15.0 chiqarilishi

Paket `com.medstudy.app`, versionCode53, versionName1.15.0. Mahalliy DB sxemasi3 o‘zgarmadi.

Profil, 3-paket, 10-band — progress bulutda:
- Hisobga kirgan talabaning 8 ta ma’lumot to‘plami Firestore’ga sinxronlanadi: lotin kartalari va streak/o‘qish kunlari, testlar (natija, xatolar), mini o‘yinlar, 3D natijalari, kunlik maqsad, PDF belgilari va izohlar, o‘qilgan/saqlangan darslar, PDF va video joyi. Joyi: `users/{uid}/progress/{to‘plam}`.
- Qoida: har bir to‘plamning yangiroq nusxasi yutadi. Yangi telefonda kirilsa — hammasi bulutdan tiklanadi; telefondagi nusxa yangiroq bo‘lsa — bulutga yuboriladi. O‘zgarishlar 3 soniyadan keyin yuboriladi; ilova fonga o‘tganda darhol. Internet yo‘q bo‘lsa Firestore navbatga qo‘yadi, tekshiruv har daqiqada qayta uriniladi.
- Sinxronlashdan oldingi progress bir marta bulutga chiqariladi.
- Profil → Hisob sozlamalari → «Progress bulutda»: holat (Sinxronlandi · soat / Sinxronlanmoqda / Internet yo‘q / Bulut ruxsat bermadi) va «Hozir» tugmasi.
- Hisob o‘chirilganda bulutdagi progress ham o‘chiriladi. Mehmon rejimi bulutga hech narsa yubormaydi.

**Kerakli qadam:** `docs/firestore.rules` yangilandi (`users/{uid}/progress/{store}` — faqat egasi, faqat 8 ta nom, 900 KB gacha). Firebase Console → Firestore → Rules’ga qo‘yib Publish qilinmaguncha sinxronlash «Bulut ruxsat bermadi» deb turadi; ilovaning boshqa qismlari ishlayveradi.

Tekshiruv: assembleDebug, testDebugUnitTest (159/159), lintDebug (Error/Fatal yo‘q). Yangi test: CloudSyncTest (5 ta: barcha qiymat turlari, yangiroq nusxa tanlovi, yangi telefonga tiklash, eski progressni yuborish va keyingi o‘zgarishlar, eski bulut nusxasi yangi progressni bosmasligi). Emulyatorda ilova ishga tushishi tekshirildi (mehmon). Haqiqiy hisob bilan ikki telefonda sinalmagan.
Imzo saqlandi: d3a2db4718240d86a4183ec460a4790dae8b5cb827e50d7b27af2352230afd1b.

APK SHA256: `8d88296bb280f97a90aeac6f7686d91f655faf4201d1378dde94bae22415f80b`.
