# abac-spring-boot-starter

Attribute-Based Access Control (ABAC) для Spring Boot. Политики записываются на RSQL: одна строка условия работает и для проверки одного объекта в памяти, и для фильтрации списков в базе данных.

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
