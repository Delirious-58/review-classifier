# C4: компоненты API Service

```mermaid
C4Component
  Container_Ext(client, "Клиент магазина", "HTTP/JSON", "Отправляет отзывы")
  Container_Boundary(api, "API Service") {
    Component(controller, "ReviewServer.handle", "Входной адаптер", "JSON, валидация, ошибки HTTP")
    Component(usecase, "ClassifyReview", "Application", "Оркестрирует обработку")
    Component(model, "DictionaryModel", "Model port", "Неизменяемые веса, одна загрузка")
    Component(store, "JsonlFileSink: results", "ResultStore port", "Метаданные результатов")
    Component(queue, "JsonlFileSink: critical", "CriticalReviewQueue port", "Критические события")
    Component(audit, "SafeAuditLog", "Audit port", "Безопасная диагностика")
    Component(metrics, "Counters", "Metrics port", "Счётчики и время")
  }
  Rel(client, controller, "1. POST", "HTTP/JSON")
  Rel(controller, usecase, "2. execute(validated Review, UUID)", "Java call")
  Rel(usecase, model, "3. predict(text)", "Ports.Model")
  Rel(usecase, store, "4. save(record)", "Ports.ResultStore")
  Rel(usecase, queue, "5. enqueue(record), если critical", "Ports.CriticalReviewQueue")
  Rel(usecase, metrics, "6. record(success, duration)", "Ports.Metrics")
  Rel(usecase, audit, "7. record(UUID, code, duration)", "Ports.Audit")
```

До шага 2 контроллер проверяет размер тела, Content-Type, синтаксис и типы JSON, обязательные поля и ограничения длины. Ошибки 400 не вызывают сценарий. Счётчики бизнес-обработки считают вызовы сценария; отклонённые на HTTP-границе запросы отражаются отдельным безопасным логом, а не подменяют число классификаций.

Шаги 4 и 5 выполняются последовательно. Только после их успеха контроллер формирует 200 с queued/not_required. При сбое шага 5 результат шага 4 может остаться на диске; это известный компромисс без транзакционного outbox. Исходный текст не передаётся логгеру и файловым портам.
