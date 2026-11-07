# MedStudy 1.11.1 chiqarilishi

Paket `com.medstudy.app`, versionCode46, versionName1.11.1. Mahalliy DB sxemasi3 o‘zgarmadi.

- **Parol siyosati ilovada ham**: Firebase’dagi majburiy siyosat bilan bir xil — kamida 8 belgi, kichik va katta harf, raqam, maxsus belgi. Ro‘yxatdan o‘tishda parol maydoni ostida 5 ta shart ro‘yxati, bajarilganlari ✓ bilan belgilanadi; talablarga mos kelmasa, Firebase’ga yuborilmasdan aniq xabar chiqadi. Firebase rad etsa ham (`ERROR_PASSWORD_DOES_NOT_MEET_REQUIREMENTS`) shu xabar ko‘rsatiladi. Kirishda eski parollar tekshirilmaydi.
- **Bosh sahifa**: «3D anatomiya» «O‘qishni davom ettirish» ostiga ko‘tarildi; «Yuklanganlar» kartochkasi olib tashlandi (pastki menyuda alohida bo‘lim bor).
- **Yuklanganlar**: kartochka bosilsa PDF ochiladi, «Ochish» tugmasi olib tashlandi; o‘chirish — o‘ng chekkadagi axlat qutisi belgisi (tasdiq so‘raladi).
- Xavfsizlik sozlamalari tekshirildi: API kalit Android ilovaga cheklangan (ilovasiz so‘rov rad etiladi), Email enumeration protection va parol siyosati yoqilgan, Firestore qoidalari e’lon qilingan.

Tekshiruv: assembleDebug, testDebugUnitTest (133/133), lintDebug (Error/Fatal yo‘q). Yangi/yangilangan testlar: parol qoidalari, ro‘yxatdan o‘tishda belgilar va zaif parol, Yuklanganlar oqimi. Emulyatorda parol ro‘yxati, bosh sahifa va Yuklanganlar ko‘rildi. Haqiqiy telefonda sinalmagan.
Imzo saqlandi: d3a2db4718240d86a4183ec460a4790dae8b5cb827e50d7b27af2352230afd1b.

APK SHA256: `1428a28dc95776fca6000ea7cb85921a2cfad4b84e31ff55ed3083dea0528cdd`.
