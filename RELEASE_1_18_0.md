# MedStudy 1.18.0 chiqarilishi

Paket `com.medstudy.app`, versionCode56, versionName1.18.0. Mahalliy DB sxemasi3 o‘zgarmadi.

## 3D sifati

- Yangi renderer: studiya yorug‘ligi (asosiy, to‘ldiruvchi va orqa yorug‘lik), to‘qima turiga qarab material (suyak, tog‘ay, muskul, pay, arteriya, vena, nerv, miya, a’zo, bez, shilliq qavat, ko‘z…), yumshoq to‘qimalarda yorug‘likning qizg‘ish sochilishi, nam yaltiroqlik, chetlardagi yorug‘lik (rim), ohangli fon.
- Har bir vertex uchun oldindan pishirilgan soya (ambient occlusion): suyaklar, muskullar va a’zolar tutashgan joylari tabiiy qorayadi.
- 4× MSAA (qo‘llab-quvvatlanmasa avtomatik o‘chadi); bosish (picking) alohida buferda, shuning uchun chetlar silliqlansa ham to‘g‘ri qism tanlanadi.
- Kattalashtirish 25 baravargacha; 20 dan ortiq qismli modellarda ro‘yxatda qidiruv (lotin, o‘zbek, rus, ingliz).
- Yangi MSZ2 formati: delta kodlash bilan ~20% kichikroq, AO ma’lumoti bilan. MSZ1 modellar avvalgidek ochiladi.

## Barcha tizimlar (Anatomiya fani, Z-Anatomy asosida)

Skelet (to‘liq, eski model o‘rniga, bir xil id), bo‘g‘imlar va boylamlar, bosh-bo‘yin / tana / qo‘l / oyoq muskullari, yurak, arteriyalar, venalar, limfa tizimi, bosh miya va orqa miya, periferik nervlar, ko‘z va quloq, nafas olish, hazm qilish, siydik-tanosil (erkak), ichki sekretsiya bezlari — jami 17 model.
Yumshoq to‘qima modellarida och rangli skelet mo‘ljal uchun ko‘rsatiladi («context» qism, «Topib ber»da so‘ralmaydi).

Z-Anatomy faqat erkak tanasini o‘z ichiga oladi — ayol jinsiy a’zolari keyinroq boshqa manbadan qo‘shilishi mumkin.

## Moslik

- 1.18 `atlas3d/catalog2.json` ni o‘qiydi (eski MSZ1 modellar + yangi tizimlar, fayllar `atlas3d/sys/`).
- Eski versiyalar `atlas3d/catalog.json` ni o‘qishda davom etadi — u o‘zgarmagan, ular buzilmaydi.

Litsenziya: Z-Anatomy (CC BY-SA 4.0, BodyParts3D asosida). Har bir modelda manba ko‘rsatilgan; ilova kodi bunga kirmaydi.
