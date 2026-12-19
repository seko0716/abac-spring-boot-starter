# Where the library takes request parameters for access checks

🇬🇧 **English** · 🇷🇺 [Русский](request-parameter-sources.ru.md)

This report describes which request data can be used in the policies of `rsql-abac-spring-boot-starter`, apart from the request body. For each source it gives an example, advantages, limitations and the status in the current version.

Verified against the code of `core-abac-spring-boot` and `rsql-abac-spring-boot-starter` (version 1.0.0) and the tests of the `blog-demo` application.

## Summary

| Source | Supported now | Where it is used |
|---|---|---|
| Request body (JSON) | yes, for POST creation without `{id}` | `core`: `DomainObjectResilver`; starter: `resolveCreate` |
| Path variable `{id}` | yes, for a single resource | starter: `RsqlAbacConfiguration.pathId` |
| Current user and roles | yes, always (`subject.username`, `subject.roles`) | `Subject` in policies |
| Request time | passed on, but policies do not use it | `AbacPermissionEvaluator` (core) |
| Query parameters | yes, through `${param.NAME}` in a policy | `RsqlPolicyEnforcement` (`environment.params`), `RsqlPlaceholders` |
| Headers | no | — |
| Cookies | no | — |
| Request attributes and HTTP method | not in policies | — |
| External services and the database | through your own `EntityAbacInfoProvider` | — |

## 1. Request body

**Example.** `EntityAbacInfoProvider.provide(ServletInputStream)` reads the JSON body and passes it to the policies as the resource. It is needed for checking creation, when the object does not yet exist in the database.

**Limitations.**
- A client can forge the body, so it must not be used for changing existing entities (as the `core` documentation says). The check runs against the entity from the database.
- In the starter, the body check for POST is implemented (`resolveCreate`) for rules without `{id}` that have a `resource-type`. The test `BodyCheckMvcTest` confirms that the body affects the decision. The blog demo checks creation by the `WRITER` role: the status and the author are set by the service, not by the client.
- The body is read through `CachedBodyHttpServletRequestWrapper`, which `CachedBodyHttpServletRequestFilter` adds for the paths from `access-control`.

**Status.** Supported for POST creation (a rule with `resource-type` and without `{id}`). Changing existing entities does not use the body.

## 2. Path variable `{id}`

**Example.** `PUT /api/v1/posts/{id}` with `resource-type: Post`. The starter extracts `id` with `PathPatternRequestMatcher` and calls `DomainObjectResilver.resolve(id, "Post")`, which returns the entity through `EntityAbacInfoProvider`.

**Advantages.** The most reliable source for changing and deleting: the entity comes from the database, not from the request. This is how `PostAbacInfoProvider` works in the blog demo.

**Limitations.**
- You cannot read `id` from `HttpServletRequest.getAttribute(URI_TEMPLATE_VARIABLES_ATTRIBUTE)` inside the security chain: Spring MVC sets that attribute later, in `DispatcherServlet`. The starter uses the endpoint matcher instead. This bug was found by the demo tests and fixed (`PathVariableResourceTest.readsIdFromEndpointPatternInsideSecurityChain`).
- Only a variable named `id` is supported.

**Status.** Supported.

## 3. Current user and roles

**Example.** `target: "subject.roles=='WRITER';action=='UPDATE_POST'"`, `condition: "createdBy==${subject.username}"`.

**Advantages.** Always available and does not require loading any data. The `${subject.username}` placeholder is escaped, so the name cannot change the condition.

**Limitations.** Roles are taken from `GrantedAuthority` as they are, without the `ROLE_` prefix: the demo puts roles into the token and creates a `SimpleGrantedAuthority` with the same value.

**Status.** Supported.

## 4. Request time

**What exists.** `core` (`AbacPermissionEvaluator`) puts `time` (`Instant.now()`) into `environment` and passes it to `PolicyEnforcement.check`.

**Limitation.** `RsqlPolicyEnforcement` ignores the `environment` argument. A condition such as "only during working hours" is not yet possible in policies.

**Status.** Passed on as `environment`, but not yet used in policies: `RsqlPolicyEnforcement` takes only the request parameters (`params`) from the environment. Time in conditions is a task for a future version.

## 5. Query parameters

**Status.** Supported through `${param.NAME}`: the value (the first one in the request) is escaped, `*` and `^` are forbidden, and the placeholder must not be quoted. If the parameter is not passed, the rule grants no access (fail-closed).

**Why this is safe.** The parameter becomes a **condition of the policy**, not a decision "by value" made on the client side: the policy itself decides which posts are available. For example, `GET /api/v1/drafts?category=news` returns drafts of `news` only to the administrator of `news`, and the check runs in the database together with the user's rights. The `filter` parameter remains the user's selection filter and does not affect access.

**Example (demo).** `GET /api/v1/drafts?category=sport` for the administrator of `news` returns an empty list: the policy does not give them the drafts of another category.

## 6. Headers and cookies

**Risk.** A client controls headers and cookies just as it controls the body. Using them as a source of an access decision without verifying a signature is dangerous. If a header carries user data, take it from a signed token (section 8).

**Status.** Not supported.

## 7. Request attributes and HTTP method

The starter reads `HttpServletRequest` only internally: for matching the endpoint and for `{id}`. Attributes and the method are not passed to policies. The method is already taken into account when choosing a rule (`method` and `endpoint` in `access-control`), so there is no need to pass it separately. If you need the request, you can get it through `RequestContextHolder` in your own `EntityAbacInfoProvider`.

**Status.** Not passed to policies.

## 8. Principal and token claims

**Example.** The blog demo puts `username` and `roles` into a JWT, and `BearerTokenFilter` creates an `Authentication` from them. Policies see them as `subject.username` and `subject.roles`.

**Advantages.** A signed source: without the key the client cannot change the roles. This is the safest way to pass user data.

**Limitation.** Only `username` and `roles` reach `Subject`. Other claims (for example `tenant`) require extending `Subject`, or reading from `Authentication` in your own provider.

**Status.** Supported for `username` and `roles`.

## 9. External services and the database

**How to do it.** Implement an `EntityAbacInfoProvider` that collects the needed data for the entity (including calls to an external service or extra database queries) and returns it as a `Map`. The policy works with that `Map`. The blog demo does this: `PostAbacInfoProvider` collects `category.admins` from the database.

**Limitations.**
- For lists the provider is not called: the condition goes into SQL. External data is not available in list conditions; everything a list needs must be in table columns that go into RSQL.
- Calling an external service on every request adds latency and a point of failure. Cache the result.

**Status.** Supported through your own `EntityAbacInfoProvider`; for lists, only table columns.

## Recommendations

1. Make access decisions about an entity from the database data (`{id}`) and from signed claims (`subject`), not from what the client sent.
2. For creation, check the body through the entity provider, but set the status and the author in the service, not from the body. For changing and deleting, check the entity by `{id}`.
3. For lists, keep the fields the policies need in the table: they must reach SQL.
4. Use query parameters only as a policy condition through `${param.NAME}`, not as a decision "by value" in code. Do not use headers and cookies as a source of an access decision.
