# Media Portal CMS

REST API-сервис управления контентом медиапортала на **Java 21** и **Spring Boot 3.4**.
Поддерживает CRUD-операции для статей (`Articles`), видео (`Videos`), подкастов и их выпусков (`Podcasts & Episodes`), хранение данных в **PostgreSQL** с миграциями **Flyway**, кеширование ответов и подсчёт популярности контента за последний час в **Redis**.

## Архитектура

Приложение построено по слоистой архитектуре:

- **Controller** — REST-контроллеры (`/api/v1/**`), валидация входных DTO (`jakarta.validation`), документация OpenAPI/Swagger.
- **Service** — бизнес-логика, управление транзакциями, декларативное кеширование (`@Cacheable`, `@CacheEvict`), учёт просмотров через `PopularityTracker`.
- **Repository** — доступ к данным через Spring Data JPA.
- **PostgreSQL + Flyway** — реляционное хранилище с версионированными миграциями схемы (`src/main/resources/db/migration`).
- **Redis** — два сценария использования:
  - **Redis Cache (`@Cacheable` / `@CacheEvict`)** — кеширование карточек контента по `id` с автоматической инвалидацией при обновлении или удалении.
  - **Redis Sorted Sets (`ZSET`)** — скользящий подсчёт просмотров и выдача топа популярного контента за последний час.

## Требования к окружению

- **Docker** и **Docker Compose** (достаточно для полного запуска и проверки проекта).
- **JDK 21** (опционально — для локального запуска тестов через Maven Wrapper).

## Быстрый запуск (одной командой)

```bash
docker compose up -d --build
```

Контейнеры `postgres`, `redis` и `app` запустятся с healthcheck-проверками. Приложение автоматически дождётся готовности PostgreSQL и Redis.

## Основные адреса (URL)

| Назначение | URL |
| --- | --- |
| API base URL | http://localhost:8080/api/v1 |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| OpenAPI JSON | http://localhost:8080/v3/api-docs |
| Health Check | http://localhost:8080/actuator/health |

## Остановка

Остановить контейнеры (данные PostgreSQL сохранятся в volume `postgres_data`):

```bash
docker compose down
```

Остановить контейнеры и полностью удалить volume с данными:

```bash
docker compose down -v
```

## Запуск автоматических тестов

> **Примечание:** интеграционные тесты поднимают изолированные контейнеры PostgreSQL 16 и Redis 7 через **Testcontainers**, поэтому перед запуском полного набора тестов убедитесь, что **Docker** запущен.

Windows (PowerShell):

```powershell
.\mvnw.cmd test
```

Linux / macOS:

```bash
./mvnw test
```

Запуск только модульных (unit) тестов без Docker:

```bash
./mvnw test -Dtest="*ServiceTest"
```

## Использование коллекции Postman

1. Откройте Postman и нажмите **Import**.
2. Выберите файл `postman/media-portal-cms.postman_collection.json`.
3. Коллекция уже содержит переменные:
   - `baseUrl` = `http://localhost:8080`
   - `articleId`, `videoId`, `podcastId`, `episodeId` — заполняются автоматически test-скриптами при создании ресурсов.
4. Запускайте запросы по порядку внутри папок **Articles**, **Videos**, **Podcasts & Episodes**, **Popularity & Analytics (Redis)**, **Cleanup (Delete)** и **System & Docs** (или через **Collection Runner**).

## Демонстрационный сценарий (curl)

Ниже приведён пошаговый сценарий для быстрой проверки всех возможностей сервиса. Примеры записаны в синтаксисе `bash`; в Windows PowerShell вместо `curl` используйте `curl.exe`.

### 1. Проверка здоровья сервиса

```bash
curl -i http://localhost:8080/actuator/health
```

### 2. Articles CRUD

Создание статьи:

```bash
curl -i -X POST http://localhost:8080/api/v1/articles \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Spring Boot 3.4 и Java 21",
    "content": "Виртуальные потоки, Records и наблюдаемость.",
    "author": "Иван Петров",
    "publishedAt": "2026-01-15T10:00:00Z"
  }'
```

Получение списка и карточки (подставьте фактический `id`, например `1`):

```bash
curl -i http://localhost:8080/api/v1/articles
curl -i http://localhost:8080/api/v1/articles/1
```

Обновление статьи (удаление выполним в конце сценария после проверки кеша и рейтинга популярности):

```bash
curl -i -X PUT http://localhost:8080/api/v1/articles/1 \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Spring Boot 3.4 и Java 21 (обновлено)",
    "content": "Добавлен раздел про кеширование в Redis.",
    "author": "Иван Петров",
    "publishedAt": "2026-01-15T12:00:00Z"
  }'
```

### 3. Videos CRUD

Создание, чтение и обновление видео:

