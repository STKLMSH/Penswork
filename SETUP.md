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
Создайте базу и примените скрипты по порядку (PowerShell):

```powershell
$env:PGPASSWORD = "<пароль>"
Get-ChildItem db\V*.sql | Sort-Object Name | ForEach-Object {
    psql -U penswork -d penswork -v ON_ERROR_STOP=1 -f $_.FullName
}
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