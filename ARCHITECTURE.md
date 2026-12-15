<div align="center">

[**Обзор**](README.md) | [**Установка и запуск**](SETUP.md) | [**Архитектура**](ARCHITECTURE.md)

</div>

---

# Структура проекта

```
Penswork
├── model/                                  — доменные модели
├── core/                                   — бизнес-логика
├── data/                                   — репозитории и работа с PostgreSQL через JDBC и Hibernate
│   └── src/main/resources/db/migration/
│       ├── V001_schema.sql                 — создание схемы базы данных
│       └── V002_demo.sql                   — загрузка демонстрационных данных
├── server/                                 — TCP-сервер, обработка запросов и уведомления через Kafka
├── ui/                                     — клиент на Java Swing
├── .github/workflows/ci.yml                — сборка, тестирование и публикация релиза
├── compose.yaml                            — запуск Kafka через Docker Compose
├── pom.xml                                 — родительская конфигурация

```