# LMS Stats Bot

Приватный Telegram-бот на Spring Boot (Java 17) со встроенной базой H2 для отслеживания очереди непроверенных работ и статистики проверок преподавателя.

## Возможности

- `/start` — регистрация владельца, вывод `chatId` и справки.
- `/info` — список доступных команд.
- `/pending` — текущая очередь непроверенных домашних работ и дипломов с ближайшими дедлайнами.
- `/stats` — статистика проверок за последние 2 месяца + текущий месяц (итерации по месяцам, по дням за последние 15 дней и процент просрочек).
- `/myid` — отображение вашего Telegram `chatId`.
- Ежедневная автоматическая отправка статистики в `00:02` (Europe/Moscow).
- Ограничение доступа только для владельца (`ALLOWED_CHAT_IDS` / `ALLOWED_USERNAMES` или автопривязка к первому пользователю).
- Поддержка HTTP / SOCKS4 / SOCKS5 прокси для Telegram API и LMS API.

## Требования

- Docker и Docker Compose
- Telegram-бот (создаётся через `@BotFather`)
- Параметры LMS API и OAuth (задаются в `.env`)

## Настройка и запуск

1. Скопируйте шаблон переменных окружения:

```powershell
cp .env.example .env
```

2. Заполните `.env`:
   - `BOT_NAME`, `BOT_API_KEY` — имя и токен вашего Telegram-бота.
   - `LMS_API_BASE_URL`, `LMS_AUTH_HEADER`, `LMS_OAUTH_TOKEN_URL`, `LMS_OAUTH_CLIENT_ID` — URL-ы и `client_id` вашей LMS-платформы.
   - `ALLOWED_CHAT_IDS` / `ALLOWED_USERNAMES` — ваш Telegram ID или username (если оставить пустыми при `BOT_AUTO_LOCK_FIRST_USER=true`, бот закрепится за первым пользователем, отправившим `/start`).

3. Соберите и запустите контейнер:

```powershell
docker compose up -d --build
```

Посмотреть логи:

```powershell
docker compose logs -f
```

Пересобрать после изменений:

```powershell
docker compose up -d --build --force-recreate
```

Остановить:

```powershell
docker compose down
```

## Где взять параметры LMS API и OAuth

Все 4 параметра можно узнать за 1–2 минуты через инструменты разработчика браузера (**DevTools**, клавиша `F12` → вкладка **Сеть / Network** → фильтр **Fetch/XHR**) на открытой авторизованной вкладке вашей LMS-платформы.

| Переменная | Что это | Где найти в DevTools | Пример (заглушка) |
| --- | --- | --- | --- |
| `LMS_API_BASE_URL` | Базовый URL LMS без `/` в конце | Адресная строка браузера или префикс URL любого XHR-запроса к `/api/v3/...` | `https://lms.example.com` |
| `LMS_AUTH_HEADER` | Имя HTTP-заголовка с `Bearer`-токеном | Выберите любой успешный запрос к `/api/v3/users/current/` → **Заголовки запроса (Request Headers)** → найдите строку со значением `Bearer eyJ...` и возьмите имя заголовка | `Authorization` или `X-Auth-Passport` |
| `LMS_OAUTH_TOKEN_URL` | URL OAuth2-эндпоинта обновления токена | Включите **Сохранять лог (Preserve log)**, обновите сессию или войдите заново → отфильтруйте по `token` / `oauth` → найдите `POST`-запрос обновления токена | `https://auth.example.com/oauth/token` |
| `LMS_OAUTH_CLIENT_ID` | Публичный `client_id` веб-приложения | В том же `POST`-запросе к `.../oauth/token` откройте вкладку **Payload / Запрос** (поле `client_id`), либо посмотрите параметр `?client_id=...` в URL при редиректе на страницу входа `/oauth/authorize` | `00000000-0000-0000-0000-000000000000` |

### Пошаговая проверка

1. Откройте кабинет преподавателя в браузере и нажмите `F12` → вкладка **Network (Сеть)** → включите фильтр **Fetch/XHR**.
2. Обновите страницу (`F5`) и кликните по запросу `.../api/v3/users/current/`:
   - часть адреса до `/api/v3/...` — это **`LMS_API_BASE_URL`**;
   - в блоке **Request Headers** найдите заголовок со значением `Bearer <JWT>` — его название и есть **`LMS_AUTH_HEADER`**.
3. Чтобы узнать **`LMS_OAUTH_TOKEN_URL`** и **`LMS_OAUTH_CLIENT_ID`**:
   - откройте в режиме инкогнито `LMS_API_BASE_URL` — при редиректе на страницу авторизации в адресной строке часто виден домен сервера авторизации (`https://auth.example.com/...`) и параметр `client_id=...`;
   - либо включите **Preserve log** в **Network**, войдите в аккаунт и посмотрите `POST`-запрос на `.../oauth/token`: его URL — это **`LMS_OAUTH_TOKEN_URL`**, а поле `client_id` в JSON-теле — **`LMS_OAUTH_CLIENT_ID`**.

### Пример заполнения блока в `.env`

```env
LMS_API_BASE_URL=https://lms.example.com
LMS_AUTH_HEADER=X-Auth-Passport
LMS_OAUTH_TOKEN_URL=https://auth.example.com/oauth/token
LMS_OAUTH_CLIENT_ID=00000000-0000-0000-0000-000000000000
```

> Значения в примере выше — демонстрационные заглушки. Реальные значения храните только в локальном `.env` (он исключён из Git через `.gitignore`).

## Настройка прокси

Для работы Telegram-бота через прокси достаточно задать одну строку `PROXY_URL` в `.env` — протокол, хост, порт, логин и пароль парсятся автоматически:

```env
# SOCKS5 с авторизацией:
PROXY_URL=socks5://user:password@1.2.3.4:1080

# SOCKS5 без авторизации (локальный прокси на хосте Windows/macOS):
PROXY_URL=socks5://host.docker.internal:10808

# Поддерживаются схемы: socks5://, socks5h://, socks4://, http://
# Пустое значение PROXY_URL= отключает прокси.
```

> На Windows/macOS для доступа из Docker-контейнера к локальному прокси на хосте используйте `host.docker.internal` вместо `127.0.0.1`.

Для маршрутизации запросов к LMS API через прокси аналогично задайте `LMS_PROXY_URL` в том же формате. После изменения `.env` выполните `docker compose up -d --force-recreate`.

## Расширение для Firefox (`firefox-extension/`)

В папке `firefox-extension/` находится локальное расширение для быстрого копирования `refresh-token`, `access-token` и `cookies` с открытой авторизованной вкладки.

### Подключение в Firefox

1. Откройте в адресной строке Firefox:
   ```text
   about:debugging#/runtime/this-firefox
   ```
2. Нажмите **«Загрузить временное дополнение…»** (*Load Temporary Add-on…*).
3. Выберите файл `firefox-extension/manifest.json`.
4. Откройте авторизованную вкладку LMS-платформы, нажмите на иконку **LMS Token Helper** на панели инструментов и скопируйте `Refresh Token`.
5. Отправьте скопированный токен боту в Telegram.

Для постоянной установки без подписи Mozilla используйте **Firefox Developer Edition** / **Nightly** (`about:config` → `xpinstall.signatures.required = false`) и упакуйте содержимое `firefox-extension/` в `.xpi`.
