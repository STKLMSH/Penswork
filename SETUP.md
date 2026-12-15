<div align="center">

[**Обзор**](README.md) | [**Установка и запуск**](SETUP.md) | [**Архитектура**](ARCHITECTURE.md)

</div>

---

# Запуск в Windows 10/11

## Что нужно
- JDK 25
- PostgreSQL 16 или новее
- Docker Desktop (для Kafka)

## 1. База данных
Укажите пароль и каталог миграций (PowerShell):

```powershell
$env:PGPASSWORD = "<пароль>"
$migrationDir = if (Test-Path .\db) { '.\db' } else { '.\data\src\main\resources\db\migration' }
```

Для новой базы выполните `V001_schema.sql`, затем при необходимости загрузите демонстрационные данные из `V002_demo.sql`

```powershell
psql -U penswork -d penswork -v ON_ERROR_STOP=1 -f (Join-Path $migrationDir 'V001_schema.sql')
if ($LASTEXITCODE -ne 0) { throw "Ошибка создания схемы" }
psql -U penswork -d penswork -v ON_ERROR_STOP=1 -f (Join-Path $migrationDir 'V002_demo.sql')
if ($LASTEXITCODE -ne 0) { throw "Ошибка загрузки демонстрационных данных" }
```

## 2. Kafka
```powershell
docker compose up -d kafka
```

## 3. Сервер
```powershell
$env:PENSWORK_DB_URL = "jdbc:postgresql://127.0.0.1:5432/penswork"
$env:PENSWORK_DB_USER = "penswork"
$env:PENSWORK_DB_PASSWORD = "<пароль>"
$env:PENSWORK_KAFKA_BOOTSTRAP = "127.0.0.1:9092"
$env:PENSWORK_SERVER_PORT = "5050"

# один раз: пароль учётной записи admin (от 12 символов)
$env:PENSWORK_SETUP_LOGIN = "admin"
$env:PENSWORK_SETUP_PASSWORD = "<пароль администратора>"
java -cp penswork-server.jar server.AccountSetupMain

java -jar penswork-server.jar
```
Сервер готов, когда в консоли появится «Penswork TCP запущен».

## 4. Клиент
```powershell
$env:PENSWORK_SERVER_HOST = "127.0.0.1"
$env:PENSWORK_SERVER_PORT = "5050"
java -jar penswork-client.jar
```