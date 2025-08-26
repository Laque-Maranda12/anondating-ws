# AnonDatingChat (Anonymous Chat)

Готовый Android-проект (Kotlin) с анонимной авторизацией и чатом по комнатам на Firebase Realtime
Database.

## Функциональность

- Анонимная авторизация через Firebase Authentication (Anonymous Sign-In)
- Создание комнаты с названием (roomName) и уникальным `roomId`
- Экран списка комнат (RecyclerView): просмотр и вход
- Экран чата: отправка/приём сообщений в реальном времени (RecyclerView + поле ввода)

## Структура данных (Realtime Database)

```
/rooms/{roomId}/meta
  name: String
  createdAt: Long

/rooms/{roomId}/messages/{messageId}
  senderId: String
  text: String
  timestamp: Long
```

## Требования

- Android Studio Koala+ / AGP 8.12.1
- Min SDK 24, Target/Compile SDK 36

## Настройка Firebase

1) Создайте проект в Firebase Console.
2) Добавьте Android-приложение с пакетом `com.lazar.anondating`.
3) Включите Authentication → Sign-in method → Anonymous.
4) Realtime Database → Создать БД → Режим теста для разработки (позже ужесточите правила).
5) Скачайте `google-services.json` и положите его в папку `app/`.
6) Синхронизируйте Gradle (Android Studio подхватит плагины и зависимости).

## Сборка и запуск

- Откройте проект в Android Studio
- Убедитесь, что `app/google-services.json` на месте
- Выполните Sync Gradle
- Запустите на эмуляторе/устройстве (минимум Android 7.0)

## Экранная навигация

- MainActivity: анонимный вход, создание комнаты, переход к списку комнат
- RoomListActivity: список комнат, тап по комнате → ChatActivity
- ChatActivity: сообщения в реальном времени, ввод и отправка текста

## Ограничения и модерация

- Максимальная длина сообщения: 500 символов
- Rate-limit на отправку: 1 сообщение/секунда

## Рекомендуемые правила безопасности (Production)

Отредактируйте правила Realtime Database для ограничения доступа только авторизованным пользователям
и записи только в выбранную комнату. Пример (адаптируйте под свои требования):

```json
{
  "rules": {
    ".read": "auth != null",
    ".write": "auth != null",
    "rooms": {
      "$roomId": {
        "meta": {
          ".read": "auth != null",
          ".write": "auth != null"
        },
        "messages": {
          ".read": "auth != null",
          "$messageId": {
            ".write": "auth != null && newData.child('senderId').val() == auth.uid && newData.child('text').isString() && newData.child('text').val().length <= 500"
          }
        }
      }
    }
  }
}
```

Эти правила:

- Разрешают чтение/запись только авторизованным пользователям
- Запрещают передачу слишком длинных сообщений
- Требуют, чтобы `senderId` совпадал с `auth.uid`

## Зависимости (минимально необходимые)

- Firebase BoM: `com.google.firebase:firebase-bom:33.5.1`
- Auth KTX: `com.google.firebase:firebase-auth-ktx`
- Database KTX: `com.google.firebase:firebase-database-ktx`
- RecyclerView: `androidx.recyclerview:recyclerview:1.3.2`
- Material: `com.google.android.material:material:1.12.0`

> Примечание: В проекте также присутствуют зависимости Jetpack Compose из шаблона. UI реализован на
XML/RecyclerView, Compose можно удалить при желании.

## Структура проекта

- `app/src/main/java/com/lazar/anondating/MainActivity.kt` — анонимный вход, создание комнаты
- `app/src/main/java/com/lazar/anondating/RoomListActivity.kt` — список комнат
- `app/src/main/java/com/lazar/anondating/ChatActivity.kt` — чат
- `app/src/main/java/com/lazar/anondating/Message.kt` — модель сообщения
- `app/src/main/java/com/lazar/anondating/RoomAdapter.kt` — адаптер для комнат
- `app/src/main/java/com/lazar/anondating/MessageAdapter.kt` — адаптер для сообщений
- Layouts в `app/src/main/res/layout/`: `activity_main.xml`, `activity_room_list.xml`,
  `item_room.xml`, `activity_chat.xml`, `item_message_in.xml`, `item_message_out.xml`
- Манифест: `app/src/main/AndroidManifest.xml`

## Полезное

- Для локальной отладки можете включить `FirebaseDatabase.getInstance().setPersistenceEnabled(true)`
  в `Application`, если потребуется оффлайн-кеш (необязательно).
- При реальном релизе добавьте фильтрацию токсичных слов и антиспам по вашему усмотрению.
