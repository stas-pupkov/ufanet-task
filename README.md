# ufanet-task

Сервис управления подписками (Basic / PRO) и кэш-сервис информации о пользователе.
Оба сервиса реализованы в одном Spring Boot приложении, разделены пакетами и общаются
между собой исключительно через события в RabbitMQ.

## Стек

- Java 21, Spring Boot 3.5
- PostgreSQL 16 + Flyway — хранилище сервиса подписок
- Redis 7 — хранилище кэш-сервиса
- RabbitMQ 3 — шина событий между сервисами
- Resilience4j — circuit breaker на случай недоступности Redis
- Springdoc OpenAPI, Spring Boot Actuator
- JUnit 5, Mockito, Testcontainers, Awaitility

## Архитектура

```mermaid
flowchart LR
    Client -->|"POST /users/{id}/subscriptions"| SubApi[SubscriptionController]
    SubApi --> SubSvc[SubscriptionService]
    SubSvc --> DB[("PostgreSQL: subscriptions, invoices, outbox_messages")]
    Job["BillingJob (@Scheduled)"] --> Issuer[InvoiceIssuer]
    Issuer --> DB
    Relay["OutboxRelay (@Scheduled)"] -->|"неотправленные записи"| DB
    Relay -->|"publisher confirms"| MQ["RabbitMQ: exchange subscriptions.events"]
    MQ --> Listener[SubscriptionEventListener]
    Listener --> Redis[("Redis: проекция профиля пользователя")]
    Client2[Client] -->|"GET /users/{id}"| CacheApi[UserProfileController]
    CacheApi --> Redis
```

Код разделён на три пакета верхнего уровня:

- `ru.ufanet.task.subscription` — сервис управления подписками (PostgreSQL, RabbitMQ-продюсер);
- `ru.ufanet.task.cache` — кэш-сервис профиля пользователя (Redis, RabbitMQ-консьюмер);
- `ru.ufanet.task.common` — единственная точка связи между ними: контракт событий
  (`common.event`), общая топология обменника RabbitMQ (`common.messaging`), общий словарь
  предметной области (`common.domain`) и общая инфраструктура (обработка ошибок, конфигурация).

Прямых вызовов между `subscription` и `cache` нет и не предполагается — только события.

## Ключевые решения

**Инвариант "одна активная подписка на пользователя" защищён на уровне БД.**
Частичный уникальный индекс `ux_subscriptions_active_user` (миграция
[V1](src/main/resources/db/migration/V1__create_subscriptions_table.sql)) гарантирует его
даже при гонке двух параллельных запросов активации. Сервис делает быструю
предварительную проверку и ловит `DataIntegrityViolationException`, переводя её в
понятный клиенту `409 Conflict` — см. `SubscriptionService.persistNewSubscription`.

**Недоступность брокера сообщений закрыта transactional outbox.**
Счёт и запись в `outbox_messages` пишутся в одной транзакции с бизнес-данными
(`InvoiceIssuer`, `SubscriptionService`), поэтому событие не может потеряться. Отдельный
`OutboxRelay` публикует накопленные сообщения с подтверждением доставки
(`publisher-confirm-type: simple` + `waitForConfirms`) и экспоненциальным backoff при
ошибке. Весь батч обрабатывается в одной транзакции — это нужно, чтобы блокировка
`SELECT ... SKIP LOCKED` удерживалась на всё время публикации батча, иначе другой
инстанс relay мог бы забрать те же строки. Подробности — в Javadoc `OutboxRelay`.

**Ежемесячный биллинг привязан к "якорному" дню месяца, а не к дате предыдущего счёта.**
Иначе после февраля дата счёта необратимо съехала бы на 28-е число. `BillingCalendar`
восстанавливает якорь, как только в месяце снова достаточно дней: подписка, активированная
31 января, выставляет счета 31.01 → 28(29).02 → 31.03. `InvoiceIssuer.issueDueInvoices`
используется и при активации (первый счёт появляется сразу), и из `BillingJob` — благодаря
этому "догоняющая" выдача пропущенных счетов после простоя работает без отдельной ветки
логики. `BillingJob` вычерпывает бэклог батчами за один запуск, а не ограничивается одним
батчем в сутки.

**Планировщики безопасны при нескольких инстансах приложения.**
Выборка due-подписок (`SubscriptionRepository.findDueForBilling`) и due-сообщений outbox
(`OutboxRepository.findBatchForDispatch`) используют `PESSIMISTIC_WRITE` с
`SKIP LOCKED` — каждый инстанс забирает свой батч, не блокируясь на чужом.

