# MedStudy 1.6.0 chiqarilishi

Paket `com.medstudy.app`, versionCode39, versionName1.6.0. Mahalliy DB sxemasi3 o‘zgarmadi.

2-bosqich, 1-qism — lotin flesh-kartalari:
- Deck’lar: «Odam organizmi — atamalar» (42 atama, Anatomiyaga kirish), «Osteologiya — atamalar» (95 atama, Umumiy tushunchalar) — mavzu sahifasida PDF va testdan keyin turadi; «Butun lug‘at» (7000+ atama, ilova ichidagi lug‘atdan).
- Atamalar ikkala PDFdan olingan; ma’nosi UZ/RU/EN da, kartaning orqasida qolgan ikki til ham ko‘rsatiladi.
- Karta: bosilsa aylanadi; «Bilmadim» bo‘lsa, shu sessiya oxirida yana chiqadi.
- Leitner takrorlash: bilgan karta keyingi qutiga o‘tadi (1, 3, 7, 14, 30, 60 kundan keyin), bilmagani 1-qutiga qaytadi. Kuniga 10 ta (lug‘atda 20 ta) yangi karta. 3-qutidan yuqorisi «o‘rganilgan».
- Ikki yo‘nalish: lotincha → tarjima va tarjima → lotincha. «Erkin mashq» — 10 ta tasodifiy karta, jadvalga ta’sir qilmaydi.
- Streak: ketma-ket o‘qilgan kunlar va eng uzun seriya; kun telefon vaqt mintaqasi bo‘yicha.
- Kirish: bosh sahifadagi lug‘at kartasida «Flesh-kartalar», lug‘at ekranida «Kartalar», mavzu sahifalari.
- Taraqqiyot har bir hisob (va mehmon) uchun alohida saqlanadi.

Ichki: R2 katalogini yuklash umumiy `HostedCatalog` ga ajratildi (testlar va flesh-kartalar birga ishlatadi).

R2: `flashcards/decks.json` yuklandi, SHA-256 tekshirildi.

Tekshiruv: assembleDebug, testDebugUnitTest (94/94), lintDebug (Error/Fatal yo‘q). Yangi testlar: deck formati va uch til, Leitner jadvali, kunlik limit, streak va vaqt mintaqasi, hisoblar bo‘yicha saqlash, karta aylanishi va qayta chiqishi, teskari yo‘nalish va erkin mashq, ekran kengligi, mavzu sahifasidagi tartib. Haqiqiy telefonda sinalmagan.
Imzo saqlandi: d3a2db4718240d86a4183ec460a4790dae8b5cb827e50d7b27af2352230afd1b.

APK SHA256: `779ad861f652277cef12e493ca359fd6859287f307f9f877648ad69c9c45c543`.
