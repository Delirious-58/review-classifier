# Классификатор отзывов

Основы программной инженерии, вариант 1. Замковой Григорий Ильич, B25-MFAI01, g.zamkovoi@innopolis.university.

Сервис получает ID, текст отзыва и оценку 1–5. Считает тональность по словарю весов. Отзывы с оценкой 1–2 помечает как критические и записывает в отдельную очередь, даже если текст определён как положительный.

## Сборка и запуск

Нужны JDK 17+ с javac и Maven 3.9+. Команды выполняются из корня проекта:

```bash
mvn --batch-mode clean verify
java -jar target/review-classifier-1.0.0.jar
```

Готовый JAR также находится в dist. Его запуск: `java -jar dist/review-classifier-1.0.0.jar`. Каталог config должен оставаться доступен из рабочего каталога. Контрольная сумма — dist/SHA256SUMS.

Во втором терминале:

```bash
curl -i http://127.0.0.1:8080/health
curl -i http://127.0.0.1:8080/api/v1/reviews/classify \
  -H 'Content-Type: application/json' \
  -d '{"reviewId":"r1","text":"Товар ужасный, сломался через день!","rating":1}'
```

Ответ содержит reviewId, sentiment, critical, routingStatus и requestId. Для примера выше: negative, true, queued. UUID запроса генерируется сервером. Для обычного отзыва routingStatus=not_required.

## API

| Endpoint | Назначение |
|---|---|
| POST /api/v1/reviews/classify | Анализ отзыва |
| GET /health | Проверка, что процесс отвечает |
| GET /metrics | Счётчики обработок, ошибок и длительности |

Поля reviewId, text и rating обязательны. Исходная длина reviewId — 1–100, text — 1–5000 единиц UTF-16 Java. После trim строки должны быть непустыми. rating — целое 1–5; строки, дробные значения, неизвестные и повторяющиеся JSON-поля отвергаются.

Ошибки: 400 — неверные поля/JSON, 404 — неизвестный путь, 405 — метод, 413 — размер тела, 415 — Content-Type, 500 — ошибка обработки или хранения. Формат ошибки: code, message, requestId. Полный контракт — [OpenAPI](docs/openapi.yaml).

## Настройки и данные

По умолчанию используется config/application.properties. Другой файл можно выбрать через APP_CONFIG. Переменные окружения имеют приоритет. Относительные пути считаются от рабочего каталога.

| Параметр | Переменная | Значение по умолчанию |
|---|---|---|
| host | APP_HOST | 127.0.0.1 |
| port | APP_PORT | 8080 |
| threads | APP_THREADS | 4 |
| max.id | MAX_ID_LENGTH | 100 |
| max.text | MAX_TEXT_LENGTH | 5000 |
| max.body | MAX_BODY_BYTES | 65536 байт |
| model | MODEL_PATH | config/demo-model.properties |
| threshold | MODEL_THRESHOLD | 0 |
| results | RESULTS_PATH | data/results.jsonl |
| queue | QUEUE_PATH | data/critical-reviews.jsonl |
| log | LOG_PATH | data/service.log |

Результаты и очередь содержат только reviewId, sentiment, critical и requestId. Полный отзыв остаётся в магазине, где его можно найти по ID. В технических логах нет текста и reviewId. Запись — синхронизированный append внутри одного процесса. Каталог data исключён из git. По умолчанию сервер доступен только на loopback.

## Проверки

`mvn clean verify` запускает **62 теста**: доменные правила, сценарий, HTTP, файлы и ошибки старта отдельного Java-процесса. Результат локального аудита: 0 failures, 0 errors, 0 skipped.

```bash
python3 scripts/static_analysis.py
python3 scripts/check_dependencies.py
python3 scripts/load_test.py --rate 10 --seconds 60
```

Первые две команды выполняются после сборки; нагрузочный тест — при работающем сервере. javac -Xlint:all -Werror: 0 ошибок и предупреждений у сервиса. dependencies.lock.json фиксирует версии и SHA-256 11 JAR-файлов тестового classpath.

Первый нагрузочный прогон: 600 запросов, 10 запросов/с, p95=5.86 мс, 0 ошибок на macOS Apple Silicon с JDK 17.0.21.1. Отчёт и дата находятся в docs/load-results.json. Это результат для указанного окружения, не предел производительности.

[GitHub Actions](https://github.com/Delirious-58/review-classifier/actions) проверяет Java, lint, зависимости, OpenAPI и Mermaid. Подробности: [стратегия тестов](docs/test-strategy.md), [отчёт проверок](docs/verification.md), [воспроизводимость](docs/reproducibility.md).

## Задания и устройство

| Этап | Файлы |
|---|---|
| Анализ | docs/01_project_analysis.xlsx, original/ReviewClassifier.java |
| Требования | docs/02_requirements.md |
| Архитектура | docs/layered-architecture.md, c4-container.md, c4-component.md, openapi.yaml, rationale.md, adr/ |
| Реализация | src/main/java, config, pom.xml |
| Тесты | src/test/java, docs/test-strategy.md, отчёты |
| Процесс и выпуск | CONTRIBUTING.md, CHANGELOG.md, docs/code-review.md |

Domain — сущности и порты; Application — ClassifyReview; входной адаптер — ReviewServer и JsonCodec; выходные — DictionaryModel, JsonlFileSink, SafeAuditLog и Counters; Infrastructure — AppConfig и Main. [Сопоставление с условиями и РПД](docs/instruction-checklist.md).

## Ограничения

Модель sentiment_v1.bin и размеченная выборка не приложены к заданию. Поставляется демонстрационный словарь; 89% точности для него не заявляются. Неизвестный текст при нулевом пороге считается negative, контекст и отрицания полноценно не обрабатываются.

queued подтверждает запись в локальную очередь. Настоящий получатель и бизнес-SLA 15 минут требуют внешней интеграции. Результат и событие пишутся последовательно без транзакции; при частичном сбое возможны сохранённый результат и HTTP 500, при повторе — дубликат. Outbox и идемпотентность оставлены в backlog. Для внешнего развёртывания нужны отдельные HTTPS и аутентификация.
