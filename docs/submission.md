# Сдача проекта

GitHub-пользователь студента: **Delirious-58**. Репозиторий: `review-classifier`.

Публичный репозиторий создан: https://github.com/Delirious-58/review-classifier

## Порядок

1. Выполнить локальную проверку из README и исправить выявленные ошибки.
2. Использовать публичный репозиторий `review-classifier` в аккаунте Delirious-58. Он доступен преподавателю по ссылке.
3. Загрузить содержимое корня проекта, включая `.github/workflows/ci.yml`, docs, config, original, src, scripts, pom.xml, README.md и .gitignore. Файлы data и target не загружать.
4. В GitHub открыть Actions и дождаться результата Java checks: Java-тесты, полная валидация OpenAPI и проверка Mermaid. Если ошибка — открыть лог, исправить причину и повторить запуск.
5. Проверить, что Excel скачивается, диаграммы открываются, исходники и тесты доступны. В форму сдачи вставить реальную ссылку на созданный репозиторий.

При отправке через git после создания **пустого** репозитория выполнить в корне проекта:

```bash
git init
git add .
git commit -m "Complete software engineering coursework"
git branch -M main
git remote add origin https://github.com/Delirious-58/review-classifier.git
git push -u origin main
```

Эти команды требуют установленного git и авторизации в GitHub; пароль и токены не нужно отправлять в чат. Если репозиторий уже существует и не пуст, не применять force push: сначала согласовать его содержимое и имя.
