# Лабораторная работа №5 — учёт коммунальных ресурсов

Вариант 20. Java 17+, Spring Boot, Maven, Spring JDBC и PostgreSQL. Используются профили пользователей и роли ADMIN и RESIDENT из ЛР 4.

| Запрос | Тело JSON | Успех |
| --- | --- | --- |
| POST /auth/login | username (email), password, необязательный deviceId | 200 |
| POST /auth/register | name, email, password, необязательный deviceId | 201 |
| POST /auth/refresh | refreshToken | 200 |

Во всех трёх ответах приходят `accessToken` и `refreshToken`. Для защищённых запросов укажи `Authorization: Bearer <accessToken>`. Регистрация создаёт жителя. Обновление пары принимает refresh в теле запроса. Для входа и обновления используются разные типы JWT с подписью HS256.

## Подготовка PostgreSQL

Создай базу `utilities_lab5` в pgAdmin. Если роль `utilities_app` уже создана в ЛР 4, используй её. Иначе создай её от имени `postgres`, подставив свой пароль.

```sql
CREATE ROLE utilities_app LOGIN PASSWORD 'YOUR_DB_PASSWORD';
```

В Query Tool базы `utilities_lab5` от имени владельца выполни `db/schema.sql`, `db/seed.sql`, `db/security.sql` и `db/sessions.sql` в указанном порядке. Выдай права на таблицы предметной области и последовательности.

```sql
GRANT CONNECT ON DATABASE utilities_lab5 TO utilities_app;
GRANT USAGE ON SCHEMA public TO utilities_app;
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT SELECT, INSERT, UPDATE, DELETE
    ON app_users, premises, meters, meter_readings, utility_charges TO utilities_app;
GRANT USAGE ON ALL SEQUENCES IN SCHEMA public TO utilities_app;
```

При запуске на уже настроенной базе ЛР 4 достаточно выполнить в ней `db/sessions.sql` и указать эту базу в `DB_URL`.

## Запуск в PowerShell

```powershell
$env:DB_URL='jdbc:postgresql://localhost:5432/utilities_lab5'
$env:DB_USER='utilities_app'
$env:DB_PASSWORD='YOUR_DB_PASSWORD'
$key = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($key)
$rng.Dispose()
$env:JWT_SECRET=[Convert]::ToBase64String($key)
$env:SPRING_PROFILES_ACTIVE='demo'
$env:DEMO_ADMIN_PASSWORD='DemoAdmin!2026'
$env:DEMO_RESIDENT_PASSWORD='DemoResident!2026'
.\mvnw.cmd spring-boot:run
```

Сохраняй свой JWT-ключ между запусками, если нужна работа ранее выданных токенов. Сроки жизни по умолчанию — 15 минут и 7 дней. Их можно задать переменными `JWT_ACCESS_TTL` и `JWT_REFRESH_TTL` в формате ISO-8601, например `PT1M` и `P1D`. Профиль demo создаёт демонстрационные аккаунты для свежей базы из seed. Для уже созданных аккаунтов используй действующие пароли.

## Проверка

Импортируй `postman/utilities.postman_collection.json` или открой `requests.http` в IDEA. В Postman заполни переменные паролей. Для IDEA скопируй `http-client.private.env.example.json` в `http-client.private.env.json` и заполни значения. Для привязанных к месяцу запросов укажи тестовый период из `db/seed.sql`.

1. Войди как `resident1@example.com` и проверь профиль по access через `GET /api/auth/me`.
2. Выполни обновление. Старая строка станет USED, для новой пары появится ACTIVE с тем же deviceId.
3. Повтори старый refresh. Сервер вернёт 401, старая строка станет REVOKED, новая останется ACTIVE.

В pgAdmin можно наблюдать состояния, не выводя сами токены.

```sql
SELECT id, username, device_id, status, access_token_expiry, refresh_token_expiry
FROM public.user_sessions
WHERE username = 'resident1@example.com'
ORDER BY refresh_token_expiry, status;
```

Репозиторий блокирует строку refresh-сессии на время обмена. Переход в USED и вставка ACTIVE выполняются в одной транзакции. При повторном запросе фиксация REVOKED завершается до отправки HTTP 401.
