# abac-spring-boot-starter

🇬🇧 **English** · 🇷🇺 [Русский](README.ru.md)

Attribute-Based Access Control (ABAC) for Spring Boot. Policies are written in RSQL: one condition works both for checking a single object in memory and for filtering lists in the database.

## Project goal

The goal is to **apply ABAC policies to paginated APIs**: each page of a list contains only the records the current user is allowed to see, as defined by the policies.

This matters for pagination in particular:

- policies run **in the database, in the same SQL query** as the user's filter (`LIMIT`/`OFFSET` together with the policy conditions), so there is no need to load all records into memory and filter them there;
- pages do not overlap, and the "has next page" flag (`hasNext`) is computed without counting all records;
- access to a page depends on the current user's rights: when a role or an administrator assignment changes, the contents of the pages change too, with no change to the controller code.

Example (the demo, verified on a running application): an administrator of category `news` requests `GET /api/v1/posts?filter=category.code==news&sort=id,asc&page=0&size=2` and gets `p1, p2`; `page=1` gives `p3, p4`, `page=2` gives `p5`, and `page=3` is empty. A reader without rights to the drafts gets an empty page for the same request.

What already works and what is still planned is described in the [Status](#status) section.

## Documentation structure

Each document exists in two languages: `*.md` is English, `*.ru.md` is Russian. The first lines of every file link to the other language.

| Document | English | Русский |
|---|---|---|
| Repository root | [README.md](README.md) | [README.ru.md](README.ru.md) |
| Starter | [rsql-abac-spring-boot-starter/README.md](rsql-abac-spring-boot-starter/README.md) | [rsql-abac-spring-boot-starter/README.ru.md](rsql-abac-spring-boot-starter/README.ru.md) |
| Demo blog | [blog-demo/README.md](blog-demo/README.md) | [blog-demo/README.ru.md](blog-demo/README.ru.md) |
| Request parameters report | [docs/request-parameter-sources.md](docs/request-parameter-sources.md) | [docs/request-parameter-sources.ru.md](docs/request-parameter-sources.ru.md) |

## Status

Implemented and verified with the tests (`mvn test`) and by running the application:

- ABAC policies for lists and for a single object; filtering in the database through `JpaAbacRepositoryImpl`;
- pagination with `page`/`size`, based on `Slice`, with the "next page" flag;
- request sources: the path `{id}`, the body (creation and RSQL search), query parameters (`${param.NAME}`).

Known limitations, documented in detail: the time of the request is not yet usable in policy conditions, headers and cookies are not supported as a source of access decisions by design, and one entity can have only one `EntityAbacInfoProvider` in the context.

## Modules

| Module | Purpose | Documentation |
|---|---|---|
| `core-abac-spring-boot` | shared ABAC logic: policy evaluation, list filtering through `rsql-jpa`, loading entities for checks | see "Core" below |
| `rsql-abac-spring-boot-starter` | starter: RSQL policies, request sources (path, body, query parameters), list mode | [README](rsql-abac-spring-boot-starter/README.md) |
| `blog-demo` | demo blog on Spring Boot 4.2: posts, categories, category administrators, drafts and publishing | [README](blog-demo/README.md) |
| `docs/` | report on the request parameters that can be used for access checks | [request-parameter-sources.md](docs/request-parameter-sources.md) |

`blog-demo` has its own parent `pom` and is not part of the root reactor. Install the libraries before building it:

```bash
mvn -pl core-abac-spring-boot,rsql-abac-spring-boot-starter -am install
cd blog-demo && mvn test
```

Versions: Java 17, Spring Boot 4.2.0, Spring Security 7, `rsql-jpa` 7.0.3, `rsql-inmemory-filter` 1.0.0.

## Core

`core-abac-spring-boot` contains the shared parts used by the starter:

- `AbacPermissionEvaluator` — the entry point for access checks; selects the entity provider and calls `PolicyEnforcement`.
- `DomainObjectResilver` — loads the object to check: by `{id}` through `EntityAbacInfoProvider`, or from the request body (the body is read from a cache, see `CachedBodyHttpServletRequestFilter`).
- `EntityAbacInfoProvider` — an interface the application implements for each entity: how to load it by id and how to build it from the body. There must be exactly one provider per entity in the context.
- `RsqlFilterContextHolder` — policy conditions for a list, stored in a `ThreadLocal`. Cleared after each request by the starter's `RsqlFilterContextCleanupFilter`.
- `JpaAbacRepositoryImpl` — the base repository class: adds the policy conditions to the user's RSQL filter, policies joined with `OR` and the result joined with `AND` to the filter.

Details and examples are in the starter README and in the [demo](blog-demo/README.md).
