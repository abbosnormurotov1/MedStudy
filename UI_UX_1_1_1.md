# MedStudy 1.1.1 — UI/UX yangilanishi

Asosiy yashil rang, avatarlar, ilova belgisi, fanlar tuzilmasi, foydalanuvchi ma’lumotlari va barcha o‘quv funksiyalari saqlangan. Bu versiya mavjud ilova ustiga o‘rnatiladi (versionCode 12, oldingi debug imzo).

## Butun ilovaga tegishli o‘zgarishlar

- Bir xil shrift o‘lchamlari, satr balandligi, vaznlar va kartochka radiuslari. Yorug‘ hamda qorong‘i rejimning barcha surface ranglari moslashtirilgan.
- Planshetda kontent markazda, o‘qishga qulay kenglikda. Kirish va tanishtiruv shakllari juda keng yoyilmaydi. Pastki navigatsiya tartibi o‘zgarmagan: Profil, Kutubxona, Bosh sahifa, Yuklanganlar, Sozlamalar.
- Asosiy bo‘limlarda chalg‘ituvchi ortga strelkasi olib tashlangan; ichki sahifalarda va Android back orqali qaytish ishlaydi. Sarlavha va navigatsiya uzun matnlarni hisobga oladi.
- Sahifa o‘tishlari, tanlov ranglari va tanishtiruv indikatorlarida qisqa, sokin animatsiyalar.
- Bo‘sh holatlar va xabarlar yagona shaklda. Muhim kirish xabarlari asosiy tugma oldida, ekran o‘quvchilariga live-region orqali yetkaziladi.

## Ekranlar va foydalanuvchi yo‘llari

- **Bosh sahifa:** fanlar soni ma’lumotdan olinadi. Saqlanganlar ko‘rsatkichidan to‘g‘ridan to‘g‘ri saqlangan darslarga o‘tish.
- **Saqlanganlar:** profil orqali ham ochiladigan, qidiruvli to‘plam. Darsni ochish va xatcho‘pni olib tashlash; ma’lumotlar oldingi StudyStore orqali ishlaydi.
- **Kutubxona/fan/mavzu:** kartochkalar, matn iyerarxiyasi va bo‘sh holatlar birlashtirilgan. Kutubxonaga yangi namuna kitob qo‘shilmagan.
- **Lug‘at:** ixcham sarlavha; yo‘nalish va qidiruv scroll paytida tepada qoladi. Matn tanlab nusxalanadi. Qisqa avtomatik tarjima ogohlantirishi doim ko‘rinadi, batafsil tushuntirish info tugmasida. UZ/RU/EN, reverse, 5000 atama, internet nazorati va qayta urinish saqlangan.
- **Kirish/ro‘yxatdan o‘tish:** ixcham markaziy shakl, til tugmalari oralig‘i, keyingi maydonga klaviatura bilan o‘tish, kutish indikatori kontrasti va xabarlarning joyi yaxshilangan. Hisobni tiklash hamda mehmon rejimi saqlangan.
- **Profil:** saqlangan ism va avatar asosiy kartada darhol yangilanadi. Avatarlar surilishi haqida ko‘rsatma va klaviatura orqali formani to‘ldirish. Bulut/oflayn saqlash xabarlari bir xil shaklda.
- **Sozlamalar:** tanlovlarning bir xil ramkasi va yumshoq rang o‘tishi; uzun til nomlari o‘raladi. Ilova versiyasi BuildConfig’dan olinadi. Eslatma va vaqt tanlash saqlangan.
- **Yuklanganlar:** dizaynga mos kartochkalar va tushunarli bo‘sh holat; o‘chirish amali ajratilgan. Navbat, foiz, bekor qilish, xatolar va oflayn ochish saqlangan.
- **Matn o‘quvchi:** shrift boshqaruvlari kichik ekranga moslashtirilgan; to‘liq matn, xatcho‘p va o‘qilgan deb belgilash saqlangan.
- **PDF/video:** dars ma’lumoti va yuklab olish boshqaruvi yig‘iladi; ko‘rish maydoniga ko‘proq joy qoladi. PDF asliga mos uzluksiz scroll va avtomatik fullscreen saqlangan, asboblar tor ekranda keyingi qatorga o‘tadi. Video fullscreen boshqaruvlari landshaftda aylantiriladi; tezlik, A–B takrorlash, belgi va vaqtni saqlash saqlangan.
- **Tanishtiruv:** uchta sahifa va boshlang‘ich til tanlash saqlangan, katta ekranda markazga joylashadi.

## Cheklovlar

Lug‘atdagi avtomatik tarjimalar ushbu dizayn yangilanishida qayta tarjima qilinmagan yoki tibbiy tekshiruvdan o‘tkazilmagan. Ularning ogohlantirishlari saqlangan. Host UI tekshiruvlari haqiqiy telefon apparatidagi video ijrosi va TalkBack tekshiruvini to‘liq almashtirmaydi.
