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
