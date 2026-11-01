# 5 000 yozuvli katalog — texnik qayd

## Ichki manba tartibi

Foydalanuvchi manba va usul belgilarini UIga chiqarmaslikni so‘radi. Kuzatuv ma’lumotlari JSON/source ichida saqlanadi, ekranda ko‘rsatilmaydi. Bu ma’lumotlar tibbiy ekspertiza yoki inson tekshiruvidan o‘tganlik haqidagi da’vo emas.

1 256 bosh so‘zning o‘zbekcha ma’nosi oldingi kitob nusxasidan aynan saqlandi. Butun yozuv emas, aynan shu lotincha bosh so‘z/ibora mavjud bo‘lsagina kitob ma’nosi avtomatik izohdan ustun turadi.

Internetdan TA2Viewer 2.07 JS korpusi qayta yuklandi. Undan 3 744 qo‘shimcha noyob lotincha-inglizcha tibbiy atama tanlandi; bo‘lim sarlavhalari, raqam/kodlar va paragrafga o‘xshash yozuvlar chiqarildi. Nomlar tizimlar bo‘yicha tarqalgan holda tanlandi, sodda bir so‘zli atamalar ham kiritildi. Asl 1 256 kitob so‘zi yo‘qolmagan.

Kitobdan olingan 1 095 ta yetishmagan inglizcha solishtirma izoh va os homografi uchun ixcham inglizcha glosslar tayyorlanib ko‘zdan kechirildi (`dictionary/generation/book-english.tsv`). Bu fayl mustaqil nashr etilgan inglizcha tibbiy lug‘at degani emas. NLLBning dastlabki uz-en xom natijalari ayrim so‘zlarda yaroqsiz bo‘lgani uchun faol katalogga olinmadi.

Yangi UZ izohlari inglizcha atamaga asoslangan terminologik lug‘at, genitiv/ot birikmasi qoidalari va yordamchi NLLB natijalari bilan tayyorlandi. Kam uchraydigan ilmiy o‘zaklar noto‘g‘ri ma’noga o‘girilmasligi uchun xalqaro termin ko‘rinishi saqlandi/transliteratsiya qilindi. Ruscha izohlar inglizchadan NLLB orqali hosil qilindi. Model avtomatik tarjima bo‘lgani uchun til va terminologik xatolar ehtimoli bor; 5 000 yozuv to‘liq mutaxassis tahriridan o‘tdi degan da’vo qilinmaydi.

Faol faylda aynan 5 000 noyob lotincha bosh so‘z, uchala tilda bo‘sh bo‘lmagan gloss va 1 256 ta kitob izohi saqlanishi tekshiriladi. Manba/usul maydonlarini UI o‘qib chiqarmaydi. Inglizcha gloss UZ/RU natijalari yonida solishtirish uchun ko‘rinadi.

Model vaznlari APK/source ZIPga kiritilmagan. Tayyor izohlar build vaqtida katalogda saqlanadi; foydalanuvchidan tarjima API kaliti so‘ralmaydi. Avvalgi internet mavjudligini tekshirish qoidasi saqlangan.

## Asosiy tashqi manbalar

- https://ta2viewer.openanatomy.org/
- https://ta2viewer.openanatomy.org/static/js/main.0f36751c.chunk.js
- https://www.openanatomy.org/
- FIPAT. Terminologia Anatomica. 2nd edition, 2.07, 2019 (individual terms public domain).
- Meta NLLB-200-distilled-600M, CTranslate2 int8; faqat tayyorlash muhitida ishlatilgan.

Generation skriptlari ushbu ish muhitidagi oraliq fayllar bilan ishlagan; ularni boshqa muhitga ko‘chirganda yo‘llar va model joyi moslashtirilishi kerak. Faol katalogni qo‘lda tahrirlash uchun model ishga tushirish shart emas.
