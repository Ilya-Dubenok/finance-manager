# Finance Manager: Docker-образ и публикация в GitHub Container Registry

**Finance Manager**: HTTP-сервер для личных финансов на Java 25 и Spring Boot. Несколько
пользователей работают через REST API (HTTP Basic): доходы и расходы по категориям, бюджеты,
статистика, оповещения, переводы между пользователями, экспорт и импорт данных.

## 2. Registry и тег образа

- **Registry:** GitHub Container Registry (GHCR), `ghcr.io`.
- **Образ:** `ghcr.io/ilya-dubenok/finance-manager`.
- **Теги:**

| Тег         | Когда создаётся       | Что означает                                        |
|-------------|-----------------------|-----------------------------------------------------|
| `0.0.1`     | push в основную ветку | Версия приложения из `build.gradle.kts` (semver)    |
| `latest`    | push в основную ветку | Последняя сборка основной ветки                     |
| `sha-<хеш>` | push в основную ветку | Короткий хеш коммита: точная привязка образа к коду |

**Способ тегирования.** Теги не прописаны вручную: их формирует `docker/metadata-action` на шаге
«Generate image tags and labels». Версия для тега читается из Gradle одним шагом pipeline, поэтому
она задаётся в одном месте (`build.gradle.kts`). Тег `sha-<хеш>` вычисляется один раз и используется
и для публикации, и для деплоя.

## 3. Dockerfile

Многоэтапная сборка: на первом этапе JDK и Gradle собирают исполняемый jar, на втором в образ
попадает только jar и JRE.

```dockerfile
# syntax=docker/dockerfile:1

# ---------------------------------------------------------------------------
# Stage 1 (build): JDK + Gradle wrapper, builds the executable Spring Boot jar.
# Nothing from this stage except the jar reaches the final image.
# ---------------------------------------------------------------------------
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace

# The wrapper and the build scripts change rarely, so they go into their own layers:
# the Gradle distribution is downloaded once and reused until these files change.
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle gradle
RUN ./gradlew --no-daemon --version

# The sources change often. The cache mount keeps downloaded dependencies between builds.
COPY src src
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew --no-daemon bootJar -x test

# ---------------------------------------------------------------------------
# Stage 2 (runtime): JRE only. No sources, no Gradle, no JDK tools.
# ---------------------------------------------------------------------------
FROM eclipse-temurin:25-jre AS runtime

# The application does not need root: run it as a dedicated system user.
RUN groupadd --system app && useradd --system --gid app --home-dir /app --shell /usr/sbin/nologin app

WORKDIR /app
COPY --from=build --chown=app:app /workspace/build/libs/finance-manager-*.jar app.jar

# Wallets and users live in the data directory; mount a volume here to keep them.
# logs/ is created next to the working directory, so /app must stay writable for the user.
RUN mkdir -p /app/data && chown -R app:app /app
ENV FINMANAGER_DATA_DIR=/app/data
VOLUME /app/data

USER app
EXPOSE 8080

# Exec form: java is PID 1 and receives SIGTERM, so wallets are saved on `docker stop`.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
```

Что важно:

- **build-stage** (`eclipse-temurin:25-jdk`): Gradle wrapper и скрипты сборки копируются отдельным
  слоем, поэтому дистрибутив Gradle скачивается один раз; исходники копируются позже, чтобы их
  правки не сбрасывали этот слой. Собирается только `bootJar`: тесты выполняет отдельная джоба
  pipeline.
- **runtime-stage** (`eclipse-temurin:25-jre`): только JRE и `app.jar`. Исходного кода, Gradle и JDK
  в финальном образе нет. Приложение запускается не от root, а от пользователя `app`.
- **Команда запуска:** `ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]`. Форма
  exec делает `java` процессом PID 1: он получает `SIGTERM` от `docker stop`, и кошельки
  записываются на диск при остановке контейнера.
- Каталог данных `/app/data` объявлен как `VOLUME`; порт `8080` объявлен через `EXPOSE`.
- Файл `.dockerignore` не пускает в контекст сборки `.git`, `build`, `docs`, локальные данные и
  логи.

### Локальная сборка и проверка

```bash
docker build -t finance-manager:local .
docker run -d --name finance-manager-test -p 8080:8080 finance-manager:local
curl -u alice:alice-demo-1 http://localhost:8080/api/me
docker stop finance-manager-test
docker rm finance-manager-test
```

