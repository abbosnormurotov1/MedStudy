# MedStudy 1.10.0 chiqarilishi

Paket `com.medstudy.app`, versionCode43, versionName1.10.0. Mahalliy DB sxemasi3 o‘zgarmadi.

2-bosqich, 4-qism — PDF ichida ishlash (barcha dars PDF’lari, uch tilda):
- **Lug‘at**: so‘zni bosing — pastda ilova lug‘atidagi tarjimasi chiqadi (interfeys tilida). Ikki so‘zli lotincha atamalar («processus spinosus») birinchi bo‘lib topiladi; o‘zbekcha so‘z bosilsa, unga mos lotincha atama ko‘rsatiladi. Lug‘at ilova ichida, internetsiz ishlaydi.
- **Belgilash**: so‘zni bosib turing va suring — matn tanlanadi; 4 rangdan biri bilan belgilash, izoh yozish yoki nusxa olish. Belgilangan joy bosilsa — izohni tahrirlash, rangni almashtirish, o‘chirish. Ustma-ust tushgan belgilar birlashtiriladi.
- **Belgilar va izohlar** ro‘yxati (panelda soni bilan): bet, matn parchasi va izoh; bosilsa o‘sha joyga o‘tadi. Belgilar har bir hisob va har bir til nashri uchun alohida saqlanadi.
- **PDF ichida qidiruv**: so‘z yoki ibora, topilganlar soni, oldingi/keyingi natija; topilgan joyga aniq aylantiriladi va ajratib ko‘rsatiladi.
- Buning uchun har bir PDF yonida R2 da matn qatlami (`lessons/<nom>.words.json`, 115–345 KB) — so‘zlar va ularning sahifadagi o‘rni; bir marta yuklanib SHA-256 tekshiriladi va internetsiz ishlaydi. APKga hech narsa qo‘shilmadi.

Tekshiruv: assembleDebug, testDebugUnitTest (123/123), lintDebug (Error/Fatal yo‘q). Yangi testlar: matn qatlami, so‘z topish, lug‘atdan qidirish, PDF qidiruvi, belgilar ombori, so‘zni bosish, bosib turib belgilash + izoh + ro‘yxat + o‘chirish, qidiruv oqimi. Emulyatorda (API 37) Osteologiya PDF’ida so‘z koordinatalari, lug‘at, belgilash, belgilar ro‘yxati va qidiruv sinaldi. Haqiqiy telefonda sinalmagan.
Imzo saqlandi: d3a2db4718240d86a4183ec460a4790dae8b5cb827e50d7b27af2352230afd1b.

APK SHA256: `f012525fa152b9d05ac1a0ea9a4001c2a88222be53a2962a92c5897ff83c86a8`.
