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
| `sha-<хеш>` | push в любую ветку    | Короткий хеш коммита: точная привязка образа к коду |

**Способ тегирования.** Теги не прописаны вручную: их формирует `docker/metadata-action` на шаге
«Generate image tags and labels». Версия для тега читается из Gradle одним шагом pipeline, поэтому
она задаётся в одном месте (`build.gradle.kts`). Тегирование и публикация объединены в один шаг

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

Файл `.github/workflows/ci-cd.yml`:

```yaml
name: CI/CD

on:
  push:
  pull_request:

permissions:
  contents: read

concurrency:
  group: build-${{ github.workflow }}-${{ github.ref }}
  cancel-in-progress: true

jobs:
  build:
    name: Build and test (${{ matrix.os }})
    runs-on: ${{ matrix.os }}
    timeout-minutes: 20
    outputs:
      version: ${{ steps.project.outputs.version }}
    strategy:
      fail-fast: false
      matrix:
        os: [ ubuntu-latest ]

    steps:
      - name: Check out the code
        uses: actions/checkout@v5

      - name: Set up JDK 25
        uses: actions/setup-java@v5
        with:
          distribution: temurin
          java-version: '25'

      - name: Set up Gradle (with dependency caching)
        uses: gradle/actions/setup-gradle@v5
        with:
          cache-read-only: false

      - name: Make the Gradle wrapper executable
        if: runner.os != 'Windows'
        run: chmod +x gradlew

      - name: Build, check style, test
        run: ./gradlew build

      - name: Read the project version
        id: project
        run: |
          version=$(./gradlew -q properties --property version | sed -n 's/^version: //p')
          echo "version=${version}" >> "$GITHUB_OUTPUT"

      - name: Upload the application jar
        uses: actions/upload-artifact@v6
        with:
          name: finance-manager-${{ steps.project.outputs.version }}
          path: |
            build/libs/finance-manager-${{ steps.project.outputs.version }}.jar
          if-no-files-found: error
          retention-days: 30

      - name: Upload reports
        if: always()
        uses: actions/upload-artifact@v6
        with:
          name: reports-${{ matrix.os }}
          path: |
            build/reports/tests
            build/reports/checkstyle
            build/reports/jacoco
            build/test-results
          if-no-files-found: ignore
          retention-days: 14

  docker:
    name: Build and publish Docker image
    needs: build
    if: github.event_name == 'push'
    runs-on: ubuntu-latest
    timeout-minutes: 20
    permissions:
      contents: read
      packages: write

    steps:
      - name: Check out the code
        uses: actions/checkout@v5

      - name: Set up Docker Buildx
        uses: docker/setup-buildx-action@v4

      - name: Generate image tags and labels
        id: meta
        uses: docker/metadata-action@v6
        with:
          images: ghcr.io/${{ github.repository }}
          tags: |
            type=raw,value=${{ needs.build.outputs.version }},enable={{is_default_branch}}
            type=raw,value=latest,enable={{is_default_branch}}
            type=sha,prefix=sha-

      - name: Log in to GitHub Container Registry
        uses: docker/login-action@v4
        with:
          registry: ghcr.io
          username: ${{ github.actor }}
          password: ${{ secrets.GITHUB_TOKEN }}

      # One step builds the image from the Dockerfile, applies all tags and pushes it.
      # The layer cache is kept in the GitHub Actions cache between runs.
      - name: Build, tag and push the image
        id: push
        uses: docker/build-push-action@v7
        env:
          DOCKER_BUILD_RECORD_UPLOAD: false
        with:
          context: .
          push: true
          tags: ${{ steps.meta.outputs.tags }}
          labels: ${{ steps.meta.outputs.labels }}
          cache-from: type=gha
          cache-to: type=gha,mode=max

      - name: Show the published image
        run: |
          {
            echo "### Published image"
            echo
            echo '```'
            echo "${{ steps.meta.outputs.tags }}"
            echo '```'
            echo
            echo "Digest: \`${{ steps.push.outputs.digest }}\`"
          } >> "$GITHUB_STEP_SUMMARY"
```

## 5. Описание настроенных джоб

### 5.1. События, которые запускают pipeline

| Событие        | Когда срабатывает                                                                        | Какие джобы выполняются |
|----------------|------------------------------------------------------------------------------------------|-------------------------|
| `push`         | Любой push в любую ветку                                                                 | `build`, затем `docker` |
| `pull_request` | Создание pull request, новые коммиты в его ветке, повторное открытие (типы по умолчанию) | только `build`          |

Образ публикуется только по `push` (условие `if: github.event_name == 'push'`): pull request, в том
числе из форка, не получает права записи в реестр, а непроверенное изменение не должно порождать
опубликованный образ. Новый запуск для той же ветки отменяет ещё идущий предыдущий
(`concurrency`). Права токена по умолчанию минимальные (`contents: read`).

### 5.2. Джоба `build`: сборка и тесты

Устанавливает JDK 25, настраивает Gradle с кэшем зависимостей, выполняет `./gradlew build` (
компиляция, Checkstyle, тесты, проверка покрытия не ниже 80%), загружает артефакты (исполняемый jar
и отчёты). Передаёт версию приложения джобе `docker` через `outputs`.

### 5.3. Джоба `docker`: сборка и публикация образа

Запускается после успешной джобы `build` (`needs: build`): образ не публикуется, если сборка или
тесты упали. Сборка, тегирование и push выполняются одним шагом. Шаги:

| Шаг                                 | Action или команда              | Назначение                                                                                                                   |
|-------------------------------------|---------------------------------|------------------------------------------------------------------------------------------------------------------------------|
| Check out the code                  | `actions/checkout@v5`           | Получает исходный код                                                                                                        |
| Set up Docker Buildx                | `docker/setup-buildx-action@v4` | Включает BuildKit: кэш слоёв и `--mount=type=cache` в Dockerfile                                                             |
| Generate image tags and labels      | `docker/metadata-action@v6`     | Формирует теги (`<версия>`, `latest`, `sha-<хеш>`) и OCI-метки                                                               |
| Log in to GitHub Container Registry | `docker/login-action@v4`        | Вход в `ghcr.io` токеном `GITHUB_TOKEN`                                                                                      |
| Build, tag and push the image       | `docker/build-push-action@v7`   | Собирает образ из Dockerfile, присваивает теги и публикует его в GHCR одним шагом; кэш слоёв хранится в GitHub Actions cache |
| Show the published image            | `$GITHUB_STEP_SUMMARY`          | Выводит в сводке запуска опубликованные теги и дайджест образа                                                               |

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
