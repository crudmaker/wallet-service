# Wallet Service

Простой REST-сервис для управления балансом электронных кошельков. Поддерживает операции пополнения и списания, обеспечивает идемпотентность запросов и решает проблемы конкурентного доступа к данным.

## Технологический стек

* **Java 17**
* **Spring Boot 3**
* **PostgreSQL**
* **Gradle**
* **Docker / Docker Compose**
* **Testcontainers** для интеграционных тестов

## Быстрый старт

### Prerequisites

Для запуска проекта необходим установленный **Docker** и **Docker Compose**.

### Конфигурация

Все настраиваемые параметры вынесены в `.env` файл.

1.  Создайте файл `.env` в корне проекта, скопировав пример:
    ```bash
    cp env.example .env
    ```
2.  При необходимости измените значения в `.env`.

**`env.example`:**

```dotenv
# Настройки базы данных PostgreSQL
POSTGRES_DB=wallet
POSTGRES_USER=user
POSTGRES_PASSWORD=password

# Учетные данные, используемые приложением для подключения к БД
APP_DB_USER=user
APP_DB_PASS=password
```

### Запуск и остановка

1.  **Сборка и запуск** всех сервисов в фоновом режиме:
    ```bash
    docker compose up --build -d
    ```
2.  **Просмотр логов** приложения:
    ```bash
    docker compose logs -f app
    ```
3.  **Остановка и удаление** контейнеров:
    ```bash
    docker compose down
    ```

### Запуск тестов

Для запуска интеграционных тестов убедитесь, что ваш Docker-демон запущен.

```bash
./gradlew test
```

-----

## API Эндпоинты

### 1\. Получение информации о кошельке

Получает текущий баланс и метаданные кошелька.

* **Метод:** `GET`
* **Путь:** `/api/v1/wallets/{walletId}`

**Пример запроса `curl`:**

```bash
curl -X GET http://localhost:8080/api/v1/wallets/73f7639e-235e-4194-8178-98586c58e7ab
```

**Успешный ответ (200 OK):**

```json
{
    "walletId": "73f7639e-235e-4194-8178-98586c58e7ab",
    "balance": 1000.00
}
```

**Ответ, если кошелек не найден (404 Not Found):**

```json
{
    "message": "Wallet not found with id: 73f7639e-235e-4194-8178-98586c58e7ab"
}
```

-----

### 2\. Выполнение операции

Выполняет пополнение (`DEPOSIT`) или списание (`WITHDRAW`) средств. Запрос должен быть идемпотентным.

* **Метод:** `POST`
* **Путь:** `/api/v1/wallet`
* **Заголовок (обязателен):** `Idempotency-Key: <уникальный-uuid>`

**Тело запроса:**

```json
{
    "walletId": "73f7639e-235e-4194-8178-98586c58e7ab",
    "operationType": "DEPOSIT",
    "amount": 500.50
}
```

**Пример запроса `curl`:**

```bash
curl -X POST http://localhost:8080/api/v1/wallet \
-H "Content-Type: application/json" \
-H "Idempotency-Key: 123e4567-e89b-12d3-a456-426614174000" \
-d '{
    "walletId": "73f7639e-235e-4194-8178-98586c58e7ab",
    "operationType": "DEPOSIT",
    "amount": 500.50
}'
```

**Успешный ответ (200 OK):**

```json
{
    "walletId": "73f7639e-235e-4194-8178-98586c58e7ab",
    "balance": 1500.50
}
```

**Возможные ошибки:**

* `400 Bad Request`: Некорректное тело запроса, нехватка средств и т.д.
* `404 Not Found`: Указанный `walletId` не существует.
* `409 Conflict`: Повторный запрос с уже использованным `Idempotency-Key`.