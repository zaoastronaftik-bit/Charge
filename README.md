# Phoenix Power 0.1.0

Нативный Android-проект на Kotlin / Jetpack Compose Material 3. Android 12+.

- Обзор: уровень, температура, напряжение, ток, остаток заряда, тип питания и Battery Saver.
- Питание: root-переключатель Battery Saver на главном экране и во вкладке «Питание», с проверкой реального состояния Android.
- Лаборатория: локальная симуляция 0–100%.
- Material You, светлая и тёмная темы.

## Сборка
GitHub Actions → Build Android APK → PhoenixPower-debug. Локально: JDK 17, Gradle 8.9, Android SDK 35, `gradle :app:assembleDebug`.

Для переключения требуется рабочий root (Magisk/KernelSU) и разрешение su. Применяются `cmd power set-mode` и резервно `settings put global low_power`; при блокировке прошивкой/режимом зарядки приложение сообщает об ошибке, не выдавая её за успех. Приложение не изменяет политики Knox, системный процент батареи или зарядный контроллер.
