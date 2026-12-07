# Стратегия тестирования

## Границы

- Unit: валидация Review, словарная сумма и порог, определение critical, порядок вызовов портов и ошибки сценария. HTTP и диск заменены тестовыми реализациями.
- Integration: настоящий локальный HttpServer, Jackson и временные JSONL-файлы. Дополнительно отдельные Java-процессы проверяют отказ Main при ошибках окружения.
- Контракт: статусы HTTP, поля JSON и типы проверяются интеграционными тестами; сама OpenAPI-спецификация проверяется полным валидатором в CI.
- Нагрузка: собранный JAR, прогрев и 600 запросов при 10 запросах/с. Это отдельная проверка, она не увеличивает число JUnit-тестов.

Критические сценарии: оценка 1–2 не теряется из-за тональности; ошибка хранилища не выдаётся за успех; параллельная запись не смешивает строки; персональные данные не попадают в технический лог. Затем проверяются ошибки JSON, границы длины, служебные endpoint’ы и запуск.

## Трассировка требований на тесты

| Требование | Автоматическая проверка |
|---|---|
| FR-01 | HttpIntegrationTest.criticalRequestPersistsMetadataBeforeSuccessWithoutCopyingText; ordinaryReviewDoesNotCreateCriticalEvent |
| FR-02 | HttpIntegrationTest.invalidRequestsDoNotWriteData |
| FR-03 | DomainTest.trimmingAndExactLengthBoundaries; HttpIntegrationTest.exactFieldLimitsAndOverLimitAreHandled |
| FR-04 | DomainTest.dictionaryHasExplicitNormalizationAndZeroPolicy; modelCopiesWeightsAndUsesConfiguredThreshold |
| FR-05 | DomainTest.criticalityDependsOnRating; UseCaseTest.positiveTextWithLowRatingStillQueuesAfterStorage |
| FR-06 | HttpIntegrationTest.criticalRequestPersistsMetadataBeforeSuccessWithoutCopyingText |
| FR-07 | UseCaseTest.negativeHighRatingDoesNotQueue; queueFailureIsPropagatedAndNotReportedAsSuccess |
| FR-08 | HttpIntegrationTest.storageFailureReturnsSafe500ThenServerRecovers; modelFailureReturnsSafe500WithoutWritingAndThenRecovers |
| FR-09 | HttpIntegrationTest.healthAndMetricsReportProcessing; monitoringEndpointsRejectPost |
| FR-10 | HttpIntegrationTest.protocolErrorsAreDistinct |
| NFR-01 | HttpIntegrationTest.parallelRequestsKeepEveryRecordWholeAndUnique |
| NFR-02 | HttpIntegrationTest.criticalRequestPersistsMetadataBeforeSuccessWithoutCopyingText |
| NFR-03 | ConfigAndArchitectureTest.environmentOverridesConfigurationAndRejectsBadValues |
| NFR-04 | ConfigAndArchitectureTest.coreDoesNotImportHttpJsonOrFilesystemAdapters; UseCaseTest |
| NFR-05 | StartupIntegrationTest; ConfigAndArchitectureTest.fileAdapterAppendsAndSurfacesWriteFailure |
| NFR-06 | scripts/load_test.py и docs/load-results.json |
| NFR-07 | Требуются внешняя модель и размеченная выборка. Не измерено. |
| NFR-08 | Запись события проверена; полный SLA требует реального получателя. Не подтверждён. |

## Метрика и ограничения

Для всех 10 функциональных требований указана хотя бы одна автоматическая проверка: покрытие требований 10/10. Это не процент покрытия строк или ветвей. JaCoCo не подключён, поэтому числовой процент line coverage не приводится.

Даже 100% покрытия требований по этой таблице не доказывает отсутствие дефектов во всех входных сочетаниях. Тесты словаря не измеряют точность на реальных отзывах. Нагрузка на одном Mac не доказывает работу под произвольной пиковой нагрузкой. Файловые тесты не проверяют сохранность при отключении питания и доставку внешнему получателю.

## Воспроизведение

`mvn clean verify` запускает 62 JUnit-проверки. Для каждой создаются отдельные временные каталоги и сервер на свободном порте; тесты не используют настоящие клиентские данные. Сбой воспроизводится тестовым портом или специально подготовленным неверным путём. Результаты Maven находятся в target/surefire-reports, краткая сводка — в docs/test-results.json.
