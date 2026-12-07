# C4: контейнеры

```mermaid
C4Container
  Person(marketer, "Маркетолог", "Контролирует разбор отзывов")
  System_Ext(shop, "Интернет-магазин", "Передаёт текст, оценку и reviewId")
  System_Ext(quality, "Служба качества", "Получатель критических отзывов")
  System_Ext(monitoring, "Мониторинг", "Собирает технические метрики")
  System_Boundary(system, "Review Classifier") {
    Container(api, "API Service", "Java / HTTP / JSON", "Controller, Use Case и Model Adapter")
    ContainerDb(results, "Result Storage", "JSONL на диске", "Метаданные результатов")
    ContainerDb(queue, "Critical Queue", "JSONL на диске", "Учебный канал передачи")
    ContainerDb(logs, "Log Storage", "Файловый JUL log", "UUID, коды и длительность")
  }
  Rel(marketer, shop, "Работает с отзывами", "Интерфейс магазина")
  Rel(shop, api, "Запрос классификации", "HTTP/JSON; HTTPS через внешний proxy")
  Rel(api, results, "Добавляет результат", "Файловый append UTF-8")
  Rel(api, queue, "Добавляет критическое событие", "Файловый append UTF-8")
  Rel(api, logs, "Пишет безопасную диагностику", "java.util.logging")
  Rel(monitoring, api, "Читает /metrics и /health", "HTTP")
  Rel(quality, queue, "Будущая интеграция читает события", "Контракт требует согласования")
```

Use Case и Model Adapter работают внутри одного процесса API Service и поэтому на уровне C4 Container не изображены самостоятельными развёртываемыми контейнерами. Их внутренняя структура показана на Component Diagram. Контейнеры хранения — логические хранилища, физически файлы находятся на том же учебном хосте. Реальный consumer очереди не реализован: его отсутствие не скрывается статусом queued.
