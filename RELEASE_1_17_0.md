# MedStudy 1.17.0 chiqarilishi

Paket `com.medstudy.app`, versionCode55, versionName1.17.0. Mahalliy DB sxemasi3 o‘zgarmadi.

Yangi 3D modellar (Operativ jarrohlik va topografik anatomiya; manba: «Klinik anatomiya» II jild javoblari):

1. **Qorin devori, chov va son kanallari, churralar — 3D** (36 qism)
   - Z-Anatomy’dan: chanoq suyaklari, bel umurtqalari, to‘g‘ri, piramidasimon, tashqi va ichki qiyshiq, ko‘ndalang muskullar, oq chiziq, ko‘ndalang fassiya, chov boylami, siydik pufagi, moyak, urug‘ yo‘li, tashqi yonbosh/son arteriya va venalari, katta teri osti vena, son nervi, pastki qorin usti tomirlari, yopqich arteriya, yonbosh-chov, yonbosh-qorin osti nervlari, son-tanosil nervining tanosil shoxi.
   - Sxema (MedStudy, haqiqiy boylam va tomirlarga tayanib): chov kanali, chuqur va yuza halqalar, son kanali, son halqasi, hiatus saphenus, lakunar boylam, kindik halqasi.
   - Patologiya: qiyshiq chov churrasi (o‘ngda), to‘g‘ri chov churrasi (chapda), son churrasi, kindik churrasi, oq chiziq (epigastral) churrasi, «o‘lim toji» varianti.
2. **Qorin parda, charvilar va xaltalar — 3D** (36 qism)
   - Z-Anatomy’dan: jigar, o‘t pufagi, qizilo‘ngach (qorin qismi), me’da, o‘n ikki barmoqli, och/yonbosh ichak, chambar ichak bo‘limlari, sigmasimon ichak, o‘simta va tutqichi, oshqozon osti bezi, taloq, buyraklar, katta va kichik charvi, ko‘ndalang chambar ichak tutqichi, diafragma (orqa qismi), bel umurtqalari, aorta va pastki kovak vena, darvoza venasi tizimi, qorin poyasi shoxlari.
   - Sxema: jigarning o‘ng va chap xaltalari, o‘roqsimon boylam, oshqozon oldi xaltasi, charvi xaltasi (dahlizi bilan), Vinslou teshigi, o‘ng va chap yon kanallar, o‘ng va chap tutqich sinuslari.
   - Patologiya: o‘ng diafragma osti abssessi, charvi xaltasidagi oshqozon osti bezi soxta kistasi, o‘simta atrofi abssessi.

Ilova:
- Patologiya qismlari bor modellarda «Norma | Patologiya» tugmasi. Norma — sog‘ anatomiya; Patologiya — churralar va boshqa o‘zgarishlar qo‘shiladi. «Topib ber» va ro‘yxat ham shu rejimga moslashadi.
- Qism tanlanganda «Patologiya» va/yoki «Sxema» belgisi ko‘rsatiladi (sxema — skaner qilingan anatomiya emas, MedStudy chizgan qism).
- Katalogda ixtiyoriy `schematic` / `pathology` maydonlari; eski versiyalar ularni e’tiborsiz qoldiradi.

Litsenziya: Z-Anatomy (CC BY-SA 4.0, BodyParts3D asosida). Shu ikki model fayllari ham CC BY-SA 4.0 ostida; ilova kodi o‘zgarmaydi. Har bir modelda manba ko‘rsatilgan. Fayllar R2’da (atlas3d/abdominal-wall-hernias.msm 3,0 MB; atlas3d/peritoneum-bursae.msm 3,0 MB), SHA-256 tekshirilgan.

Tekshiruv: assembleDebug, testDebugUnitTest (166/166), lintDebug (Error/Fatal yo‘q). Yangi testlar: patologiya qismlari faqat Patologiyada ko‘rinishi, «Topib ber»dan chiqarilishi, sxema/patologiya belgilari, katalog tarkibi. Emulyatorda ikkala model ko‘rildi (Norma, Patologiya, yuqoridan ko‘rinish). Haqiqiy telefonda sinalmagan.
Imzo saqlandi: d3a2db4718240d86a4183ec460a4790dae8b5cb827e50d7b27af2352230afd1b.

APK SHA256: `33b0392c7d1bcd552038211d979772e7acaeb9f39321490a63722305af640b70`.
