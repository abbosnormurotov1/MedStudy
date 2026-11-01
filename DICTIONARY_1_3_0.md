# MedStudy 1.3.0 — lug‘at tekshiruvi

## Natija

| Ko‘rsatkich | Oldin | Hozir |
|---|---:|---:|
| Faol lotincha bosh so‘z va ibora | 9 468 | 8 318 |
| O‘zbekcha ma’nosi bor | 7 914 | 8 318 |
| Ruscha ma’nosi bor | 9 468 | 8 074 |
| Inglizcha solishtirish ma’nosi bor | 7 814 | 6 659 |
| Foydalanuvchi bergan UZ | 3 512 | 3 512 |
| Foydalanuvchi bergan RU | 4 115 | 4 115 |
| Foydalanuvchi UZ/RU atamalarining birlashmasi | 5 794 | 5 794 |
| Kitobdan saqlangan bosh so‘zlar | 1 256 | 1 256 |
| O‘zbekchasi yetishmagan atamalar | 1 554 | 0 |

RU to‘plami UZ to‘plamidan katta edi. To‘plamlar bir xil bo‘lmagani uchun yetishmagan UZ ma’nolar soni oddiy 4115−3512 ayirmasidan farq qiladi. Faqat bo‘sh UZ kataklarga 1554 yangi tarjima qo‘shildi. Oldindan bor bir xil ma’nolar takrorlanmadi; foydalanuvchi matni va kitobdagi asl ma’nolar almashtirilmadi.

## Tekshiruv qarorlari

Tasdiqlanmagan 6991 yozuvdagi 11323 tarjima katagi alohida ko‘rib chiqildi: 3160 UZ, 4254 RU va 3909 EN. Qo‘shimcha 1554 yangi UZ tarjima ham tibbiy ma’noda tayyorlandi. Bu yordamchining mustaqil semantik bahosi; yangi tarjimalar tashqi avtomatik tarjima xizmatidan olinmadi. Bu mustaqil tibbiy ekspert sertifikatsiyasi degani emas. Foydalanuvchi yoki kitobda avvaldan berilgan matnlar ushbu yangi avtomatik tarjima tekshiruvi doirasida qayta yozilmadi.

- 1150 ta foydalanuvchi/kitobga tegishli bo‘lmagan xato yoki ishonchsiz qo‘shimcha bosh so‘z faol lug‘atdan chiqarildi. Bunday yozuvda bir til to‘g‘ri bo‘lsa ham, boshqa tildagi ishonchsiz tarjima sababli yozuv butunlay chiqarildi. 2168 tarjima katagi shu bosh so‘zlar bilan birga chiqarildi.
- Saqlanishi kerak bo‘lgan atamalarda faqat xato avtomatik katak tozalandi: 244 RU va 5 EN. Asl UZ/RU va kitob ma’nolari saqlandi.
- Foydalanuvchi RU atamalariga qo‘shilgan 29 noto‘g‘ri avtomatik UZ ma’no tibbiy ma’noda tuzatildi.
- 8877 mavjud katak ma’nosi maqbul deb qoldirildi; 1554 yangi UZ qo‘shildi. Faol katalogda 10460 yordamchi tekshirgan katak mavjud.
- Ilgari manba bilan moslashtirilgan kataklar o‘zgartirilmadi; ammo yuqoridagi butun yozuvni chiqarish qoidasi ularning ayrimlari bor yozuvlarga ham qo‘llandi. Oldingi1022 tahrirdan896 tasi faol lug‘atda qoldi, qolganlari chiqarilgan yozuvlar arxivida bor.

Misollar: bo‘yin nervlari “шейки матки” bilan, miya qorinchasi “желудок” bilan, medial yo‘nalish “средний” bilan, anatomik do‘mboqcha “туберкулёз” bilan, barmoq “цифровой” bilan chalkashgan joylar chiqarildi. Tarjima maydonida qolib ketgan inglizcha va buzilgan lotincha bo‘laklar ham baholandi. “Scabies” uchun “кашель”, “urtica” uchun “ящерица” kabi izohlar tozalandi, asl kitob atamasi esa saqlandi.

## Qidiruv va belgi

8 318 bosh so‘z 7 000 dan ko‘p: bosh sahifa va lug‘atda UZ/RU/EN uchun “7000+”. Miqdor ko‘paytirilmadi va bir ma’noni takrorlab son to‘ldirilmadi.

6419 yozuvda uchala til bor, 1655 yozuv UZ–RU, 240 yozuv UZ–EN va 4 yozuv faqat UZ. Har bir til qidiruvi mavjud tarjimalarga qarab filtrlaydi; bo‘sh katak uchun taxminiy ma’no ko‘rsatilmaydi. Til almashtirish, reverse va EN solishtirish saqlanadi.

## Audit fayllari

`dictionary/assistant-review-1.3.0/` ichida:

- `review-ledger.csv` / `.json`: har bir tekshirilgan katakning oldingi matni, qarori, natijasi va sababi.
- `removed-entries.json`: 1150 chiqarilgan yozuvning to‘liq nusxasi va sabablari.
- `cleared-translations.json`: saqlangan atamalardagi olib tashlangan yoki tuzatilgan tarjimalar.
- `new-uz.json`: 1554 yangi tarjima, unga asos bo‘lgan foydalanuvchi RU matni bilan.
- `before.json`: boshlang‘ich9468 atamali katalog. `prepare.py` va qaror fayllari bilan yangi katalogni qayta yaratish mumkin.
- `counts.json`: aniq yakuniy sonlar va audit nazorat yig‘indilari.

Tahrirlar ilovadagi muallif tarjimasi sifatida belgilanmagan. Ichki audit foydalanuvchi bergan tarjimalar, oldingi manba mosligi va ushbu yordamchi tekshiruvini alohida saqlaydi. Interfeysda manba yoki avtomatik tarjima belgisi qo‘shilmadi.
