# MedStudy 1.16.0 chiqarilishi

Paket `com.medstudy.app`, versionCode54, versionName1.16.0. Mahalliy DB sxemasi3 o‘zgarmadi.

Profil, 3-paket, 12-band — «Kurs reytingi» (Profil → «Xatolarim / Izohlarim» ostida):
- Haftalik bellashuv (dushanba–yakshanba, har dushanba yangidan). Ball: o‘qish kuni × 20, yakunlangan test × 10, takrorlangan karta × 1 (haftasiga ko‘pi bilan 500).
- Ikki ro‘yxat: «Kursdoshlar» (bir universitet va kurs; yozilishi farqli bo‘lsa ham — katta/kichik harf, bo‘sh joy, nuqta hisobga olinmaydi, kursdan faqat raqam olinadi) va «Hammasi». O‘rin, avatar, ism, 🔥 streak va ball; 1–3-o‘rinlar medal rangida, o‘zingiz ajratib ko‘rsatilasiz; 50-o‘rindan pastda bo‘lsangiz ham o‘z qatoringiz pastda chiqadi.
- «Mening haftam» kartasi: ball, o‘qish kunlari (/7), testlar, kartalar.
- Qo‘shilish ixtiyoriy: avval nima ko‘rinishi yoziladi (ism, avatar, universitet va kurs, haftalik raqamlar; email ko‘rinmaydi). «Reytingdan chiqish» kartangizni darhol o‘chiradi. Hisob o‘chirilganda ham o‘chadi. Mehmonlarga «hisobga kiring» deyiladi; universitet/kurs yozilmagan bo‘lsa — «Hammasi» ishlaydi, «Kursdoshlar» uchun profilni to‘ldirish so‘raladi.
- Haftalik test va karta hisoblagichlari qo‘shildi (bulut sinxronlashi bilan ham ko‘chadi).
- Firestore: `leaderboard/{uid}` — hisobga kirganlar o‘qiydi, har kim faqat o‘z kartasini yozadi; qoidalar raqamlar chegarasini va ball formulasini tekshiradi. Faqat tenglik filtrlari ishlatiladi (qo‘shimcha indeks shart emas), tartiblash telefonda.

**Kerakli qadam:** `docs/firestore.rules` yangilandi — Firebase Console → Firestore → Rules’ga qo‘yib Publish qilinmaguncha reyting «yuklab bo‘lmadi» deydi.

Eslatma: ballarni hozircha ilova hisoblaydi; qoidalar chegaralarni ushlaydi, lekin to‘liq server tekshiruvi «Maxfiylik bosqichlari»dagi server bilan birga qilinadi.

Tekshiruv: assembleDebug, testDebugUnitTest (164/164), lintDebug (Error/Fatal yo‘q). Yangi test: LeaderboardTest (5 ta: guruh/hafta/ball/tartib, faqat shu haftani sanash, mehmon, qo‘shilish–kursdoshlar–hammasi–chiqish, universitetsiz holat). Emulyatorda mehmon ko‘rinishi tekshirildi; haqiqiy hisoblar bilan sinalmagan.
Imzo saqlandi: d3a2db4718240d86a4183ec460a4790dae8b5cb827e50d7b27af2352230afd1b.

APK SHA256: `e4f25d03e6e28a9ab031edfdb9a95651200894d43607e07269653bad5ab2d065`.