```bash
curl -i -X POST http://localhost:8080/api/v1/videos \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Введение в Docker Compose",
    "url": "https://cdn.mediaportal.local/videos/docker-compose.mp4",
    "durationSeconds": 720
  }'

curl -i http://localhost:8080/api/v1/videos
curl -i http://localhost:8080/api/v1/videos/1

curl -i -X PUT http://localhost:8080/api/v1/videos/1 \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Введение в Docker Compose (HD)",
    "url": "https://cdn.mediaportal.local/videos/docker-compose-hd.mp4",
    "durationSeconds": 780
  }'
```

### 4. Podcasts & Episodes CRUD

Создание подкаста с первым выпуском:

```bash
curl -i -X POST http://localhost:8080/api/v1/podcasts \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Backend Talks",
    "episodes": [
      {
        "episodeNumber": 1,
        "title": "Выпуск 1: Redis Sorted Sets",
        "audioUrl": "https://cdn.mediaportal.local/audio/ep1.mp3",
        "durationSeconds": 1800
      }
    ]
  }'
```

Получение списка, карточки и обновление подкаста (`id=1`):

```bash
curl -i http://localhost:8080/api/v1/podcasts
curl -i http://localhost:8080/api/v1/podcasts/1

curl -i -X PUT http://localhost:8080/api/v1/podcasts/1 \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Backend Talks (Season 2)",
    "episodes": [
      {
        "episodeNumber": 1,
        "title": "Выпуск 1: Redis Sorted Sets (обновлено)",
        "audioUrl": "https://cdn.mediaportal.local/audio/ep1.mp3",
        "durationSeconds": 1800
      }
    ]
  }'
```

Добавление, обновление и удаление второго выпуска у подкаста `id=1` (на чистой БД после `PUT /api/v1/podcasts/1` новый выпуск получит `id=3`; при необходимости подставьте фактический `id` из ответа `POST`):

```bash
curl -i -X POST http://localhost:8080/api/v1/podcasts/1/episodes \
  -H "Content-Type: application/json" \
  -d '{
    "episodeNumber": 2,
    "title": "Выпуск 2: Flyway миграции",
    "audioUrl": "https://cdn.mediaportal.local/audio/ep2.mp3",
    "durationSeconds": 2100
  }'

curl -i -X PUT http://localhost:8080/api/v1/podcasts/1/episodes/3 \
  -H "Content-Type: application/json" \
  -d '{
    "episodeNumber": 2,
    "title": "Выпуск 2: Flyway миграции (обновлено)",
    "audioUrl": "https://cdn.mediaportal.local/audio/ep2-v2.mp3",
    "durationSeconds": 2150
  }'

curl -i -X DELETE http://localhost:8080/api/v1/podcasts/1/episodes/3
```

### 5. Проверка ошибок валидации (400) и отсутствующего ресурса (404)

Ошибка валидации (`400 Bad Request`):

```bash
curl -i -X POST http://localhost:8080/api/v1/articles \
  -H "Content-Type: application/json" \
  -d '{"title": "", "content": "", "author": ""}'
```

Ресурс не найден (`404 Not Found`):

```bash
curl -i http://localhost:8080/api/v1/articles/999999
```

### 6. Проверка Redis `@Cacheable` и инвалидации кеша

1. Выполните `GET /api/v1/articles/1` — данные загрузятся из PostgreSQL и сохранятся в Redis (`articles::1`):

```bash
curl -i http://localhost:8080/api/v1/articles/1
docker exec mediaportal-redis redis-cli KEYS "*"
```

2. Выполните `PUT /api/v1/articles/1` и снова проверьте ключи в Redis — запись `articles::1` будет инвалидирована (`@CacheEvict`):

```bash
curl -i -X PUT http://localhost:8080/api/v1/articles/1 \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Spring Boot 3.4 и Java 21 (v2)",
    "content": "Проверка инвалидации кеша в Redis.",
    "author": "Иван Петров",
    "publishedAt": "2026-01-15T13:00:00Z"
  }'

docker exec mediaportal-redis redis-cli KEYS "*"
```

### 7. Популярный контент за последний час (Top-10, Redis Sorted Sets)

Сделайте несколько просмотров созданных карточек контента, затем запросите рейтинг:

```bash
curl -s http://localhost:8080/api/v1/articles/1 > /dev/null
curl -s http://localhost:8080/api/v1/videos/1 > /dev/null
curl -s http://localhost:8080/api/v1/videos/1 > /dev/null
curl -s http://localhost:8080/api/v1/podcasts/1 > /dev/null

# Топ-10 популярного контента за последний час
curl -i "http://localhost:8080/api/v1/popular?limit=10"

# Топ-5 статей за последний час
curl -i "http://localhost:8080/api/v1/popular?type=ARTICLE&limit=5"
```

### 8. Удаление созданных ресурсов (DELETE)

После удаления сущностей их кеш очищается, а удалённые материалы исключаются из рейтинга популярности:

```bash
curl -i -X DELETE http://localhost:8080/api/v1/articles/1
curl -i -X DELETE http://localhost:8080/api/v1/videos/1
curl -i -X DELETE http://localhost:8080/api/v1/podcasts/1

# Проверка, что удалённый контент исчез из рейтинга
curl -i "http://localhost:8080/api/v1/popular?limit=10"
```
