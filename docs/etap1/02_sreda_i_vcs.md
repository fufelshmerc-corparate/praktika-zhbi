# 2. Освоение среды разработки и системы контроля версий

## 2.1. Состав инструментов

| Назначение | Инструмент | Версия (рекомендуемая) | Лицензия (проверено 23.11.2026) |
|---|---|---|---|
| Язык процедурной реализации | Python (CPython) | 3.12 / 3.13 | PSF License Agreement (Python Software Foundation License Version 2), совместима с GPL, OSI-одобрена |
| IDE для Python | PyCharm (бесплатный режим) или VS Code + расширение Python | PyCharm 2025.x; VS Code 1.9x | PyCharm начиная с 2025.1 поставляется единым дистрибутивом, базовые функции бесплатны; исходный код платформы IntelliJ — Apache 2.0. VS Code: исходники (Code-OSS) — MIT, сборка Microsoft — собственная лицензия Microsoft (бесплатно) |
| Язык ООП-реализации | Java SE (OpenJDK: Eclipse Temurin / BellSoft Liberica / Axiom JDK) | 17 LTS или 21 LTS (25 LTS — актуальная) | OpenJDK — GNU GPL v2 с Classpath Exception (позволяет использовать в программах с любой лицензией) |
| IDE для Java | IntelliJ IDEA | 2025.3+ | с версии 2025.3 Community Edition больше не выпускается отдельно: единый дистрибутив IntelliJ IDEA, бесплатный для коммерческого и некоммерческого использования без подписки (функции Ultimate — по подписке); открытый исходный код (intellij-community) — Apache License 2.0, JetBrains публикует OSS-сборки на GitHub |
| Сборка Java | Apache Maven | 3.9.x | Apache License 2.0 |
| Тестирование | pytest / JUnit 5 | 8.x / 5.10+ | MIT / Eclipse Public License 2.0 |
| СУБД | PostgreSQL | 16 (поддержка до 09.11.2028) | PostgreSQL License (разрешительная, аналог BSD/MIT) |
| Клиент БД, ER-диаграммы | DBeaver Community Edition | 25.x | Apache License 2.0 |
| Система контроля версий | Git | 2.4x | GNU GPL v2 |
| Хостинг репозитория | GitHub или GitVerse (российская платформа СберТеха) | — | облачные сервисы по пользовательскому соглашению (не ПО с открытой лицензией) |
| Моделирование BPMN | draw.io (diagrams.net) / Camunda Modeler | — | Apache 2.0 / MIT (Camunda Modeler) |

Вывод по лицензиям: все инструменты либо свободные (GPL, Apache, MIT, PSF, PostgreSQL License), либо бесплатные проприетарные сборки (PyCharm, IntelliJ IDEA в новой модели распространения, VS Code от Microsoft). Для учебного и коммерческого применения ограничений нет; при распространении собственного кода достаточно сохранять уведомления об авторских правах сторонних библиотек. Учебный проект лицензирован по MIT.

## 2.2. Установка и проверка окружения (кратко)

Python:
```bash
python3 --version              # 3.12+
python3 -m venv .venv && . .venv/bin/activate
pip install -r python/requirements.txt   # pytest, psycopg 3
pytest -q
```
В PyCharm: File → Open → папка `python/`, Settings → Project → Python Interpreter → выбрать `.venv`; пометить `src` как Sources Root, `tests` как Test Sources Root. Стиль — PEP 8, проверка `flake8`/`ruff` (по желанию), форматирование `black`.

Java:
```bash
java -version && mvn -version  # JDK 17+
cd java && mvn test
```
В IntelliJ IDEA: Open → `java/pom.xml` (импорт как Maven-проект), Project Structure → SDK 17/21. Стиль — Google Java Style Guide (импорт схемы `intellij-java-google-style.xml`), пакеты `ru.mirea.zhbi.*`.

PostgreSQL 16 + DBeaver:
```bash
sudo apt install postgresql-16        # или установщик EDB для Windows
psql -U postgres -c "CREATE DATABASE zhbi;"
psql -U postgres -d zhbi -f db/migrations/V001__init.sql
```
В DBeaver: New Database Connection → PostgreSQL → host `localhost`, port `5432`, db `zhbi`; ER-диаграмма строится через контекстное меню схемы → View Diagram. Скрипты DDL хранятся в репозитории (`db/migrations/V001__*.sql`, `V002__*.sql` …), а не только в БД.

