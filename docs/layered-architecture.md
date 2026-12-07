# ПР-3. Слои и направление зависимостей

```mermaid
flowchart LR
  subgraph Inbound["Входной адаптер"]
    H["ReviewHandler: HTTP / JSON"]
  end
  subgraph App["Application"]
    U["ClassifyReview"]
  end
  subgraph Core["Domain и порты"]
    R["Review и ClassificationRecord"]
    P["Model / Store / Queue / Audit / Metrics"]
  end
  subgraph Outbound["Выходные адаптеры"]
    A["DictionaryModel / JsonlFileSink / SafeAuditLog / Counters"]
  end
  H -->|"валидированный Review"| U
  U --> R
  U -->|"вызывает интерфейсы"| P
  A -.->|"реализует"| P
```

HTTP-контроллер зависит от Application и Domain. Application зависит только от Domain и портов. Реализации портов подключает Infrastructure в `Main`; ядро не импортирует Jackson, HTTP и файловые API.

| Проблема прототипа | Изменение |
|---|---|
| P-01: абсолютные пути | AppConfig читает конфигурацию и переменные окружения. |
| P-02: смешение обязанностей | HTTP, сценарий, модель, файлы и диагностика разделены. |
| P-03: утечка текста | SafeAuditLog принимает только UUID и безопасные коды. |
| P-04: ошибки ресурсов | try-with-resources и InfrastructureException в адаптерах. |
| P-05, P-06: нет API и бизнес-правила | Контроллер валидирует JSON, use case определяет critical и вызывает очередь. |
| P-07, P-09: слабая и отсутствующая модель | Детерминированный демонстрационный словарь за заменяемым портом. |
| P-08: конкурирующая запись | Синхронизированный append внутри файлового адаптера. |
