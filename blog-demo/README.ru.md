# blog-demo

🇬🇧 [English](README.md) · 🇷🇺 **Русский**

Демо-сервис блога, который показывает все возможности `rsql-abac-spring-boot-starter`:

- политики доступа записаны на RSQL и работают **и в памяти** (проверка одного поста), **и в БД** (фильтрация списков);
- правила доступа к API заданы в `spring.security.abac.access-control` без SpEL;
- плейсхолдер `${subject.username}` в политиках;
- фильтрация списков через `JpaAbacRepositoryImpl` вместе с RSQL-фильтром пользователя.

## Содержание

1. [Предметная область](#1-предметная-область)
2. [Роли и статусы](#2-роли-и-статусы)
3. [Правила доступа](#3-правила-доступа)
4. [API](#4-api)
5. [Запуск](#5-запуск)
6. [Тесты](#6-тесты)
7. [Структура проекта](#7-структура-проекта)

## 1. Предметная область

- **Пользователь** (`AppUser`) — имя. Пользователь может быть автором постов и администратором категорий.
- **Категория** (`Category`) — код и название. У категории есть **администраторы** (набор пользователей). Администраторы категории модерируют её посты.
- **Пост** (`Post`) — заголовок, содержимое, статус, категория и автор. Автор проставляется автоматически (аудит `@CreatedBy`) и не меняется.

Правила блога:

- читать посты может **любой** пользователь, но черновик видит только автор и администраторы категории поста;
- автор создаёт пост **в статусе черновика** (`DRAFT`);
- автор редактирует **только свои** посты;
- администратор категории переводит пост **из черновика** в `PUBLISHED`, и только посты **своих** категорий;
- опубликованный пост повторно публиковать нельзя.

## 2. Роли и статусы

Роли передаются в токене (поле `roles`). Политики сравнивают их через `subject.roles`.

| Роль | Кто | Что может |
|---|---|---|
| `READER` | читатель | видит опубликованные посты |
| `WRITER` | автор | создаёт черновики, видит и редактирует свои посты в любом статусе |
| `ADMIN` | администратор категории | видит посты своих категорий, публикует черновики своих категорий |

Один пользователь может иметь несколько ролей. Роль `ADMIN` сама по себе не даёт прав на категории: доступ к категории определяется её списком администраторов.

Статусы поста: `DRAFT` (черновик, по умолчанию при создании) и `PUBLISHED` (опубликован).

## 3. Правила доступа

Доступ решается в два уровня.

**Уровень 1 — `access-control`** (`application.yaml`): кто вообще может вызвать эндпоинт, и по какой операции (`action`) проверять политики.

| Метод и путь | Роли | `action` | `resource-type` |
|---|---|---|---|
| `GET /api/v1/posts` | READER, WRITER, ADMIN | `READ_POST` | — (список) |
| `GET /api/v1/posts/{id}` | READER, WRITER, ADMIN | `READ_POST` | `Post` |
| `POST /api/v1/posts` | WRITER | `CREATE_POST` | `Post` (проверка тела: `status`) |
| `POST /api/v1/posts/search` | READER, WRITER, ADMIN | `READ_POST` | — (список, `collection: true`) |
| `GET /api/v1/drafts?category=…` | ADMIN | `READ_DRAFT` | — (список, параметр `category`) |
| `PUT /api/v1/posts/{id}` | WRITER, ADMIN | `UPDATE_POST` | `Post` |
| `POST /api/v1/posts/{id}/publish` | ADMIN | `PUBLISH_POST` | `Post` |

Всё, что не описано в таблице, и все эндпоинты без подходящей роли закрыты (`403`).

**Уровень 2 — политики** (`policy.yaml`): что конкретно можно сделать с конкретным постом.

```yaml
- name: "Readers see published posts"
  target: "subject.roles=='READER';action=='READ_POST'"
  condition: "status=='PUBLISHED'"

- name: "Authors read own posts"
  target: "subject.roles=='WRITER';action=='READ_POST'"
  condition: "createdBy==${subject.username}"

- name: "Authors update own posts"
  target: "subject.roles=='WRITER';action=='UPDATE_POST'"
  condition: "createdBy==${subject.username}"

- name: "Category admins read posts of their categories"
  target: "subject.roles=='ADMIN';action=='READ_POST'"
  condition: "category.admins.username==${subject.username}"

- name: "Category admins publish drafts"
  target: "subject.roles=='ADMIN';action=='PUBLISH_POST'"
  condition: "status=='DRAFT';category.admins.username==${subject.username}"
```

Как читается правило: `target` выбирает, какие правила относятся к текущему пользователю и операции; `condition` описывает посты, которые правило разрешает. Доступ даёт хотя бы одно совпавшее правило.

### Что происходит при запросе

- **Одиночный пост** (`GET`, `PUT`, `publish` с `{id}`): пост загружается по id из пути через `PostAbacInfoProvider`, и в память передаётся его представление (`status`, `createdBy`, `category.code`, `category.admins`). Проверяется `condition`.
- **Список** (`GET /api/v1/posts`): пост не загружается. Условия всех подходящих правил добавляются в SQL через **OR**, а пользовательский `filter` — через **AND**. Поэтому автор видит свои черновики и опубликованные посты одним запросом, без выборки всех постов в памяти.
- **Создание** (`POST /api/v1/posts`): проверяется только роль `WRITER`. Тело запроса не используется для проверки политик, потому что его можно подделать. Статус `DRAFT` и автора задаёт сервис, а не клиент.

### Ограничения, которые важно знать

- Поле `createdBy` берётся из аудита (текущего пользователя), клиент не может задать его.
- Опубликованный пост не может быть опубликован повторно: политика `PUBLISH_POST` требует `status=='DRAFT'`, и повторная попытка получает `403`.
- Если у категории нет администраторов, её черновики видны только их авторам: правило администратора ни с кем не совпадает, а правило автора работает независимо от категории.

## 4. API

Все запросы, кроме `sign-in`, требуют заголовок `Authorization: Bearer <token>`.

| Метод и путь | Назначение | Успех | Отказ |
|---|---|---|---|
| `POST /api/v1/sign-in` | получить токен | `200`, строка-токен | — |
| `POST /api/v1/posts/search` | поиск с RSQL в теле `{filter, sort, page, size}` | `200`, массив постов | `403` без роли |
| `GET /api/v1/drafts?category=…` | черновики категории, которую администрирует вызывающий | `200`, массив черновиков | `403` без параметра или чужой категории |
| `POST /api/v1/posts` | создать черновик; тело проверяется по `status` | `200`, пост в `DRAFT` | `403` без роли `WRITER` или тело со `status` не `DRAFT`; `404` неизвестная категория |
| `GET /api/v1/posts` | список (`filter`, `sort`, `page`, `size`) | `200`, массив постов | `403` без подходящей роли |
| `GET /api/v1/posts/{id}` | один пост | `200` | `403` если политика не разрешает |
| `PUT /api/v1/posts/{id}` | изменить свой пост | `200` | `403` чужой пост |
| `POST /api/v1/posts/{id}/publish` | опубликовать черновик | `200`, `PUBLISHED` | `403` не админ категории или уже опубликован |

Формат поста в ответе: `{"id", "title", "content", "status", "category", "createdBy"}`.

Параметры списка: `filter` — RSQL поверх постов (поля `status`, `category.code`, `createdBy`); `sort` — например `id,desc`; `page` и `size` — постраничность. Имена `categoryCode` и `author` в `filter` тоже работают: они переводятся в `category.code` и `createdBy`.

### Примеры (curl)

```bash
B=http://localhost:8080

# 1. Токены (демо: любой логин с любыми ролями получает токен)
W=$(curl -s -X POST $B/api/v1/sign-in -H 'Content-Type: application/json' \
  -d '{"username":"alice","roles":["WRITER"]}')
R=$(curl -s -X POST $B/api/v1/sign-in -H 'Content-Type: application/json' \
  -d '{"username":"reader","roles":["READER"]}')
A=$(curl -s -X POST $B/api/v1/sign-in -H 'Content-Type: application/json' \
  -d '{"username":"dana","roles":["ADMIN"]}')

# 2. Автор создаёт черновик в категории news (нужен blog.demo-data.enabled=true)
curl -s -X POST $B/api/v1/posts -H "Authorization: Bearer $W" -H 'Content-Type: application/json' \
  -d '{"title":"Hello","content":"World","categoryCode":"news"}'
# -> {"id":1,"title":"Hello","content":"World","status":"DRAFT","category":"news","createdBy":"alice"}

# 3. Читатель не видит черновик
curl -s -o /dev/null -w '%{http_code}\n' $B/api/v1/posts/1 -H "Authorization: Bearer $R"   # 403

# 4. Администратор категории публикует
curl -s -X POST $B/api/v1/posts/1/publish -H "Authorization: Bearer $A"                    # 200, PUBLISHED

# 5. Теперь читатель видит пост
curl -s -o /dev/null -w '%{http_code}\n' $B/api/v1/posts/1 -H "Authorization: Bearer $R"   # 200

# 6. Список с фильтром пользователя (политики добавляются автоматически)
curl -s "$B/api/v1/posts?filter=category.code=='news';status=='PUBLISHED'&sort=id,desc" \
  -H "Authorization: Bearer $R"
```

### Новые запросы: тело, поиск и query-параметр

```bash
# 7. Создание с проверкой тела: опубликованное тело запрещено политикой
curl -s -o /dev/null -w '%{http_code}\n' -X POST $B/api/v1/posts -H "Authorization: Bearer $W" \
  -H 'Content-Type: application/json' \
  -d '{"title":"x","content":"y","categoryCode":"news","status":"PUBLISHED"}'   # 403

# 8. Поиск: RSQL из тела идёт в БД вместе с политиками пользователя
curl -s -X POST $B/api/v1/posts/search -H "Authorization: Bearer $A" -H 'Content-Type: application/json' \
  -d '{"filter":"category.code==\"news\";title==\"Hello\"","sort":"id,desc"}'

# 9. Черновики категории из query-параметра: политика проверяет, что админ администрирует категорию
curl -s "$B/api/v1/drafts?category=news" -H "Authorization: Bearer $A"                      # 200, список
curl -s -o /dev/null -w '%{http_code}\n' "$B/api/v1/drafts" -H "Authorization: Bearer $A"    # 403, нет параметра
```

Значения `401` в API не используются: анонимный запрос получает `403`, потому что все маршруты, кроме `sign-in` и публичных, закрыты правилом `denyAll`.

## 5. Запуск

Требования: JDK 17+, Maven 3.9+. Стартер `rsql-abac-spring-boot-starter` и `core-abac-spring-boot` должны быть установлены в локальный репозиторий (см. README стартера, раздел «Установка»).

**С H2 (по умолчанию, без внешней БД):**

```bash
cd blog-demo
mvn spring-boot:run -Dspring-boot.run.arguments=--blog.demo-data.enabled=true
```

`blog.demo-data.enabled=true` создаёт категорию `news` с администратором `dana` для ручной проверки. Без этого флага база пустая.

**С PostgreSQL:**

```bash
docker compose up -d                       # PostgreSQL 16 на порту 25433
mvn spring-boot:run -Dspring-boot.run.profiles=postgres
```

Профиль `postgres` задаёт `spring.datasource` (файл `application-postgres.yaml`). Схему создаёт Hibernate (`ddl-auto: create-drop`) — для демо это приемлемо, в боевом окружении используйте миграции.

**Ключ подписи JWT.** В `application.yaml` стоит демонстрационный ключ, он открыт в репозитории. Задайте свой через переменную окружения `JWT_SIGN_KEY` (base64, не короче 64 байт для HS512).

Приложение слушает порт `8080`. Документация API доступна без токена: Swagger UI — `http://localhost:8080/swagger-ui/index.html`, спецификация OpenAPI — `http://localhost:8080/v3/api-docs` (пути открыты через `public-endpoints`).

## 6. Тесты

```bash
cd blog-demo
mvn test
```

| Класс | Что проверяет |
|---|---|
| `BlogApplicationTests` | контекст поднимается |
| `CategoryAdminsTest` | связь категории с администраторами, фильтр по `admins.username` |
| `PostTest` | новый пост — черновик, автор проставлен аудитом |
| `PostRsqlFilterTest` | RSQL-фильтры работают в БД, в том числе через связь с администраторами |
| `BlogPolicyTest` | политики в памяти на постах (читатель, автор, админ) |
| `BlogPolicyDatabaseTest` | политики в БД на списках: читатель, автор, админ категории |
| `PostApiTest` | API: создание, отказ читателю, список, отказ автору на публикацию, `404` |
| `CategoryAdminScenariosTest` | публикация админом своей категории, отказ чужой, повторная публикация |
| `CreateBodyCheckTest` | тело при создании проверяется политикой: черновик создаётся, опубликованное тело — `403` |
| `SearchByBodyTest` | RSQL из тела и политики пользователя выполняются в БД вместе |
| `DraftsByQueryParamTest` | query-параметр `category` влияет на выборку и на доступ; без параметра — `403` |
| `AuthorAndReaderScenariosTest` | редактирование только своего поста, скрытие черновика от читателя, пост без админов виден автору |

Всего 33 теста. Каждый тест создаёт свои данные (уникальные коды категорий и имена), поэтому тесты не зависят от порядка.

## 7. Структура проекта

| Путь | Содержимое |
|---|---|
| `domain/` | сущности `AppUser`, `Category`, `Post`, статус `PostStatus` |
| `repository/` | репозитории; `PostRepository` наследует `JpaAbacRepository` |
| `service/PostService` | создание черновика, редактирование, публикация из черновика |
| `api/` | `PostController`, `PostSearchController` (поиск по телу), `DraftController` (черновики по параметру), `SignInController`, `ErrorHandler` |
| `security/` | `JwtService`, `BearerTokenFilter`, `PostAbacInfoProvider` (поля поста: по `{id}` и из тела при создании) |
| `configuration/` | `SecurityConfiguration` (цепочка), `JpaConfiguration` (`JpaAbacRepositoryImpl`), `DemoDataConfiguration` |
| `src/main/resources/application.yaml` | `access-control`, `public-endpoints`, H2 |
| `src/main/resources/policy.yaml` | политики блога |
| `docker-compose.yaml`, `application-postgres.yaml` | PostgreSQL как опция |

