# Training Credit Service

Учебный сервис кредитного скоринга для стажеров: frontend, backend, PostgreSQL, Kafka и stub БКИ.

## Модули

- `frontend-service` - UI на `Spring Boot + Thymeleaf`, личный кабинет клиента
- `backend-service` - REST API, PostgreSQL, Flyway, Kafka consumer/producer
- `credit-history-stub` - эмулятор бюро кредитных историй через Kafka

## Что реализовано

- логин с привязкой пользователя к `customer_uuid`
- личный кабинет клиента (`/home`) без автозагрузки данных при входе
- фильтрация кредитов по продукту, датам и статусу одобрения
- просмотр заявок пользователя без предодобренных (`/applications`)
- просмотр непринятых предодобренных предложений (`/offers`)
- загрузка предодобренных предложений через Kafka (`preapproved-offer`)
- создание заявки на кредит и асинхронное решение через Kafka

## Правило одобрения

- если внешних кредитов `<= 5`, заявка одобряется
- если внешних кредитов `> 5`, заявка отклоняется

## Локальный запуск

### Вариант 1. Полный стенд одной командой

```bash
docker compose up -d --build backend-service credit-history-stub frontend-service
```

После старта будут доступны:
- frontend: `http://localhost:8080`
- backend: `http://localhost:8081`
- stub БКИ: `http://localhost:8082`
- PostgreSQL: `localhost:29093`
- Kafka: `localhost:29092`

В этом режиме все Java-сервисы запускаются в контейнерах.
Сборка образов идет через единый корневой `Dockerfile` с несколькими `target`-стадиями для каждого сервиса.
Kafka поднимается на официальном образе `apache/kafka` в single-node `KRaft` режиме.
При первом `docker compose up --build` Docker также скачивает Maven-зависимости; если сеть нестабильна, повторный запуск обычно использует кеш и проходит стабильнее.

`docker compose restart` не пересобирает Java-код. После изменений в коде запускай сервисы с `--build`.

### Вариант 1a. Полный стенд с нагрузочным профилем

Для нагрузочного тестирования есть отдельный override-файл `docker-compose.loadtest.yml`.
Он фиксирует CPU / RAM для контейнеров и heap для Java-сервисов:

- `frontend-service`: `0.128 CPU`, `128 MB`
- `backend-service`: `0.256 CPU`, `256 MB`, `-Xms128m -Xmx128m`
- `credit-history-stub`: `0.256 CPU`, `256 MB`, `-Xms128m -Xmx128m`
- `postgres`: `0.256 CPU`, `256 MB`
- `kafka`: `0.256 CPU`, `256 MB`

Запуск:

```bash
docker compose -f docker-compose.yml -f docker-compose.loadtest.yml up -d --build
```

Остановка:

```bash
docker compose -f docker-compose.yml -f docker-compose.loadtest.yml down
```

Проверка фактического потребления ресурсов:

```bash
docker stats
```

Если нужен полностью чистый прогон с пустым volume PostgreSQL:

```bash
docker compose -f docker-compose.yml -f docker-compose.loadtest.yml down -v
docker compose -f docker-compose.yml -f docker-compose.loadtest.yml up -d --build
```

Если код не менялся и нужна только перезагрузка контейнеров без пересборки:

```bash
docker compose -f docker-compose.yml -f docker-compose.loadtest.yml up -d
```

### Вариант 2. Инфраструктура в Docker, Java-сервисы локально

Если хочешь запускать `Spring Boot` приложения из IDE, можно поднять только инфраструктуру:

```bash
docker compose up -d postgres kafka
```

Это поднимет:
- `PostgreSQL` на `localhost:29093`
- `Kafka` на `localhost:29092`

### 1. Запустить backend

```bash
mvn -pl backend-service spring-boot:run
```

Backend стартует на `http://localhost:8081`.

### 2. Запустить stub БКИ

```bash
mvn -pl credit-history-stub spring-boot:run
```

Stub стартует на `http://localhost:8082`.

### 3. Запустить frontend

```bash
mvn -pl frontend-service spring-boot:run
```

Frontend стартует на `http://localhost:8080`.

### Вариант 3. Самодостаточный локальный Kubernetes

Есть отдельный учебный Kubernetes-сценарий в `k8s-local/`.

В этом варианте весь стенд запускается внутри локального Kubernetes:
- `PostgreSQL`
- `Kafka`
- `backend-service`
- `credit-history-stub`
- `frontend-service`
- `Headlamp UI` для управления pod-ами, deployment-ами, логами и масштабированием

`docker-compose.yml` остается отдельным Docker-only способом запуска и не нужен для Kubernetes-сценария.

См. инструкцию:

```text
k8s-local/README.md
```

## Тестовые логины

- `ivanov / ivan123`
- `petrova / petrova123`
- `sidorov / sidorov123`

## Тестовые клиенты

После запуска миграций в базе будут созданы клиенты. Предодобренные предложения можно загрузить отдельно через Kafka.

Примеры `customer_uuid`:
- `11111111-1111-1111-1111-111111111111`
- `22222222-2222-2222-2222-222222222222`
- `33333333-3333-3333-3333-333333333333`

## Сборка и тесты

```bash
mvn -pl backend-service,credit-history-stub,frontend-service -am package -DskipTests
```

Тесты:

```bash
mvn test
```

## Кредитная история (credithistory)

Таблица `credithistory` заполняется автоматически через Kafka:

1. При создании заявки backend создает `application` со статусом `PENDING_BKI`.
2. Backend всегда отправляет запрос в Kafka (`credit-history-request`), кэш из БД не используется.
3. `credit-history-stub` детерминированно генерирует внешние кредиты на основе `seed`, `client_id` и варианта истории.
4. Заглушка публикует ответ в Kafka (`credit-history-response`).
5. Backend получает ответ, перезаписывает историю клиента в `credithistory` по `customer_uuid` и принимает решение по заявке.

Параметры заглушки:

- `APP_CREDIT_HISTORY_SEED` — seed для воспроизводимой генерации

Особенности генерации:

- `credit-history-stub` не хранит состояние и не использует `Random`
- для одного `client_id` и `seed` обычный список кредитов повторяется между запросами
- около 30% клиентов получают пустую кредитную историю
- остальные получают от 1 до 10 внешних кредитов, отсортированных по `credit_open_date` DESC
- если фактическая секунда запроса равна `1`, заглушка переключается на альтернативный deterministic-вариант и возвращает другой список кредитов для того же клиента

## Предодобренные предложения через Kafka

Маркетинговые предложения загружаются в систему **через Kafka**, как показано на архитектурной схеме. Backend слушает топик `preapproved-offer` и сохраняет сообщения в таблицу `preapp`.

Формат JSON-сообщения:

```json
{
  "preapprovedOfferUuid": "aaaaaaa9-aaaa-aaaa-aaaa-aaaaaaaaaaa9",
  "customerUuid": "11111111-1111-1111-1111-111111111111",
  "creditAmount": 300000.00,
  "paymentAmount": 25000.00,
  "creditTerm": 12
}
```

Поле `preapprovedOfferUuid` можно не передавать — backend сгенерирует UUID сам.

Пример нагрузочного скрипта:

```bash
python scripts/publish_preapproved_offers.py --via-docker --count 20
```

Для одного клиента:

```bash
python scripts/publish_preapproved_offers.py --via-docker --count 5 --customer-uuid 22222222-2222-2222-2222-222222222222
```

После публикации предложения появятся в UI на странице `/offers` у соответствующего клиента.