Проверка локально: образ собирается, `GET /api/me` отвечает `{"login":"alice","balance":0}`,
запрос без пароля даёт `401`, процесс работает от пользователя `app`, в образе нет исходников,
Gradle и `javac`.

## 4. Pipeline: ci-cd.yml

Файл `.github/workflows/ci-cd.yml`. Pipeline проходит весь жизненный цикл приложения:
проверки безопасности и тесты, затем сборка образа, E2E на этом образе, публикация и деплой.

```
┌ secrets-scan (Gitleaks) ─┐
├ sast (CodeQL) ───────────┤
├ test (Checkstyle, unit, JaCoCo, jar) ─┬─► image (сборка → E2E → публикация) ─► deploy (Ansible)
│                                       └─► sca (Trivy, зависимости из jar) ─┘
└ ansible-lint ─────────────────────────────────────────────────────────────┘
```

### 4.1. События и условия запуска

| Событие             | Ветки        | Что выполняется                                                                  |
|---------------------|--------------|----------------------------------------------------------------------------------|
| `push`              | `main`, `dev`| Все проверки, сборка образа и E2E; на `main` дополнительно публикация и деплой   |
| `pull_request`      | `main`, `dev`| Все проверки, сборка образа и E2E; без публикации и деплоя                       |
| `workflow_dispatch` | любая        | Ручной запуск; публикация и деплой только если запуск на `main`                  |

- Образ публикуется, а деплой выполняется только для запуска не из pull request на основной ветке
  (`main`). Pull request, в том числе из форка, не получает права записи в реестр.
- Деплой включается переменной репозитория `DEPLOY_ENABLED=true` (см. раздел 7): пока сервера нет,
  job `deploy` пропускается, а остальной pipeline работает полностью.
- Новый запуск для той же ветки отменяет ещё идущий, кроме `main`: там запуск может быть в разгаре
  деплоя, и обрывать его нельзя. Права токена по умолчанию минимальные (`contents: read`), шире
  только у тех jobs, которым нужно (`security-events: write` у `sast`, `packages: write` у `image`).

### 4.2. Jobs

| Job            | Зависит от                      | Что делает                                                                                                                                                                  |
|----------------|---------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| `secrets-scan` | -                               | Gitleaks по всей истории git (`fetch-depth: 0`), правила в `.gitleaks.toml`; значения в отчёте скрыты (`--redact`)                                                           |
| `sast`         | -                               | CodeQL (`java-kotlin`, набор запросов `security-extended`) по скомпилированному коду; результаты в Security tab и в артефакте `codeql-report`                                 |
| `test`         | -                               | `./gradlew build`: Checkstyle, unit-тесты, JaCoCo с порогом 80% строк, исполняемый jar; артефакты `finance-manager-<версия>` и `reports-test`                                  |
| `sca`          | `test`                          | Trivy по jar приложения: прямые и транзитивные библиотеки на известные уязвимости (HIGH, CRITICAL, только с доступным исправлением); артефакт `sca-report`                      |
| `ansible-lint` | -                               | `ansible-playbook --syntax-check` и `ansible-lint` для `ansible/deploy.yml`                                                                                                   |
| `image`        | `secrets-scan`, `sast`, `test`, `sca` | Сборка образа из `Dockerfile` (multistage), E2E на этом образе, публикация в GHCR того же образа; артефакт `e2e-report`                                                  |
| `deploy`       | `image`, `ansible-lint`         | Деплой образа на сервер через Ansible (только `main` и `DEPLOY_ENABLED=true`)                                                                                                 |

Образ собирается и тестируется до публикации: если любая проверка безопасности, тесты или E2E
упали, в реестр ничего не попадает.

### 4.3. Проверки безопасности

| Тип            | Инструмент | Что проверяется                                                                                                                       |
|----------------|------------|---------------------------------------------------------------------------------------------------------------------------------------|
| Поиск секретов | Gitleaks   | Вся история репозитория: токены, пароли, ключи. Единственное исключение: демо-пользователи из примеров `curl` в README (`.gitleaks.toml`) |
| SAST           | CodeQL     | Собственный исходный код на Java: инъекции, небезопасная работа с путями и файлами, небезопасная криптография и др.                    |
| SCA            | Trivy      | Библиотеки внутри исполняемого jar (прямые и транзитивные) по базам уязвимостей                                                       |

