package com.medstudy.app

private val authTranslations = mapOf(
    "Yangi hisob yarating" to ("Создайте аккаунт" to "Create an account"),
    "Hisobingizga kiring" to ("Войдите в аккаунт" to "Sign in to your account"),
    "Parol" to ("Пароль" to "Password"),
    "Parolni takrorlang" to ("Повторите пароль" to "Confirm password"),
    "Parolni yashirish" to ("Скрыть пароль" to "Hide password"),
    "Parolni ko‘rsatish" to ("Показать пароль" to "Show password"),
    "Kutilmoqda..." to ("Подождите..." to "Please wait..."),
    "Ro‘yxatdan o‘tish" to ("Зарегистрироваться" to "Register"),
    "Tizimga kirish" to ("Войти" to "Sign in"),
    "Hisobingiz bormi? Tizimga kiring" to ("Уже есть аккаунт? Войти" to "Already have an account? Sign in"),
    "Hisobingiz yo‘qmi? Ro‘yxatdan o‘ting" to ("Нет аккаунта? Зарегистрируйтесь" to "No account? Register"),
    "Parolni unutdingizmi?" to ("Забыли пароль?" to "Forgot password?"),
    "Mehmon sifatida davom etish" to ("Продолжить как гость" to "Continue as guest"),
    "Email va parolni kiriting." to ("Введите email и пароль." to "Enter your email and password."),
    "Parollar bir xil emas." to ("Пароли не совпадают." to "Passwords do not match."),
    "Ulanish vaqti tugadi. Qayta urining." to ("Время ожидания истекло. Повторите." to "Connection timed out. Retry."),
    "Ulanish vaqti tugadi." to ("Время ожидания истекло." to "Connection timed out."),
    "Hisob mavjud bo‘lsa, tiklash xati yuboriladi. Emailingizni tekshiring." to ("Если аккаунт существует, письмо отправлено. Проверьте почту." to "If an account exists, a reset email will be sent. Check your inbox."),
    "Ma’lumotlarni tekshiring." to ("Проверьте данные." to "Check your details."),
    "Internetga ulanib qayta urining." to ("Подключитесь к интернету и повторите." to "Connect to the internet and retry."),
    "Bu email bilan hisob mavjud. Kirish bo‘limidan foydalaning." to ("Аккаунт уже существует. Войдите." to "An account already exists. Sign in."),
    "Email manzili noto‘g‘ri." to ("Некорректный email." to "Invalid email address."),
    "Parol kamida 6 belgidan iborat bo‘lsin." to ("Пароль должен содержать минимум 6 символов." to "Use a password of at least 6 characters."),
    "Email orqali kirish hali yoqilmagan. Mehmon sifatida davom etishingiz mumkin." to ("Вход по email недоступен. Продолжите как гость." to "Email sign-in is unavailable. Continue as guest."),
    "Kirish amalga oshmadi. Email va parolni tekshiring." to ("Не удалось войти. Проверьте email и пароль." to "Sign-in failed. Check your email and password."),
    "Ulanishda xatolik. Qayta urining yoki mehmon sifatida davom eting." to ("Ошибка подключения. Повторите или продолжите как гость." to "Connection error. Retry or continue as guest.")
)
fun authText(language: String, text: String): String = authTranslations[text]?.let { when(language) { "RU" -> it.first; "EN" -> it.second; else -> text } } ?: text