Примечание: на учебном стенде (бокс) уже есть Git 2.47.3, Python 3.13.5, клиент psql 17; JDK не установлен — на рабочем ПК студента нужно поставить JDK 17/21.

## 2.3. Git: базовый цикл работы

Настройка (один раз):
```bash
git config --global user.name  "Ivan Solomatin"
git config --global user.email "<почта, привязанная к GitHub/GitVerse>"
git config --global init.defaultBranch main
git config --global core.autocrlf input   # на Windows: true
```

Создание репозитория и публикация:
```bash
git init -b main
git add . && git commit -m "chore: initial project skeleton"
git remote add origin git@github.com:<user>/zhbi-order.git   # или https://gitverse.ru/<user>/zhbi-order
git push -u origin main
```

Структура репозитория:
```
zhbi-order/
├── README.md, LICENSE, .gitignore, .editorconfig
├── python/   src/zhbi/, tests/, requirements.txt     — процедурная реализация
├── java/     pom.xml, src/main/java/ru/mirea/zhbi/, src/test/java/…  — ООП-реализация
├── db/       migrations/V001__init.sql …             — физическая модель PostgreSQL 16
└── docs/     etap1/ … (отчёты, BPMN, схемы алгоритмов, ER-диаграммы)
```

## 2.4. Ветвление, pull request и code review

Модель ветвления — упрощённый GitHub Flow:
- `main` — всегда рабочее состояние; защищена правилом (branch protection): запрет прямого push, обязательный PR, минимум 1 одобрение, зелёные проверки (CI: `pytest`, `mvn test`);
- `feature/<задача>` — новая функциональность: `feature/order-registration`, `feature/production-scheduler`, `feature/db-schema`;
- `fix/<задача>` — исправления, `docs/<задача>` — документация.

Цикл задачи:
```bash
git switch -c feature/production-scheduler
# … работа, частые небольшие коммиты …
git add -p && git commit -m "feat(scheduler): EDD-планирование позиций по формам"
git push -u origin feature/production-scheduler
# на GitHub/GitVerse: открыть Pull Request в main, назначить рецензента
```

Правила рецензирования (code review) в команде:
- PR небольшой (до ~400 строк изменений), с описанием «что/зачем/как проверить» и ссылкой на задачу;
- рецензент проверяет: корректность алгоритма и граничные случаи, наличие тестов, соответствие PEP 8 / Google Java Style, понятность имён, отсутствие секретов (пароли БД — только в `.env`, который в `.gitignore`);
- замечания оставляются построчно; автор исправляет новыми коммитами, затем squash/merge;
- после слияния ветка удаляется.

## 2.5. Соглашения о коммитах

Используется спецификация Conventional Commits 1.0.0: `<тип>(<область>): <описание в повелительном наклонении>`.
Типы: `feat` — новая функция; `fix` — исправление; `docs` — документация; `test` — тесты; `refactor` — рефакторинг без изменения поведения; `chore` — служебные изменения (сборка, .gitignore); `build`/`ci` — сборка и CI.
Примеры: `feat(db): add tables order, order_item, product`; `fix(qc): corrected variation coefficient for series < 6`; `docs(etap1): research stage report`.

## 2.6. .gitignore

Исключаются: виртуальное окружение и кэши Python (`.venv/`, `__pycache__/`, `.pytest_cache/`), артефакты сборки Java (`target/`, `*.class`, `*.jar`), настройки IDE (`.idea/`, `*.iml`, `.vscode/`), рабочие файлы DBeaver, файлы ОС, а также секреты и локальные настройки (`.env`, `*.log`, `db/local/`). Полный текст — в репозитории.

## 2.7. Созданный репозиторий-скелет

Путь: `/workspace/praktika_zhbi/repo`. Сделан первый коммит в `main`, создана ветка `feature/etap1-research`, в которую добавлены материалы этапа 1 и затем слиты в `main` через `--no-ff` слияние (имитация принятого pull request — удалённый репозиторий пока не создавался). Вывод `git log` — в файле `git_log.txt` и в итоговом отчёте.