Исключение для найденной уязвимости оформляется файлом `.trivyignore` с комментарием, почему
уязвимость не применима. Чтобы результат CodeQL блокировал слияние, включите в настройках ветки
правило «Require code scanning results».

### 4.4. Тесты

- **Unit-тесты** (job `test`): около 400 тестов JUnit, покрытие строк не ниже 80% (JaCoCo).
  Отчёты HTML и XML, а также JaCoCo и Checkstyle сохраняются в артефакт `reports-test`.
- **Интеграционные тесты отдельной job не нужны**: у приложения нет внешних зависимостей (базы
  данных, очереди и т. п.), данные хранятся в JSON-файлах на томе. Работа с файловой системой
  проверяется тестами на реальных файлах (`JsonWalletFileStorageTest`, `AtomicFileWriterTest`), а
  весь стек от HTTP до файлов, тестами с поднятым Spring-контекстом (`*ApiTest`). Они выполняются в
  job `test`.
- **E2E** (job `image`, скрипт `e2e/e2e.sh`): запускается против **собранного Docker-образа**,
  который затем публикуется. Контейнер стартует так же, как на сервере: данные в именованном томе,
  файл пользователей с одноразовыми паролями подключён только на чтение. Сценарий по REST API:
  запрос без пароля и с неверным паролем отклонён; вход, создание категорий, доход и расход,
  баланс и сводка; расход сверх бюджета даёт оповещение; перевод другому пользователю меняет оба
  баланса; экспорт снимка и CSV; запрос с неизвестной категорией отклонён и баланс не меняется;
  контейнер штатно останавливается по SIGTERM, затем создаётся заново с тем же томом (как при
  обновлении), и баланс, операции и бюджет на месте. Лог, JUnit XML и логи контейнера лежат в
  артефакте `e2e-report`.

### 4.5. Docker-образ и теги

`Dockerfile` не менялся: многоэтапная сборка (JDK, затем JRE), запуск не от root. Образ
собирается в job `image` через `docker/build-push-action` (кэш слоёв в GitHub Actions cache),
проходит E2E и публикуется командой `docker push` без пересборки.

| Тег         | Когда создаётся       | Что означает                                                          |
|-------------|-----------------------|-----------------------------------------------------------------------|
| `0.0.1`     | запуск на `main`      | Версия приложения из `build.gradle.kts` (semver)                      |
| `latest`    | запуск на `main`      | Последняя сборка основной ветки                                       |
| `sha-<хеш>` | запуск на `main`      | Первые 7 символов хеша коммита: неизменяемая привязка образа к коду  |

Деплой всегда идёт по тегу `sha-<хеш>`, а не по `latest`.

## 5. Описание настроенных jobs: краткие итоги

- Секреты, SAST, SCA и тесты работают параллельно и дают обратную связь на каждом push и pull
  request в `main` и `dev`.
- Образ собирается один раз: его проверяет E2E, он же публикуется и разворачивается.
- Базы Trivy (уязвимости и Java-пакеты, свыше 2 ГБ) кэшируются через `actions/cache` с ключом по дате.
  Кэш сохраняют только запуски на основной ветке, чтобы не вытеснять другие кэши (лимит 10 ГБ).
- Отчёты хранятся как workflow artifacts (14 дней, jar 30 дней): `reports-test`, `sca-report`,
  `codeql-report`, `gitleaks-report`, `e2e-report`.

## 6. Скачивание и запуск опубликованного образа

Скачивание:

```bash
docker pull ghcr.io/ilya-dubenok/finance-manager:0.0.1
```

Запуск (данные хранятся в именованном томе `finance-manager-data`):

```bash
docker run -d --name finance-manager -p 8080:8080 -v finance-manager-data:/app/data ghcr.io/ilya-dubenok/finance-manager:0.0.1
```

Проверка работы:

```bash
curl -u alice:alice-demo-1 http://localhost:8080/api/me
curl -u alice:alice-demo-1 -H "Content-Type: application/json" -d '{"type":"INCOME","name":"Salary"}' http://localhost:8080/api/categories
curl -u alice:alice-demo-1 -H "Content-Type: application/json" -d '{"type":"INCOME","category":"Salary","amount":60000,"comment":"Monthly pay"}' http://localhost:8080/api/operations
curl -u alice:alice-demo-1 http://localhost:8080/api/me
```

