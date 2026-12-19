# rsql-abac-spring-boot-starter

🇬🇧 [English](README.md) · 🇷🇺 **Русский**


Стартер ABAC для Spring Boot, в котором **политики записываются на RSQL**. Одна и та же строка условия используется
в двух местах:

- **в памяти** — проверка доступа к одному объекту (библиотека `rsql-inmemory-filter`, модуль `rsql-inmemory`);
- **в базе данных** — фильтрация списков через `rsql-jpa` (`JpaAbacRepositoryImpl` из модуля `core-abac-spring-boot`).

Так правило «автор видит свои черновики» пишется один раз, и список из БД и проверка одного поста не расходятся.

Модуль не использует SpEL: выражения политик — RSQL, в том числе для проверки в памяти.

## Содержание

1. [Установка](#1-установка)
2. [Быстрый старт](#2-быстрый-старт)
3. [Конфигурация](#3-конфигурация)
4. [Формат политик](#4-формат-политик)
5. [Плейсхолдеры](#5-плейсхолдеры)
6. [Режимы проверки](#6-режимы-проверки)
7. [Ограничения RSQL](#7-ограничения-rsql)
8. [Ошибки и диагностика](#8-ошибки-и-диагностика)
9. [Устройство](#9-устройство)

## 1. Установка

Модуль зависит от `core-abac-spring-boot` и `rsql-inmemory-filter` (версия 1.0.0). Оба должны быть установлены в локальный репозиторий:

```bash
cd rsql-inmemory && mvn clean install
cd ../abac-spring-boot-starter
mvn -pl core-abac-spring-boot,rsql-abac-spring-boot-starter -am install -DskipTests
```

Зависимость приложения:

```xml
<dependency>
    <groupId>ru.seko0716</groupId>
    <artifactId>rsql-abac-spring-boot-starter</artifactId>
    <version>1.0.0</version>
</dependency>
```

Требования: Java 17+, Spring Boot 4.2.x, Spring Security 7. Для фильтрации списков в БД нужен `rsql-jpa` (он подтягивается через `core-abac-spring-boot`) и JPA-репозиторий, унаследованный от `JpaAbacRepositoryImpl`.

Автоконфигурация регистрируется в `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`: `ru.seko0716.abac.rsql.security.policy.configuration.RsqlAbacConfiguration`.

## 2. Быстрый старт

`application.yaml`:

```yaml
spring:
  security:
    abac:
      public-endpoints:
        - "/api/v1/sign-in"
        - "/v3/api-docs/**"
      access-control:
        - method: "GET"
          endpoint: "/api/v1/posts"
          roles: "READER,WRITER,ADMIN"
          action: "READ_POSTS"
        - method: "PUT"
          endpoint: "/api/v1/posts/{id}"
          roles: "WRITER,ADMIN"
          action: "UPDATE_POST"
          resource-type: Post
          manager-application-option: ALL_OF
      policy-provider:
        file:
          path: "classpath:policy.yaml"
```

`policy.yaml`:

```yaml
- name: "Authors see own posts"
  target: "subject.roles=='WRITER'"
  condition: "createdBy==${subject.username}"

- name: "Authors update own posts"
  target: "subject.roles=='WRITER';action=='UPDATE_POST'"
  condition: "createdBy==${subject.username}"
```

## 3. Конфигурация

Все свойства находятся под префиксом `spring.security.abac`.

| Свойство | Тип | Описание |
|---|---|---|
| `public-endpoints` | список путей | Доступны без аутентификации. Поддерживаются маски `**`. |
| `access-control` | список правил | Правила доступа к API, см. ниже. |
| `policy-provider.file.path` | строка | Путь к YAML с политиками: обычный путь, `classpath:` или `file:`. Обязательно, если есть правила с `action`. |

Элемент `access-control`:

| Поле | Обязательно | Описание |
|---|---|---|
| `method` | да | HTTP-метод: `GET`, `POST`, `PUT`, `DELETE`. |
| `endpoint` | да | Шаблон пути, например `/api/v1/posts/{id}`. |
| `roles` | нет* | Роли через запятую. Специальные значения `PERMIT_ALL` (открыть всем) и `DENY_ALL` (закрыть всем). |
| `action` | нет* | Имя операции, которое политики получают как `action`, например `UPDATE_POST`. |
| `resource-type` | для `{id}` и для создания по телу | Имя сущности, по которой берётся провайдер (`EntityAbacInfoProvider`), например `Post`. С `{id}` сущность загружается по id; без `{id}` (POST) — строится из тела запроса. |
| `collection` | нет | `true` — правило работает как список: условия уходят в SQL. Нужно для POST-поиска с RSQL в теле. GET без `{id}` — список по умолчанию. |
| `manager-application-option` | нет | `ALL_OF` (по умолчанию) — нужны и роли, и политика; `ANY_OF` — достаточно одного. |

\* Хотя бы одно из `roles` или `action` обязательно. Правило без обоих отклоняется при старте.

**Строгая проверка свойств.** Неизвестные поля в `spring.security.abac` приводят к ошибке старта. Это намеренно: если оставить старое поле `expression` или `rsqlCondition`, правило перестало бы работать без предупреждения. Ошибка содержит имя поля.

Цепочка безопасности, которую создаёт стартер, stateless (без сессий), без CSRF и применяет правила в таком порядке:
1. `public-endpoints` — `permitAll`;
2. `access-control` — по порядку объявления;
3. всё остальное — `denyAll`.

Своя `SecurityFilterChain` в приложении заменяет эту цепочку (бин помечен `@ConditionalOnMissingBean`).

## 4. Формат политик

Файл политик — YAML-список правил:

```yaml
- name: "Название"
  description: "Описание"
  target: "subject.roles=='WRITER';action=='UPDATE_POST'"
  condition: "createdBy==${subject.username}"
```

| Поле | Обязательно | Описание |
|---|---|---|
| `name` | да | Название правила, попадает в логи и ошибки. |
| `description` | нет | Произвольное описание. |
| `target` | нет | RSQL, выбирает правила, применимые к текущему пользователю и операции. Пустой — применимо всегда. |
| `condition` | нет | RSQL, описывает допустимые ресурсы. Пустой — допускает любой ресурс. |

Доступные свойства в выражениях:

- в `target`: `subject.username`, `subject.roles` (коллекция строк), `action` (строка операции);
- в `condition`: поля ресурса. Ресурс — сущность, которую отдаёт `EntityAbacInfoProvider`, или `Map`.

**Поле `rsqlCondition` удалено.** Условие для БД и для памяти теперь одно и то же поле `condition`.

Неизвестные поля (включая `rsqlCondition`) и синтаксически неверный RSQL отклоняются при старте приложения.

## 5. Плейсхолдеры

В `target` и `condition` можно использовать `${subject.username}`. Он заменяется на **закавыченное значение**:

```text
createdBy==${subject.username}      →  createdBy=='alice'
```

Защита от инъекций:

- значение экранируется: `'` и `\` превращаются в `\'` и `\\`, поэтому имя `O'Neil` остаётся одним литералом;
- `*` и `^` в имени пользователя запрещены: иначе имя работало бы как маска (`*` совпадает с любой строкой);
- плейсхолдер нельзя брать в кавычки: `createdBy=='${subject.username}'` отклоняется, потому что стартер сам добавляет кавычки;
- неизвестная переменная (например, `${subject.password}`) — ошибка при старте;
- пустое имя пользователя с плейсхолдером — ошибка, а не пустая строка в условии.

### Query-параметры: `${param.NAME}`

В `target` и `condition` можно использовать первый query-параметр запроса с именем `NAME`:

```yaml
- name: "Admins read drafts of the requested category"
  target: "subject.roles=='ADMIN';action=='READ_DRAFT'"
  condition: "status=='DRAFT';category.code==${param.category}"
```

`GET /api/v1/drafts?category=news` даёт `category.code=='news'`. Защита та же, что у `${subject.username}`: значение экранируется, `*` и `^` запрещены, плейсхолдер нельзя брать в кавычки.

Если параметр не передан, правило **не даёт доступа**: в одиночном ресурсе оно не совпадает, в списке не добавляет условие (fail-closed). Значения берутся из запроса при каждой проверке, а не из кэша.

### Источники данных запроса

| Источник | Как попадает в проверку | Где в политике |
|---|---|---|
| Path-переменная `{id}` | загрузка сущности через `EntityAbacInfoProvider` по `resource-type` | поля сущности (`status`, `createdBy`, …) |
| Тело запроса | при создании (правило без `{id}` с `resource-type`) — через `EntityAbacInfoProvider.provide(ServletInputStream)` | поля тела |
| Тело с RSQL | правило с `collection: true` — условия уходят в SQL | `condition` попадает в фильтр БД |
| Query-параметр | первое значение, через `${param.NAME}` | `target`, `condition`, SQL |
| Текущий пользователь | `subject.username`, `subject.roles` | `target`, `condition` |

Тело клиент может подделать, поэтому для изменения существующих сущностей проверка идёт по `{id}`, а для создания тело используется только для полей, которые политика проверяет (например, `status`). Автор не берётся из тела: он всегда текущий пользователь.

## 6. Режимы проверки

Режим выбирается по типу ресурса, который передаётся в проверку.

**Одиночный ресурс** (GET/PUT/DELETE с `{id}`): ресурс загружается через `EntityAbacInfoProvider` по `resource-type` и id из пути. Доступ даёт совпадение `condition` хотя бы у одного применимого правила. Пример: `PUT /api/v1/posts/42` проверяет `condition` у поста 42.

**Список** (GET без `{id}`): ресурс не загружается. Доступ даёт хотя бы одно применимое правило. Условия всех применимых правил сохраняются в `RsqlFilterContextHolder` и объединяются через **OR** при запросе в БД. Так автор видит свои черновики и опубликованные посты одним запросом.

Для фильтрации в репозитории используется `JpaAbacRepositoryImpl`: он объединяет условия политик с пользовательским `filter` через AND.

Ошибка при вычислении правила (например, отсутствующее поле в ресурсе) трактуется как «правило не совпало». Доступ при этом закрыт по умолчанию.

**Создание** (POST без `{id}` и с `resource-type`): ресурс строится из тела запроса через `EntityAbacInfoProvider.provide(ServletInputStream)`, и на него действуют `condition` правил. Пример: черновик разрешён, тело со `status=PUBLISHED` — `403`. Тело читается из кэша, поэтому контроллер получает его без изменений. Тело клиент может подделать, поэтому для изменения существующих сущностей проверка идёт по `{id}`, а не по телу.

## 7. Ограничения RSQL

Выражения разбирает тот же парсер, что и в `rsql-inmemory`, поэтому действует его набор операторов: `==`, `!=`, `=gt=`, `=ge=`, `=lt=`, `=le=`, `=in=`, `=out=`, `=like=`, `=ilike=`, `=na=`, `=nn=` и другие.

- `;` и `and` — И, `,` и `or` — ИЛИ, скобки для группировки;
- `*` и `^` в `==` работают как маски (отключаются флагом `strictEquality(true)` в `RSQLInMemoryFilter.builder()`; в стартере флаг выключен).

Отличия памяти от SQL описаны в [руководстве `rsql-inmemory`](https://github.com/seko0716/rsql-inmemory/blob/main/docs/ru/guide.md#10-отличия-от-sql). Для условий политик важны два: строки сравниваются через `String.compareTo`, а не через collation БД; `null` в сравнении даёт «не совпало» для всех операторов, кроме `=na=` и `=nn=`.

## 8. Ошибки и диагностика

| Сообщение | Причина |
|---|---|
| `Failed to bind properties under 'spring.security.abac'`, в причине — имя поля | в `access-control` остался `expression` |
| `cannot read policy file …: … rsqlCondition …` | в политике остался `rsqlCondition` |
| `invalid policy '…'` | синтаксически неверный RSQL в `target` или `condition` |
| `unknown placeholder ${…}` | неизвестная переменная в политике |
| `username must not contain RSQL wildcards` | имя пользователя содержит `*` или `^` |
| `access-control … has neither roles nor action` | правило без `roles` и `action` |
| `access-control … needs resource-type` | загрузка по `{id}` без `resource-type` |
| `Duplicate key Draft` при старте | два `EntityAbacInfoProvider` с одним `entity()` в контексте; имя сущности должно быть уникальным |
| `query parameter 'NAME' is required by the policy` | правило ссылается на `${param.NAME}`, а запрос его не передал (правило не даёт доступа) |

Ошибки вычисления правил логируются на уровне `INFO` и трактуются как «не совпало».

**Ограничение.** Одна сущность — один `EntityAbacInfoProvider` в контексте: карта «имя сущности → провайдер» строится однозначно.

## 9. Устройство

| Класс | Назначение |
|---|---|
| `RsqlAbacConfiguration` | автоконфигурация: бины, цепочка безопасности, фильтр очистки |
| `RsqlAbacProperties` | строгое связывание `spring.security.abac` |
| `RsqlPolicyProvider` | чтение и проверка YAML-политик, кэш в памяти |
| `RsqlPolicyRule` | правило: `appliesTo`, `allows`, `rsqlFor`, `validate` |
| `RsqlPolicyEnforcement` | `PolicyEnforcement` из `core`: режимы одиночного ресурса и списка |
| `RsqlPlaceholders` | подстановка `${subject.username}` с экранированием |
| `RsqlAccessControlConfigurer` | применяет `public-endpoints` и `access-control` к `HttpSecurity` |
| `RsqlAccessControlManagers` | строит `AuthorizationManager` для одного правила |
| `RsqlAbacAuthorizationManager` | проверка одного правила для текущего пользователя |
| `RsqlFilterContextCleanupFilter` | очищает `RsqlFilterContextHolder` после запроса |

**Исправление относительно `core`.** В `core` `RsqlFilterContextHolder.clearRsqlContext()` нигде не вызывается, поэтому фильтры одного запроса могли попасть в следующий запрос того же потока. В этом стартере `RsqlFilterContextCleanupFilter` очищает контекст в `finally`. Сам `core` при этом не менялся.

