# Lug‘at manbasi va tekshiruv — 1.2.0

## Amaldagi qamrov

1 256 ta noyob lotincha bosh so‘z va ibora; har bir o‘zbekcha ma’no kitob sahifasi va lug‘at shakliga bog‘langan. Homograflarda grammatik shakllar alohida saqlanadi: masalan, os/oris va os/ossis. Ma’nolar avtomatik tarjima qilinmaydi.

Asosiy manba: L.U. Xo‘jayeva, X.A. Zohidova, Z.Z. Rahmatullayeva, «Lotin tili», Toshkent, 2005. Foydalanuvchi taqdim etgan 152 sahifali PDF; lug‘at bo‘limlari 117–134 va 135–147. SHA256: 579d8ce116d10e77772ef4d3945d9c1a0ae0dffee2943b4b5cd1e30da9bb864b.

Inglizcha qo‘shimcha qamrov 161 ta: oldindan belgilangan original FIPAT TA2 2.07 korpusidagi aynan mos lotincha nomlarning inglizcha nomlari. Ular o‘zbekcha ma’nolarning inglizchaga avtomatik tarjimasi emas. Homografga tegishli TA2 ma’nosi barcha kitob ma’nolarini qamramasligi mumkin; inglizcha manba alohida yoziladi.

Ruscha manbali izoh ushbu PDFda berilmagan. Ruscha natijalar to‘qilmaydi. Tanlov va teskari qidiruv kelajakdagi tekshirilgan manbalar uchun saqlangan. Ilova tilini almashtirish lug‘atning kontent manbasini o‘zgartirmaydi. Oldingi internet mavjudligini tekshirish saqlangan; kitob ma’lumotlari xatosiz bir xil nusxada bo‘lishi uchun lokal assetdan o‘qiladi.

## Ko‘chirish va ehtiyotkor tanlash

Ikki ustunli lug‘atlar Poppler matn koordinatalari orqali ustunlar aralashmasdan o‘qildi. Satrdan satrga ko‘chgan so‘zlar birlashtirildi; apostrof va shrift kodlari tiklandi. Asl satrlar book-source/raw-*.json ichida. Oddiy bo‘shliq/grammatika tozalashlaridan tashqari tarjima matni o‘zgartirilmadi. Ichma-ich iboralar alohida atama sifatida ajratildi.

Kitobda ham tipografik va qarama-qarshi yozuvlar bor. Masalan, oldingi bucca/buccalis satrlari o‘rniga 139-betdagi teskari lug‘at juftliklari olindi; sut/lac 143-betdan olindi. “crassum duodenum” kabi shubhali iboralar qabul qilinmadi. 366 ta tekshirish yozuvi ichiga noaniq satrlar va boshqa joydan tasdiqlanmagan teskari bosh so‘zlar kiradi; bu 366 ta tibbiy xato degani emas.

Bu ish manbaga sodiq ko‘chirish va strukturaviy tekshiruvdir. Kitobning barcha tibbiy xulosalari mustaqil mutaxassis tomonidan qayta tahrir qilindi degan da’vo qilinmaydi. 5 000 ta tarjima bor degan eski yozuvlar amaldagi ilovadan olib tashlangan.

## Tahrirlash

Faol JSON: app/src/main/assets/dictionary/book-glossary-v2.json. Tahrir jadvali: dictionary/glossary-review.csv. Har bir yangi izohga manba sahifasi, sourceForm va lug‘at bo‘limi yozilsin. BookSource parser sahifa oralig‘i, bo‘sh maydonlar, takror bosh so‘z va EN manbasini tekshiradi.

Manba PDF va qabul qilinmagan yozuvlar dictionary/book-source ichida. Bu kitob faqat lug‘atni tayyorlash manbasi sifatida ishlatildi; kutubxona hostingiga avtomatik yuklanmadi.