Демонстрационные пользователи создаются при первом запуске: `alice` / `alice-demo-1`, `bob` /
`bob-demo-2`, `carol` / `carol-demo-3` (это тестовые учётные данные учебного проекта).

Остановка и удаление:

```bash
docker stop finance-manager
docker rm finance-manager
```

## 7. Деплой на сервер через Ansible

Job `deploy` разворачивает опубликованный образ на удалённом Linux-сервере (не на runner)
playbook'ом `ansible/deploy.yml`. Образ берётся по неизменяемому тегу `sha-<хеш>`.

### 7.1. Что делает playbook

1. Проверяет входные данные: задан образ, пользователи `APP_USERS` непусты и записаны как
   `login=password`, сервер на Debian или Ubuntu. Пустой список пользователей запрещён: иначе
   приложение само создало бы демо-пользователей с известными паролями.
2. Ставит Docker (`docker.io`, `python3-docker`) и включает службу.
3. Создаёт каталог `/opt/finance-manager` (доступ только root) и пишет в него `users.properties`.
4. Входит в GHCR (если заданы учётные данные), создаёт том `finance-manager-data`.
5. Запускает контейнер `finance-manager`: порт 8080, данные в томе, файл пользователей только на
   чтение, `restart: unless-stopped`, остановка с таймаутом 30 с (кошельки сохраняются по SIGTERM),
   healthcheck.
6. Удаляет неиспользуемые образы и проверяет, что приложение отвечает (`/api/me` без пароля даёт
   `401`).

**Идемпотентность.** Все задачи описывают желаемое состояние: повторный запуск с теми же
параметрами ничего не меняет. Контейнер пересоздаётся только при смене образа или настроек, а при
смене файла пользователей перезапускается (файл читается один раз при старте). Во время
обновления приложение недоступно.

### 7.2. Секреты и переменные (Settings → Secrets and variables → Actions)

Значения хранятся только в GitHub. В исходниках, inventory, workflow и образе их нет, в логах они
скрыты (`no_log`, маскирование GitHub). Секреты деплоя удобно положить в Environment `production`
(там же можно включить обязательное подтверждение деплоя).

| Имя                   | Тип      | Содержимое                                                                        |
|-----------------------|----------|-----------------------------------------------------------------------------------|
| `DEPLOY_HOST`         | secret   | Адрес сервера                                                                     |
| `DEPLOY_USER`         | secret   | Пользователь SSH с беспарольным `sudo`                                            |
| `DEPLOY_SSH_KEY`      | secret   | Приватный SSH-ключ этого пользователя                                             |
| `DEPLOY_KNOWN_HOSTS`  | secret   | Вывод `ssh-keyscan -p <порт> <адрес>`, сверенный с отпечатком сервера             |
| `APP_USERS`           | secret   | Содержимое `users.properties`: по строке `login=password`                         |
| `REGISTRY_USERNAME`   | secret   | Пользователь GitHub, который может читать пакет                                   |
| `REGISTRY_PASSWORD`   | secret   | PAT с правом `read:packages` (пакет приватный)                                    |
| `DEPLOY_PORT`         | variable | Порт SSH, если не 22 (необязательно)                                               |
| `DEPLOY_ENABLED`      | variable | `true` включает job `deploy`                                                      |

Публикацию образа выполняет `GITHUB_TOKEN` самого workflow: отдельного секрета для неё нет.

### 7.3. Как включить деплой

1. Создать сервер (Ubuntu или Debian), пользователя с беспарольным `sudo` и SSH-ключ; открыть порт
   8080 только для нужных адресов.
2. Записать секреты из таблицы, создать Environment `production` и в его настройках
   (Deployment branches and tags) разрешить деплой только из ветки `main`: это вторая защита
   поверх условия в workflow.
3. Создать переменную `DEPLOY_ENABLED=true`.
4. Выполнить push в `main`: job `deploy` развернёт образ. Проверка:
   `curl -u <логин> http://<адрес>:8080/api/me`.

**Безопасность.** HTTP Basic по обычному HTTP передаёт пароль открытым текстом. Для учебного
стенда доступ к порту 8080 ограничивают файрволом; для постоянной работы нужен TLS (reverse proxy),
он выходит за рамки этого задания.
