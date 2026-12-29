# HomeFit

Офлайн-приложение для домашних тренировок (Kotlin, Compose, Room, Hilt).

## Сборка
1. Откройте папку в Android Studio (JDK 17 или новее, Android SDK 35) и дождитесь Gradle Sync.
2. Запустите конфигурацию `app` на эмуляторе или телефоне с Android 8.0+.
3. APK: Build → Build APK(s).

Для сборки из терминала сначала создайте wrapper: `gradle wrapper`, затем `./gradlew assembleDebug`.

## Перед публикацией
- Поднять `targetSdk` под актуальное требование Google Play.
- Показать теги безопасности упражнений тренеру или врачу ЛФК.
- Настроить подпись релизной сборки.
