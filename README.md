# Лабораторная работа №6 — цепочка сертификатов и HTTPS

Вариант 20, учёт коммунальных ресурсов. Продолжение ЛР 5 с JWT и PostgreSQL. В ЛР 6 тот же API работает по адресу `https://localhost:8443`.

| Порядок от корня | Сертификат | Назначение |
| --- | --- | --- |
| 1 | RBPO Root CA | Учебный корневой CA |
| 2 | RBPO Issuing CA | Промежуточный CA преподавателя, alias `courseca` |
| 3 | Utilities Lab 6 CA 1БКС24054 | Собственный промежуточный CA с `pathlen:0` |
| 4 | Utilities HTTPS 1БКС24054 | Сертификат сервера, `serverAuth`, SAN `localhost` и `127.0.0.1` |

Исходные файлы и эталонные отпечатки опубликованы в [материалах преподавателя](https://github.com/MatorinFedor/RBPO-ZIOVPO-2026/blob/ddf620235f72577c5ac9c798151cc1509d68b4ee/README.md#задание-6-создание-цепочки-сертификатов-и-настройка-https). В архиве папка `tls` содержит публичные сертификаты и два защищённых паролем PKCS12. `utilities-ca.p12` нужен для подписи серверного сертификата. Приложение использует `utilities-localhost.p12`, в котором хранится серверный ключ и цепочка из четырёх сертификатов. Хранилища и пароли держи локально, в Git добавляй только публичные сертификаты.

## Запуск в IDEA

1. Распакуй архив и открой в IDEA папку с `pom.xml`.
2. Используй базу PostgreSQL `utilities_lab4`, в которой уже выполнен `db/sessions.sql` от ЛР 5. Для свежей базы порядок скриптов и права роли описаны в ЛР 5.
3. Открой **Terminal → PowerShell** из папки с `pom.xml`. Введи актуальный пароль роли `utilities_app` и пароль PKCS12 из сообщения к архиву.

```powershell
$env:DB_URL = 'jdbc:postgresql://localhost:5432/utilities_lab4'
$env:DB_USER = 'utilities_app'
$env:DB_PASSWORD = Read-Host 'Пароль роли utilities_app'
$env:TLS_KEYSTORE_PASSWORD = Read-Host 'Пароль TLS-хранилища из сообщения'

if (-not $env:JWT_SECRET) {
    $key = New-Object byte[] 32
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($key)
    $rng.Dispose()
    $env:JWT_SECRET = [Convert]::ToBase64String($key)
}

.\mvnw.cmd spring-boot:run
```

Ожидаемая строка в терминале — `Tomcat started on port 8443 (https)`. Пароль жителя для `/auth/login` берётся из учётной записи в приложении. Если в этом же терминале сохранён ключ JWT из ЛР 5, он используется повторно.

## Проверка в браузере

Учебный промежуточный закрытый ключ опубликован в материалах курса, поэтому импортируй корень только в отдельный профиль Firefox для проверки localhost. Для обычной работы используй основной профиль. Удалить учебный профиль можно после демонстрации.

1. В Firefox открой `about:profiles`, создай отдельный профиль **RBPO Lab 6** и запусти его в новом окне.
2. В этом окне открой **Настройки → Приватность и защита → Сертификаты → Просмотр сертификатов → Центры сертификации → Импорт**. Выбери `tls/course-root-ca.crt` и разреши доверять этому центру для идентификации веб-сайтов.
3. Открой `https://localhost:8443/api/auth/me`. Ожидается ответ `401` без предупреждения о сертификате, поскольку браузер обращается к защищённому маршруту без access-токена.
4. В сведениях о соединении открой сертификат. Проверь четыре звена цепочки и имя серверного сертификата.

Отпечаток корня можно сверить командой `keytool -printcert -file tls/course-root-ca.crt`. Ожидаемый SHA-256 — `9A:D6:EC:24:B4:E6:18:A8:2C:4B:F7:E1:9C:8A:F3:F4:E0:22:68:03:A3:97:74:5C:98:79:F7:DC:06:11:36:DF`.

## Проверка API

Для быстрой проверки TLS из корня проекта в Windows:

```powershell
curl.exe --cacert tls/course-root-ca.crt -i https://localhost:8443/api/auth/me
```

Для входа и проверки ротации можно импортировать `postman/utilities.postman_collection.json`. В Postman включи проверку SSL и добавь `tls/course-root-ca.crt` в **Settings → Certificates → CA Certificates** на время работы с этим стендом. Выполни логин из коллекции и запрос профиля с access-токеном. В `requests.http` адрес тоже задан с HTTPS.

Чтобы посмотреть цепочку непосредственно в серверном хранилище, выполни в терминале, где задан пароль:

```powershell
keytool -list -v -alias utilities-localhost -keystore tls/utilities-localhost.p12 -storepass:env TLS_KEYSTORE_PASSWORD
```
