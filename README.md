# Phoenix Power 0.1.0

Нативный Android-проект на Kotlin / Jetpack Compose Material 3. Android 12+.

- Обзор: уровень, температура, напряжение, ток, остаток заряда, тип питания и Battery Saver.
- Питание: системные настройки с учётом политик администратора.
- Лаборатория: локальная симуляция 0–100%.
- Material You, светлая и тёмная темы.

## Сборка
GitHub Actions → Build Android APK → PhoenixPower-debug. Локально: JDK 17, Gradle 8.9, Android SDK 35, `gradle :app:assembleDebug`.

Приложение не изменяет политики Knox, системный процент батареи или зарядный контроллер.
