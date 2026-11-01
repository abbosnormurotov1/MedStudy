# MedStudy media hosting — R2 sinovi

Fayllar ilovaning APKsiga kiritilmaydi. Bu papkadagi `lessons` katalogi alohida Cloudflare R2 Standard bucketga joylanadi. 2026-10-25 kuni R2 aktivlashtirildi, `medstudy-lessons` Standard bucket yaratildi va ikkala fayl `lessons/` ichiga yuklandi. Ommaviy sinov manzili: `https://pub-8a1e868751c145b6b3d72fcf0f2ea1cb.r2.dev`. To'liq GET, SHA-256, Content-Type va Range/206 tekshirildi. Quyidagi qadamlar yangi hosting ulash yoki ko'chirish uchun saqlandi.

## Ulanish

1. Cloudflare Dashboard → Storage & databases → R2 Object Storage.
2. R2 uchun karta va billing ma'lumotlarini hisob egasi o'zi kiritadi. Boshlang'ich to'lov $0, ammo bepul limitdan oshsa hisob-kitob qilinadi. Mutlaq bepul yoki avtomatik xarajat to'xtatuvchi limit deb hisoblamang.
3. `medstudy-lessons` nomli yangi, faqat o'quv fayllari uchun bucket yarating. Standard saqlash turini tanlang.
4. Bucketda `lessons/` katalogini yarating va unda `anatomy_intro.pdf`, `anatomy_intro.mp4` fayllarini yuklang. PDF Content-Type `application/pdf`, video `video/mp4`. MP4 allaqachon faststart H.264/AAC formatida.
5. Sinov uchun Settings → Public Development URL → Enable. Bucketdagi ushbu o'quv fayllari havolasi bor barchaga ochiq bo'ladi. Ilovaga S3 API kaliti yoki maxfiy token kiritilmaydi.
6. `https://pub-....r2.dev/lessons/anatomy_intro.pdf` va `.mp4` fayllari autentifikatsiyasiz GET bilan ochilishi kerak. Video seek uchun Range so'rovi `206 Partial Content` qaytishini tekshiring.
7. APK yig'ishda bucketning ildiz HTTPS manzilini `-PmedstudyMediaBaseUrl=https://pub-....r2.dev` qilib bering. Oxiriga `/lessons` qo'shmang.
8. Butun faylni yuklab tekshirganda hajm va SHA-256 qiymatlarini `SHA256SUMS` bilan solishtiring. Telefon sinovi: onlayn video seek; PDF; har birini yuklash; samolyot rejimida Yuklanganlar orqali ochish; o'chirish; qayta yuklash.

`r2.dev` faqat sinov uchun, tezlik/so'rov cheklovlari bor. Keng ommaga chiqarishdan oldin R2 bucketga o'zingizga tegishli domenni ulang. Domeyn kerak bo'lsa uning narxi alohida; hozirgi sinovga domen sotib olish shart emas.

Bepul limitlar (2026-10-25 tekshirildi): Standard 10 GB-month, Class A 1 million/oy, Class B 10 million/oy; internetga uzatish uchun egress haqi yo'q. Boshqa xizmatlar/ortiqcha operatsiyalar alohida xarajat keltirishi mumkin. Bulut billing bildirishnomalari o'z-o'zidan xarajatni qat'iy to'xtatmaydi.

Rasmiy manbalar:
- https://developers.cloudflare.com/r2/pricing/
- https://developers.cloudflare.com/r2/get-started/
- https://developers.cloudflare.com/r2/buckets/public-buckets/

## Fayllar

| Yo'l | Bayt |
|---|---:|
| lessons/anatomy_intro.pdf | 2327946 |
| lessons/anatomy_intro.mp4 | 77752728 |

Manba ZIP ichida ushbu fayllar bor, APK ichida bo'lmaydi. Test PDF nusxasi faqat `src/test/resources` ichida bo'lib, APKga kirmaydi.