**Недоступность Redis обслуживает один circuit breaker на чтение и на запись.**
На чтении (`UserProfileService.getUserProfile`) разомкнутый контур даёт быстрый отказ —
клиент получает `503` с заголовком `Retry-After`, не дожидаясь таймаута соединения.
На записи `RedisCircuitBreakerListenerCoordinator` останавливает RabbitMQ-консьюмер
кэш-сервиса при переходе контура в `OPEN`: сообщения остаются в durable-очереди нетронутыми
вместо того, чтобы уходить в dead-letter после исчерпания retry. `RedisHealthProbe`
периодически пингует Redis через тот же контур — без этого он мог бы застрять в
`HALF_OPEN`, если реальных запросов от пользователей долго не было.

**Все операции проекции в Redis идемпотентны.**
`HSET`/`HDEL`/`ZADD` — операции с перезаписью, поэтому повторная доставка одного и того же
события (например, redelivery после сбоя) не искажает состояние. Отдельная таблица
дедупликации не нужна.

## Схема БД

- **subscriptions** — `id`, `user_id`, `type`, `status`, `activation_date`, `billing_day`
  (якорный день месяца), `next_invoice_date`, `cancelled_at`. Частичный уникальный индекс на
  `user_id WHERE status = 'ACTIVE'`.
- **invoices** — `id`, `subscription_id`, `user_id`, `issued_at`, `amount`,
  `subscription_type`, `subscription_activation_date`. `UNIQUE (subscription_id, issued_at)`
  как страховка от повторного выставления счёта за одну и ту же дату.
- **outbox_messages** — `id`, `aggregate_type`, `aggregate_id`, `event_type`, `payload`
  (jsonb), `published_at`, `attempts`, `next_attempt_at`, `last_error`.

Redis (кэш-сервис):

- `user:{id}:subscriptions` — hash, поле = тип подписки, значение = JSON активной подписки;
- `user:{id}:invoices:index` — zset, member = id счёта, score = дата выставления;
- `user:{id}:invoices:data` — hash, поле = id счёта, значение = JSON счёта.

## Запуск

```bash
docker compose up -d
./gradlew bootRun
```

Приложение поднимется на `http://localhost:8080`. Swagger UI — `/swagger-ui.html`,
здоровье — `/actuator/health`.

По умолчанию сервис подключается к PostgreSQL/RabbitMQ/Redis из `docker-compose.yml` на
`localhost`; для другого окружения переопределите переменные окружения
`SPRING_DATASOURCE_URL`, `SPRING_RABBITMQ_HOST`, `SPRING_DATA_REDIS_HOST` и т. п.
(см. [application.yml](src/main/resources/application.yml)).

## API

Активировать подписку:

```bash
curl -i -X POST http://localhost:8080/api/v1/users/42/subscriptions \
  -H "Content-Type: application/json" \
  -d '{"type": "BASIC", "activationDate": "2026-08-08"}'
```

Деактивировать подписку:

```bash
curl -i -X DELETE http://localhost:8080/api/v1/users/42/subscriptions/BASIC
```

Профиль пользователя с пагинацией счетов:

```bash
curl -s "http://localhost:8080/api/v1/users/42?page=0&size=20" | jq
```

Ошибки возвращаются в формате `ProblemDetail` (RFC 7807): `400` — валидация, `404` — нет
активной подписки, `409` — у пользователя уже есть активная подписка, `503` — кэш-сервис
временно недоступен (с заголовком `Retry-After`).

## Тесты

```bash
./gradlew test
```

Юнит-тесты (JUnit 5 + Mockito) не требуют внешних зависимостей. Интеграционные тесты
(`*IT`) поднимают PostgreSQL, RabbitMQ и Redis через Testcontainers и требуют локально
запущенный Docker.

Интеграционные сценарии:

- сквозная активация/деактивация подписки, включая проверку выставления первого счёта;
- конкурентная активация одной и той же подписки двумя запросами — успевает только один;
- доставка событий до кэш-сервиса и проекция в Redis, включая пагинацию счетов;
- недоступность Redis — `503` с `Retry-After`, остановка и последующее восстановление
  RabbitMQ-консьюмера кэш-сервиса (эмулируется через `docker pause`/`unpause` контейнера,
  чтобы не терять сетевой адрес контейнера, как это было бы при `stop`/`start`).
