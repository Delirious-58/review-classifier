# Проверка проекта

Дата проверки: 07.12.2026. Окружение: macOS Apple Silicon, JDK 17, Apache Maven 3.10.2. После установки JDK студент выполнил `mvn --batch-mode clean verify`; локальные отчёты Surefire прочитаны и сверены.

| Проверка | Статус |
|---|---|
| Excel: 8 листов, ФИО, группа, вариант и строки содержания | Выполнено |
| Excel: стиль, формулы, сохранённый файл и визуальный просмотр | Выполнено |
| Maven pom.xml: синтаксис XML и структура зависимостей | Выполнено |
| OpenAPI: синтаксис YAML, локальные $ref и примеры JSON | Выполнено локально; полный Swagger-валидатор в GitHub Actions подтвердил docs/openapi.yaml is valid |
| Mermaid: три схемы | Синтаксический разбор Mermaid в CI прошёл для всех трёх файлов; все три схемы отображаются в GitHub Preview |
| Python-скрипт нагрузки: синтаксис и справка CLI | Выполнено; HTTP-нагрузка не запускалась |
| Компиляция Java и сборка jar | BUILD SUCCESS, 07.12.2026 12:43:38 по Москве, 27.938 с |
| JUnit- и HTTP-интеграционные тесты | Повторный аудит: 62 теста, 0 failures, 0 errors, 0 skipped |
| Статический анализ javac -Xlint:all -Werror | Сервис: 0 ошибок и предупреждений; исходник: 3 ошибки и 1 предупреждение. См. static-analysis.json. |
| Фиксация зависимостей | 11 JAR-файлов; версии и SHA-256 совпали с dependencies.lock.json |
| Запуск собранного jar | Выполнено на 127.0.0.1:18080; health=200 |
| HTTP-примеры на jar | Критический отзыв: 200/queued; обычный: 200/not_required; некорректный: 400/BAD_REQUEST |
| Нагрузочная проверка p95 и ошибок | 600 запросов, 10 запросов/с, 59.91 с, p95=5.86 мс, 0 ошибок, 0 HTTP 5xx; пройдено |
| Полная передача службе качества ≤15 минут | Внешний consumer отсутствует; не подтверждено |
| Accuracy на реальных данных | Модель и выборка отсутствуют; не измерено |
| GitHub Actions | Java checks #1, commit 1829e38, succeeded за 34 с; Java, OpenAPI и Mermaid прошли |

Проект опубликован: https://github.com/Delirious-58/review-classifier

Подтверждённый удалённый запуск: https://github.com/Delirious-58/review-classifier/actions/runs/47801420358

Коммит проверенной реализации: 1829e38bc547a357d912633c2805a06559f5b116. Логи показывают `docs/openapi.yaml is valid` и `Mermaid syntax valid` для layered-architecture.md, c4-container.md и c4-component.md. Последующие изменения итоговых документов не меняют Java-реализацию.

Сводка повторного аудита: DomainTest — 13, UseCaseTest — 5, ConfigAndArchitectureTest — 4, HttpIntegrationTest — 37, StartupIntegrationTest — 3. Интеграционные тесты включают 100 параллельных HTTP-запросов, контроль целостности файлов, конфиденциальности и отказов адаптеров. Дополнительная проверка собранного JAR подтверждает, что сервис запускается после упаковки библиотек.

Предупреждения Maven Shade о пересекающихся MANIFEST/LICENSE/NOTICE и module-info не остановили сборку. Проверенный запуск JAR подтверждает отсутствие блокирующей ошибки упаковки. Это не является проверкой Java module-path: приложение запускается как обычный classpath/fat jar.

## Итоговый аудит в CI

Полный процесс Java checks #13 для коммита 2b110af завершился успешно за 22 с: сборка и 62 теста, javac lint, 11 зависимостей, OpenAPI и три Mermaid-схемы. [Проверка](https://github.com/Delirious-58/review-classifier/actions/runs/47806306378), [PR #1](https://github.com/Delirious-58/review-classifier/pull/1). Повторная локальная нагрузка после исправлений: 600 запросов, 10 запросов/с, p95 6,75 мс, ошибок 0; docs/load-results-audit.json.
