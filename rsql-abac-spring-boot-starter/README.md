# rsql-abac-spring-boot-starter

🇬🇧 **English** · 🇷🇺 [Русский](README.ru.md)

An ABAC starter for Spring Boot in which **policies are written in RSQL**. The same condition is used in two places:

- **in memory** — checking access to a single object (library `rsql-inmemory-filter`, module `rsql-inmemory`);
- **in the database** — filtering lists through `rsql-jpa` (`JpaAbacRepositoryImpl` from the `core-abac-spring-boot` module).

So a rule such as "an author sees their own drafts" is written once, and the list from the database and the check of one post never disagree.

The module does not use SpEL: policy expressions are RSQL, including for the in-memory check.

## Contents

1. [Installation](#1-installation)
2. [Quick start](#2-quick-start)
3. [Configuration](#3-configuration)
4. [Policy format](#4-policy-format)
5. [Placeholders](#5-placeholders)
6. [Check modes](#6-check-modes)
7. [RSQL limitations](#7-rsql-limitations)
8. [Errors and diagnostics](#8-errors-and-diagnostics)
9. [Structure](#9-structure)

## 1. Installation

The module depends on `core-abac-spring-boot` and `rsql-inmemory-filter` (version 1.0.0). Both must be installed into the local repository:

```bash
cd rsql-inmemory && mvn clean install
cd ../abac-spring-boot-starter
mvn -pl core-abac-spring-boot,rsql-abac-spring-boot-starter -am install -DskipTests
```

Application dependency:

```xml
<dependency>
    <groupId>ru.seko0716</groupId>
    <artifactId>rsql-abac-spring-boot-starter</artifactId>
    <version>1.0.0</version>
</dependency>
```

Requirements: Java 17+, Spring Boot 4.2.x, Spring Security 7. Filtering lists in the database needs `rsql-jpa` (it is pulled in through `core-abac-spring-boot`) and a JPA repository that extends `JpaAbacRepositoryImpl`.

Auto-configuration is registered in `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`: `ru.seko0716.abac.rsql.security.policy.configuration.RsqlAbacConfiguration`.

## 2. Quick start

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

## 3. Configuration

All properties live under the prefix `spring.security.abac`.

| Property | Type | Description |
|---|---|---|
| `public-endpoints` | list of paths | Available without authentication. The `**` wildcard is supported. |
| `access-control` | list of rules | Access rules for the API, see below. |
| `policy-provider.file.path` | string | Path to the YAML file with policies: a plain path, `classpath:` or `file:`. Required when there are rules with `action`. |

An `access-control` item:

| Field | Required | Description |
|---|---|---|
| `method` | yes | HTTP method: `GET`, `POST`, `PUT`, `DELETE`. |
| `endpoint` | yes | Path pattern, for example `/api/v1/posts/{id}`. |
| `roles` | no* | Comma-separated roles. Special values `PERMIT_ALL` (open to everyone) and `DENY_ALL` (closed to everyone). |
| `action` | no* | Operation name that policies receive as `action`, for example `UPDATE_POST`. |
| `resource-type` | for `{id}` and for body-based creation | Entity name used to pick the provider (`EntityAbacInfoProvider`), for example `Post`. With `{id}` the entity is loaded by id; without `{id}` (POST) it is built from the request body. |
| `collection` | no | `true` — the rule works as a list: its conditions go into SQL. Needed for a POST search with RSQL in the body. GET without `{id}` is a list by default. |
| `manager-application-option` | no | `ALL_OF` (default) — both roles and policy are required; `ANY_OF` — one of them is enough. |

\* At least one of `roles` or `action` is required. A rule without both is rejected at startup.

**Strict property checking.** Unknown fields under `spring.security.abac` make the application fail to start. This is deliberate: if an old `expression` or `rsqlCondition` field were ignored, the rule would silently stop working. The error names the field.

The security chain the starter creates is stateless (no sessions), has CSRF disabled and applies the rules in this order:
1. `public-endpoints` — `permitAll`;
2. `access-control` — in declaration order;
3. everything else — `denyAll`.

An application's own `SecurityFilterChain` replaces this chain (the bean is `@ConditionalOnMissingBean`).

## 4. Policy format

The policy file is a YAML list of rules:

```yaml
- name: "Name"
  description: "Description"
  target: "subject.roles=='WRITER';action=='UPDATE_POST'"
  condition: "createdBy==${subject.username}"
```

| Field | Required | Description |
|---|---|---|
| `name` | yes | Rule name; it appears in logs and errors. |
| `description` | no | Free text. |
| `target` | no | RSQL that selects the rules applicable to the current user and operation. Empty — always applicable. |
| `condition` | no | RSQL that describes the allowed resources. Empty — allows any resource. |

Properties available in the expressions:

- in `target`: `subject.username`, `subject.roles` (a collection of strings), `action` (the operation name);
- in `condition`: fields of the resource — the entity returned by `EntityAbacInfoProvider`, or a `Map`.

**The `rsqlCondition` field has been removed.** The condition for the database and for memory is now the same `condition` field.

Unknown fields (including `rsqlCondition`) and syntactically invalid RSQL are rejected when the application starts.

## 5. Placeholders

`${subject.username}` can be used in `target` and `condition`. It is replaced with a **quoted value**:

```text
createdBy==${subject.username}      →  createdBy=='alice'
```

Protection against injection:

- the value is escaped: `'` and `\` become `\'` and `\\`, so the name `O'Neil` stays one literal;
- `*` and `^` in the user name are forbidden: otherwise the name would act as a wildcard (`*` matches any string);
- the placeholder must not be quoted: `createdBy=='${subject.username}'` is rejected, because the starter adds the quotes itself;
- an unknown variable (for example `${subject.password}`) is an error at startup;
- an empty user name with a placeholder is an error, not an empty string in the condition.

### Query parameters: `${param.NAME}`

The first query parameter named `NAME` can be used in `target` and `condition`:

```yaml
- name: "Admins read drafts of the requested category"
  target: "subject.roles=='ADMIN';action=='READ_DRAFT'"
  condition: "status=='DRAFT';category.code==${param.category}"
```

`GET /api/v1/drafts?category=news` gives `category.code=='news'`. The protection is the same as for `${subject.username}`: the value is escaped, `*` and `^` are forbidden, and the placeholder must not be quoted.

If the parameter is not passed, the rule **grants no access**: for a single resource it does not match, for a list it adds no condition (fail-closed). The values are read from the request on every check, not from a cache.

### Sources of request data

| Source | How it reaches the check | Where it is used in a policy |
|---|---|---|
| Path variable `{id}` | the entity is loaded through `EntityAbacInfoProvider` by `resource-type` | fields of the entity (`status`, `createdBy`, …) |
| Request body | on creation (a rule without `{id}` with `resource-type`) — through `EntityAbacInfoProvider.provide(ServletInputStream)` | fields of the body |
| Body with RSQL | a rule with `collection: true` — the conditions go into SQL | `condition` goes into the database filter |
| Query parameter | first value, through `${param.NAME}` | `target`, `condition`, SQL |
| Current user | `subject.username`, `subject.roles` | `target`, `condition` |

Clients can forge the body, so changing an existing entity is checked by `{id}`, and creation uses the body only for the fields the policy checks (for example `status`). The author is never taken from the body: it is always the current user.

## 6. Check modes

The mode is chosen by the type of the resource passed to the check.

**Single resource** (GET/PUT/DELETE with `{id}`): the resource is loaded through `EntityAbacInfoProvider` by `resource-type` and the id from the path. Access is granted if the `condition` of at least one applicable rule matches. Example: `PUT /api/v1/posts/42` checks the `condition` against post 42.

**List** (GET without `{id}`): the resource is not loaded. Access is granted if at least one applicable rule exists. The conditions of all applicable rules are stored in `RsqlFilterContextHolder` and combined with **OR** in the database query. So an author sees their own drafts and published posts in one query.

Repositories filter through `JpaAbacRepositoryImpl`: it combines the policy conditions with the user's `filter` using AND.

An error while evaluating a rule (for example a missing field in the resource) is treated as "the rule did not match". Access is denied by default.

**Creation** (POST without `{id}` and with `resource-type`): the resource is built from the request body through `EntityAbacInfoProvider.provide(ServletInputStream)`, and the rules' `condition` applies to it. Example: a draft is allowed, a body with `status=PUBLISHED` gets `403`. The body is read from a cache, so the controller receives it unchanged. Clients can forge the body, so changing an existing entity is checked by `{id}`, not by the body.

## 7. RSQL limitations

Expressions are parsed by the same parser as in `rsql-inmemory`, so its operator set applies: `==`, `!=`, `=gt=`, `=ge=`, `=lt=`, `=le=`, `=in=`, `=out=`, `=like=`, `=ilike=`, `=na=`, `=nn=` and others.

- `;` and `and` mean AND, `,` and `or` mean OR, parentheses group;
- `*` and `^` in `==` act as wildcards (they are turned off by `strictEquality(true)` in `RSQLInMemoryFilter.builder()`; the starter leaves this flag off).

How memory differs from SQL is described in the [`rsql-inmemory` guide](https://github.com/seko0716/rsql-inmemory/blob/main/docs/en/guide.md). Two differences matter for policy conditions: strings are compared with `String.compareTo`, not with the database collation; and `null` in a comparison means "no match" for every operator except `=na=` and `=nn=`.

## 8. Errors and diagnostics

| Message | Cause |
|---|---|
| `Failed to bind properties under 'spring.security.abac'`, the cause names the field | `expression` is still in `access-control` |
| `cannot read policy file …: … rsqlCondition …` | `rsqlCondition` is still in a policy |
| `invalid policy '…'` | syntactically invalid RSQL in `target` or `condition` |
| `unknown placeholder ${…}` | unknown variable in a policy |
| `username must not contain RSQL wildcards` | the user name contains `*` or `^` |
| `access-control … has neither roles nor action` | a rule without `roles` and `action` |
| `access-control … needs resource-type` | loading by `{id}` without `resource-type` |
| `Duplicate key Draft` at startup | two `EntityAbacInfoProvider` beans with the same `entity()` in the context; entity names must be unique |
| `query parameter 'NAME' is required by the policy` | a rule uses `${param.NAME}` and the request did not pass it (the rule grants no access) |

Errors while evaluating rules are logged at `INFO` level and treated as "did not match".

**Limitation.** One entity — one `EntityAbacInfoProvider` in the context: the map "entity name → provider" must be unambiguous.

## 9. Structure

| Class | Purpose |
|---|---|
| `RsqlAbacConfiguration` | auto-configuration: beans, security chain, cleanup filter |
| `RsqlAbacProperties` | strict binding of `spring.security.abac` |
| `RsqlPolicyProvider` | reads and validates the YAML policies, in-memory cache |
| `RsqlPolicyRule` | a rule: `appliesTo`, `allows`, `rsqlFor`, `validate` |
| `RsqlPolicyEnforcement` | the `PolicyEnforcement` from `core`: single-resource and list modes |
| `RsqlPlaceholders` | substitution of `${subject.username}` with escaping |
| `RsqlAccessControlConfigurer` | applies `public-endpoints` and `access-control` to `HttpSecurity` |
| `RsqlAccessControlManagers` | builds the `AuthorizationManager` for one rule |
| `RsqlAbacAuthorizationManager` | checks one rule for the current user |
| `RsqlFilterContextCleanupFilter` | clears `RsqlFilterContextHolder` after the request |

**Fix relative to `core`.** In `core`, `RsqlFilterContextHolder.clearRsqlContext()` is never called, so the filters of one request could reach the next request handled by the same thread. In this starter, `RsqlFilterContextCleanupFilter` clears the context in a `finally` block. `core` itself was not changed.
