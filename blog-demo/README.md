# blog-demo

🇬🇧 **English** · 🇷🇺 [Русский](README.ru.md)

A demo blog service that shows all the features of `rsql-abac-spring-boot-starter`:

- access policies are written in RSQL and work **both in memory** (checking one post) **and in the database** (filtering lists);
- API access rules are set in `spring.security.abac.access-control`, without SpEL;
- the `${subject.username}` placeholder in policies;
- list filtering through `JpaAbacRepositoryImpl` together with the user's RSQL filter.

## Contents

1. [Domain](#1-domain)
2. [Roles and statuses](#2-roles-and-statuses)
3. [Access rules](#3-access-rules)
4. [API](#4-api)
5. [Running](#5-running)
6. [Tests](#6-tests)
7. [Project structure](#7-project-structure)

## 1. Domain

- **User** (`AppUser`) — a name. A user can be an author of posts and an administrator of categories.
- **Category** (`Category`) — a code and a name. A category has **administrators** (a set of users). Category administrators moderate its posts.
- **Post** (`Post`) — a title, content, status, category and author. The author is set automatically (auditing, `@CreatedBy`) and never changes.

The blog rules:

- **any** user can read posts, but a draft is visible only to its author and to the administrators of the post's category;
- an author creates a post **in draft status** (`DRAFT`);
- an author edits **only their own** posts;
- a category administrator moves a post **from draft** to `PUBLISHED`, and only for posts of **their own** categories;
- a published post cannot be published again.

## 2. Roles and statuses

Roles are carried in the token (the `roles` field). Policies compare them through `subject.roles`.

| Role | Who | What they can do |
|---|---|---|
| `READER` | reader | sees published posts |
| `WRITER` | author | creates drafts, sees and edits their own posts in any status |
| `ADMIN` | category administrator | sees posts of their categories, publishes drafts of their categories |

One user can have several roles. The `ADMIN` role alone grants no rights over categories: access to a category is defined by its list of administrators.

Post statuses: `DRAFT` (a draft, the default on creation) and `PUBLISHED` (published).

## 3. Access rules

Access is decided on two levels.

**Level 1 — `access-control`** (`application.yaml`): who may call an endpoint at all, and under which operation (`action`) the policies are checked.

| Method and path | Roles | `action` | `resource-type` |
|---|---|---|---|
| `GET /api/v1/posts` | READER, WRITER, ADMIN | `READ_POST` | — (list) |
| `GET /api/v1/posts/{id}` | READER, WRITER, ADMIN | `READ_POST` | `Post` |
| `POST /api/v1/posts` | WRITER | `CREATE_POST` | `Post` (body check: `status`) |
| `POST /api/v1/posts/search` | READER, WRITER, ADMIN | `READ_POST` | — (list, `collection: true`) |
| `GET /api/v1/drafts?category=…` | ADMIN | `READ_DRAFT` | — (list, parameter `category`) |
| `PUT /api/v1/posts/{id}` | WRITER, ADMIN | `UPDATE_POST` | `Post` |
| `POST /api/v1/posts/{id}/publish` | ADMIN | `PUBLISH_POST` | `Post` |

Everything not described in the table, and every endpoint without a suitable role, is closed (`403`).

**Level 2 — policies** (`policy.yaml`): what exactly may be done with a specific post.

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

How to read a rule: `target` selects which rules apply to the current user and operation; `condition` describes the posts the rule allows. Access is granted if at least one matching rule allows it.

### What happens on a request

- **Single post** (`GET`, `PUT`, `publish` with `{id}`): the post is loaded by the id from the path through `PostAbacInfoProvider`, and its representation (`status`, `createdBy`, `category.code`, `category.admins`) is passed to the check. The `condition` is evaluated.
- **List** (`GET /api/v1/posts`): no post is loaded. The conditions of all applicable rules are added to the SQL through **OR**, and the user's `filter` through **AND**. So an author sees their own drafts and published posts in one query, without loading all posts into memory.
- **Creation** (`POST /api/v1/posts`): only the `WRITER` role is checked in advance; the body is then checked by the policy on `status`. The author is always the current user, and the status is set by the service.

### Limitations to be aware of

- The `createdBy` field comes from auditing (the current user); the client cannot set it.
- A published post cannot be published again: the `PUBLISH_POST` policy requires `status=='DRAFT'`, and a repeated attempt gets `403`.
- If a category has no administrators, its drafts are visible only to their authors: the administrator rule matches nobody, while the author rule works regardless of the category.

## 4. API

All requests except `sign-in` require the header `Authorization: Bearer <token>`.

| Method and path | Purpose | Success | Failure |
|---|---|---|---|
| `POST /api/v1/sign-in` | get a token | `200`, token string | — |
| `POST /api/v1/posts/search` | search with RSQL in the body `{filter, sort, page, size}` | `200`, array of posts | `403` without a role |
| `GET /api/v1/drafts?category=…` | drafts of a category the caller administers | `200`, array of drafts | `403` without the parameter or for a foreign category |
| `POST /api/v1/posts` | create a draft; the body is checked by `status` | `200`, post in `DRAFT` | `403` without the `WRITER` role or a body with `status` other than `DRAFT`; `404` unknown category |
| `GET /api/v1/posts` | list (`filter`, `sort`, `page`, `size`) | `200`, array of posts | `403` without a suitable role |
| `GET /api/v1/posts/{id}` | one post | `200` | `403` if the policy does not allow it |
| `PUT /api/v1/posts/{id}` | change your own post | `200` | `403` someone else's post |
| `POST /api/v1/posts/{id}/publish` | publish a draft | `200`, `PUBLISHED` | `403` not an administrator of the category, or already published |

The post in a response has the form `{"id", "title", "content", "status", "category", "createdBy"}`.

List parameters: `filter` — RSQL over posts (fields `status`, `category.code`, `createdBy`); `sort` — for example `id,desc`; `page` and `size` — pagination. The names `categoryCode` and `author` also work in `filter`: they are mapped to `category.code` and `createdBy`.

### Examples (curl)

```bash
B=http://localhost:8080

# 1. Tokens (demo: any login with any roles gets a token)
W=$(curl -s -X POST $B/api/v1/sign-in -H 'Content-Type: application/json' \
  -d '{"username":"alice","roles":["WRITER"]}')
R=$(curl -s -X POST $B/api/v1/sign-in -H 'Content-Type: application/json' \
  -d '{"username":"reader","roles":["READER"]}')
A=$(curl -s -X POST $B/api/v1/sign-in -H 'Content-Type: application/json' \
  -d '{"username":"dana","roles":["ADMIN"]}')

# 2. The author creates a draft in category news (needs blog.demo-data.enabled=true)
curl -s -X POST $B/api/v1/posts -H "Authorization: Bearer $W" -H 'Content-Type: application/json' \
  -d '{"title":"Hello","content":"World","categoryCode":"news"}'
# -> {"id":1,"title":"Hello","content":"World","status":"DRAFT","category":"news","createdBy":"alice"}

# 3. The reader does not see the draft
curl -s -o /dev/null -w '%{http_code}\n' $B/api/v1/posts/1 -H "Authorization: Bearer $R"   # 403

# 4. The category administrator publishes it
curl -s -X POST $B/api/v1/posts/1/publish -H "Authorization: Bearer $A"                    # 200, PUBLISHED

# 5. Now the reader sees the post
curl -s -o /dev/null -w '%{http_code}\n' $B/api/v1/posts/1 -H "Authorization: Bearer $R"   # 200

# 6. A list with the user's filter (policies are added automatically)
curl -s "$B/api/v1/posts?filter=category.code=='news';status=='PUBLISHED'&sort=id,desc" \
  -H "Authorization: Bearer $R"
```

### New requests: body, search and query parameter

```bash
# 7. Creation with a body check: a published body is denied by the policy
curl -s -o /dev/null -w '%{http_code}\n' -X POST $B/api/v1/posts -H "Authorization: Bearer $W" \
  -H 'Content-Type: application/json' \
  -d '{"title":"x","content":"y","categoryCode":"news","status":"PUBLISHED"}'   # 403

# 8. Search: the RSQL from the body goes to the database together with the user's policies
curl -s -X POST $B/api/v1/posts/search -H "Authorization: Bearer $A" -H 'Content-Type: application/json' \
  -d '{"filter":"category.code==\"news\";title==\"Hello\"","sort":"id,desc"}'

# 9. Drafts of a category from a query parameter: the policy checks that the admin administers the category
curl -s "$B/api/v1/drafts?category=news" -H "Authorization: Bearer $A"                      # 200, list
curl -s -o /dev/null -w '%{http_code}\n' "$B/api/v1/drafts" -H "Authorization: Bearer $A"    # 403, no parameter
```

The status `401` is not used by the API: an anonymous request gets `403`, because every route except `sign-in` and the public ones is closed by the `denyAll` rule.

## 5. Running

Requirements: JDK 17+, Maven 3.9+. The `rsql-abac-spring-boot-starter` and `core-abac-spring-boot` modules must be installed into the local repository (see the starter README, section "Installation").

**With H2 (the default, no external database):**

```bash
cd blog-demo
mvn spring-boot:run -Dspring-boot.run.arguments=--blog.demo-data.enabled=true
```

`blog.demo-data.enabled=true` creates the category `news` with the administrator `dana` for manual checks. Without this flag the database is empty.

**With PostgreSQL:**

```bash
docker compose up -d                       # PostgreSQL 16 on port 25433
mvn spring-boot:run -Dspring-boot.run.profiles=postgres
```

The `postgres` profile sets `spring.datasource` (file `application-postgres.yaml`). Hibernate creates the schema (`ddl-auto: create-drop`) — acceptable for a demo; use migrations in a real environment.

**JWT signing key.** `application.yaml` contains a demonstration key, which is public in this repository. Set your own through the `JWT_SIGN_KEY` environment variable (base64, at least 64 bytes for HS512).

The application listens on port `8080`. The API documentation is available without a token: Swagger UI at `http://localhost:8080/swagger-ui/index.html`, the OpenAPI specification at `http://localhost:8080/v3/api-docs` (the paths are opened through `public-endpoints`).

## 6. Tests

```bash
cd blog-demo
mvn test
```

| Class | What it checks |
|---|---|
| `BlogApplicationTests` | the context starts |
| `CategoryAdminsTest` | the link between a category and its administrators; filter by `admins.username` |
| `PostTest` | a new post is a draft; the author is set by auditing |
| `PostRsqlFilterTest` | RSQL filters work in the database, including through the administrators relation |
| `BlogPolicyTest` | policies in memory on posts (reader, author, admin) |
| `BlogPolicyDatabaseTest` | policies in the database on lists: reader, author, category admin |
| `PostApiTest` | API: creation, reader denied, list, author denied publishing, `404` |
| `CategoryAdminScenariosTest` | an admin publishes their own category; a foreign one is denied; republishing is denied |
| `CreateBodyCheckTest` | the body on creation is checked by the policy: a draft is created, a published body gets `403` |
| `SearchByBodyTest` | the RSQL from the body and the user's policies run together in the database |
| `DraftsByQueryParamTest` | the `category` query parameter affects both the selection and the access; without it — `403` |
| `AuthorAndReaderScenariosTest` | editing only one's own post; a draft is hidden from the reader; a post without admins is visible to its author |

33 tests in total. Each test creates its own data (unique category codes and names), so the tests do not depend on order.

## 7. Project structure

| Path | Contents |
|---|---|
| `domain/` | entities `AppUser`, `Category`, `Post`, the `PostStatus` enum |
| `repository/` | repositories; `PostRepository` extends `JpaAbacRepository` |
| `service/PostService` | creating a draft, editing, publishing from draft |
| `api/` | `PostController`, `PostSearchController` (search by body), `DraftController` (drafts by parameter), `SignInController`, `ErrorHandler` |
| `security/` | `JwtService`, `BearerTokenFilter`, `PostAbacInfoProvider` (post fields: by `{id}` and from the body on creation) |
| `configuration/` | `SecurityConfiguration` (the chain), `JpaConfiguration` (`JpaAbacRepositoryImpl`), `DemoDataConfiguration` |
| `src/main/resources/application.yaml` | `access-control`, `public-endpoints`, H2 |
| `src/main/resources/policy.yaml` | the blog's policies |
| `docker-compose.yaml`, `application-postgres.yaml` | PostgreSQL as an option |
