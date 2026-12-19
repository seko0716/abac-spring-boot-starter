# abac-spring-boot-starter

🇬🇧 [English](README.md) · 🇷🇺 **Русский**

## Цель проекта

Цель — **применять ABAC-политики к API с пагинацией**: каждая страница списка содержит только те записи, которые пользователю разрешены политиками.

Это важно именно для пагинации:

- политики применяются **в БД, в том же SQL-запросе**, что и фильтр пользователя (`LIMIT`/`OFFSET` и условия политик вместе), поэтому не нужно загружать все записи в память и фильтровать их там;
- страницы не пересекаются, а признак «есть следующая страница» (`hasNext`) вычисляется без подсчёта всех записей;
- доступ к странице зависит от прав текущего пользователя: при смене роли или администраторства меняется и содержимое страниц, без переписывания кода контроллера.

Пример (демо, проверен на запущенном приложении): админ категории `news` запрашивает `GET /api/v1/posts?filter=category.code==news&sort=id,asc&page=0&size=2`, и получает `p1, p2`; следующая страница `page=1` — `p3, p4`, `page=2` — `p5`, `page=3` — пусто. Читатель без прав на черновики получает пустую страницу того же запроса.

Что уже работает и что ещё доделывается — в разделе [Статус](#статус).

## Структура документации

Каждый документ есть в двух языках: `*.md` — английский, `*.ru.md` — русский. В начале каждого файла — ссылка на второй язык.

| Документ | English | Русский |
|---|---|---|
| Корень репозитория | [README.md](README.md) | [README.ru.md](README.ru.md) |
| Стартер | [rsql-abac-spring-boot-starter/README.md](rsql-abac-spring-boot-starter/README.md) | [rsql-abac-spring-boot-starter/README.ru.md](rsql-abac-spring-boot-starter/README.ru.md) |
| Демо-блог | [blog-demo/README.md](blog-demo/README.md) | [blog-demo/README.ru.md](blog-demo/README.ru.md) |
| Отчёт о параметрах запроса | [docs/request-parameter-sources.md](docs/request-parameter-sources.md) | [docs/request-parameter-sources.ru.md](docs/request-parameter-sources.ru.md) |

## Статус

Реализовано и проверено тестами (`mvn test`) и запуском приложения:

- ABAC-политики для списков и одного объекта, фильтрация в БД через `JpaAbacRepositoryImpl`;
- пагинация `page`/`size` с `Slice` и признаком следующей страницы;
- источники данных запроса: путь `{id}`, тело (создание и RSQL-поиск), query-параметры (`${param.NAME}`).

Есть и ограничения, зафиксированные в документации: время запроса в условиях политик пока не используется, заголовки и cookie как источник решения не поддержаны преднамеренно.

## Модули репозитория

| Модуль | Назначение | Документация |
|---|---|---|
| `core-abac-spring-boot` | общая ABAC-логика: проверка политик, фильтрация списков через `rsql-jpa`, загрузка сущностей для проверки | раздел «Core» ниже |
| `rsql-abac-spring-boot-starter` | стартер: политики на RSQL, источники данных запроса (путь, тело, query-параметры), режим списка | [README](rsql-abac-spring-boot-starter/README.md) |
| `blog-demo` | демо-блог на Spring Boot 4.2: посты, категории, администраторы категорий, черновики и публикация | [README](blog-demo/README.md) |
| `docs/` | отчёт о параметрах запроса, которые можно использовать для проверки доступа | [request-parameter-sources.md](docs/request-parameter-sources.md) |

`blog-demo` имеет собственный родительский `pom` и не входит в reactor корня. Перед его сборкой установите библиотеки:

```bash
mvn -pl core-abac-spring-boot,rsql-abac-spring-boot-starter -am install
cd blog-demo && mvn test
```

Версии: Java 17, Spring Boot 4.2.0, Spring Security 7, `rsql-jpa` 7.0.3, `rsql-inmemory-filter` 1.0.0.

## Core

`core-abac-spring-boot` содержит общие части, которые использует стартер:

- `AbacPermissionEvaluator` — точка входа для проверки доступа; выбирает провайдер сущности и вызывает `PolicyEnforcement`.
- `DomainObjectResilver` — загружает объект для проверки: по `{id}` через `EntityAbacInfoProvider` или из тела запроса (тело читается из кэша, см. `CachedBodyHttpServletRequestFilter`).
- `EntityAbacInfoProvider` — интерфейс, который приложение реализует для каждой сущности: как получить её по id и как построить из тела. Для каждой сущности в контексте должен быть ровно один провайдер.
- `RsqlFilterContextHolder` — условия политик для списка, хранятся в `ThreadLocal`. Очищаются фильтром `RsqlFilterContextCleanupFilter` стартера после каждого запроса.
- `JpaAbacRepositoryImpl` — базовый класс репозиториев: добавляет условия политик к RSQL-фильтру пользователя через `OR` между политиками и `AND` с фильтром.

Подробности и примеры — в README стартера и в [демо](blog-demo/README.md).
