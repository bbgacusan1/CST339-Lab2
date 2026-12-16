# Chinook API - CST-339 Lab 6 (Paging, Filtering and Query DTOs)

A Spring Boot application with a REST API for Chinook albums and a Thymeleaf interface for user registration, login and user administration, secured with Spring Security.

Lab 6 pages and filters the album list and adds a read-only album summary query (artist name from a join, track count from an aggregate). The Lab 5 security rules still apply.

**Live app:** https://cst339-lab2-g206.onrender.com/

**API docs:** https://cst339-lab2-g206.onrender.com/swagger-ui.html (sign in first)

> The app runs on Render's free tier and sleeps after about 15 minutes without traffic. The first request after that can take 30-60 seconds.

## Tech stack

- Java 21, Spring Boot 4.1, Spring Security 7
- Spring Data JPA with PostgreSQL (Neon)
- Thymeleaf with the Spring Security dialect (`thymeleaf-extras-springsecurity6`), Bootstrap 5
- springdoc-openapi 3 (Swagger UI)
- Docker, deployed on Render

## Security features

| Feature | Where | What it does |
|---|---|---|
| `SecurityFilterChain` | `config/SecurityConfig.java` | One place for every access rule (see the table below). |
| Database users | `user/DatabaseUserDetailsService.java` | Spring Security loads accounts, roles and the enabled flag from the `users` table. |
| BCrypt passwords | `PasswordEncoder` bean in `SecurityConfig` | Passwords are hashed on registration, password change and admin bootstrap. Plain text is never stored. |
| Form login | `/login` | Login for the Thymeleaf pages. Failures redirect to `/login?error`, and logout to `/login?logout`. |
| HTTP Basic | `/api/**` | Login for Postman and Swagger. Missing or wrong credentials get `401`. |
| CSRF protection | All browser forms | Forms include a CSRF token. CSRF is ignored only for `/api/**`, which uses HTTP Basic, not cookies. |
| Role-based navbar | `templates/fragments/navbar.html` | `sec:authorize` shows Login/Register to visitors, account links to users, and User Administration only to admins. |
| Swagger requires sign-in | `SecurityConfig`, `config/OpenApiConfig.java` | Swagger UI and `/v3/api-docs` are for signed-in USER and ADMIN accounts only. The OpenAPI document also declares HTTP Basic, which adds an **Authorize** button. |
| Disabled accounts | `users.enabled` | Disabled users cannot log in through the form or HTTP Basic. |

## Access rules

| Route | Anonymous | USER | ADMIN |
|---|---|---|---|
| `/`, `/login`, `/register` | Allowed | Allowed | Allowed |
| `/swagger-ui.html`, `/v3/api-docs` | Redirect to `/login` (`401` for `/v3/api-docs`) | Allowed | Allowed |
| `/change-password` | Redirect to `/login` | Allowed | Allowed |
| `/admin/users/**` | Redirect to `/login` | `403 Forbidden` | Allowed |
| `GET /api/albums` (paging, sort, `title` filter), `GET /api/albums/{id}` | `401` | `200` | `200` |
| `GET /api/albums/summaries` (paging, `artistName` and `title` filters) | `401` | `200` | `200` |
| `POST /api/albums` | `401` | `403` | `201` |
| `PUT /api/albums/{id}` | `401` | `403` | `200` |
| `DELETE /api/albums/{id}` | `401` | `403` | `204` |
| `POST /api/albums/summaries` | `401` | `403` | `405` (read-only query) |

Any other HTTP method under `/api/**` (for example PATCH) is ADMIN only.

New accounts created through `/register` always get the `USER` role. Admins can change roles at `/admin/users`.

## Using the API

### Postman

Import `postman/Lab_5_Secured_API.postman_collection.json`. In the collection's **Variables** tab:

| Variable | Value |
|---|---|
| `baseUrl` | `http://localhost:8080`, or the Render URL |
| `userUsername` / `userPassword` | A USER account (for example one you registered) |
| `adminUsername` / `adminPassword` | The admin account |

Run the folders in order. Each request has a test that checks the expected status: anonymous gets 401, USER gets 200 on reads and 403 on writes, ADMIN gets full CRUD on an album it creates and then deletes, and a wrong password gets 401.

Do not commit real passwords into the collection.

### Swagger UI

Swagger requires login under the Lab 5 policy.

1. Sign in at `/login` with a USER or ADMIN account. You land on the home page.
2. Open `/swagger-ui.html` (or click **Open API Docs**). Signed-out visitors are redirected to `/login`.
3. Use **Try it out**. Requests run as the signed-in account: a USER can call every GET, and gets `403` on POST, PUT and DELETE. To test another role, sign out and sign in as that account.
4. For POST and PUT (ADMIN), use an existing artist, for example:

   ```json
   { "title": "Swagger Test Album", "artistId": 1 }
   ```

   An `artistId` that does not exist returns `409 Conflict`.

### Listing albums: `GET /api/albums` (Lab 6)

`GET /api/albums` returns one page of albums (`AlbumDto`: `albumId`, `title`, `artistId`), not the whole catalog. All parameters are optional.

| Parameter | Default | Meaning |
|---|---|---|
| `page` | `0` | Page number, starting at 0 |
| `size` | `20` | Albums per page |
| `sort` | none (database order) | `title`, `albumId` or `artistId`, optionally `,asc` or `,desc` |
| `title` | none (all albums) | Case-insensitive "contains" filter on the album title |

Examples:

- `GET /api/albums`: first 20 albums
- `GET /api/albums?page=1&size=20`: albums 21–40
- `GET /api/albums?page=0&size=20&sort=title`: top 20 by title (`size=50` for a top 50)
- `GET /api/albums?sort=title,desc`: reverse title order
- `GET /api/albums?title=greatest`: only albums whose title contains "greatest"
- `GET /api/albums?title=greatest&sort=title&size=5`: filter, sort and page together

The response is a Spring Data page. `content` holds the albums; `totalElements` is the full album count (347 in this database), or the number of matches when `title` is used, never just the page size. `number` is the current page and `size` the page size; `totalPages`, `first` and `last` help with navigation. A filter that matches nothing returns `200` with an empty page.

```json
{
  "content": [ { "albumId": 156, "title": "...And Justice For All", "artistId": 50 } ],
  "number": 0,
  "size": 1,
  "totalElements": 347,
  "totalPages": 347,
  "first": true,
  "last": false
}
```

**Swagger note:** Swagger shows the paging parameters as one object with `"sort": ["string"]`. `string` is only a placeholder and causes a 500 error (`No property 'string' found for type 'Album'`). Replace it with `"title"`, `"title,desc"`, or use `"sort": []`.

### Album summaries: `GET /api/albums/summaries` (Lab 6)

A read-only query that returns one row per album with the artist name (joined from `artist`), the number of tracks (counted from `track`) and the total playing time in milliseconds (summed from `track`, Honors). All parameters are optional.

| Parameter | Default | Meaning |
|---|---|---|
| `page` | `0` | Page number, starting at 0 |
| `size` | `20` | Rows per page |
| `sort` | `albumId` | `title` or `albumId`, optionally `,asc` or `,desc` |
| `artistName` | none (all artists) | Case-insensitive "contains" filter on the artist name |
| `title` | none (all albums) | Case-insensitive "contains" filter on the album title |

Examples:

- `GET /api/albums/summaries`: first 20 albums with artist name and track count
- `GET /api/albums/summaries?artistName=ac/dc`: AC/DC's 2 albums
- `GET /api/albums/summaries?artistName=ac/dc&title=let`: filters combine ("Let There Be Rock")
- `GET /api/albums/summaries?artistName=iron maiden&size=5&page=1`: second page of an artist's albums

```json
{
  "content": [
    { "albumId": 1, "title": "For Those About To Rock We Salute You", "artistName": "AC/DC", "trackCount": 10 },
    { "albumId": 4, "title": "Let There Be Rock", "artistName": "AC/DC", "trackCount": 8 }
  ],
  "number": 0,
  "size": 20,
  "totalElements": 2,
  "totalPages": 1
}
```

- Each row also has `totalMilliseconds` (Honors), left out of the sample above: the sum of the album's track lengths, from `SUM(milliseconds)` in the same grouped query. Divide by 60000 for minutes.
- `trackCount` and `totalMilliseconds` are `0` for an album with no tracks (the query uses a `LEFT JOIN`).
- `totalElements` counts albums, not tracks, and is the number of matches when a filter is used.
- Filtering, the join and the count all run in one database query per page (`AlbumRepository.findSummaries`).
- Artist and track are mapped only for this query. There is no `/api/artists` or `/api/tracks`.

### Album messages

| Type | Used for | Shape |
|---|---|---|
| `Album` (entity) | Persistence, matches the `album` table | Never returned as JSON |
| `AlbumDto` (record) | Create, update, get by id, the paged list | `albumId`, `title`, `artistId` |
| `AlbumSummary` (record) | The summaries query (join and aggregates) | `albumId`, `title`, `artistName`, `trackCount`, `totalMilliseconds` |

POST and PUT keep sending `artistId`, so `artistName`, `trackCount` and `totalMilliseconds` live only on the query record.

## Environment variables

| Variable | Required | Purpose |
|---|---|---|
| `DB_PASSWORD` | Yes | Neon database password |
| `ADMIN_INITIAL_PASSWORD` | Only to create the first admin | If no admin exists at startup, an `admin` account is created with this password (BCrypt-hashed) and must change it at first login |
| `PORT` | No | Server port, default `8080`. Render sets this automatically |
| `SHOW_SQL` | No | Set to `true` to log SQL statements. Default `false` |

Never commit real passwords.

App login accounts (the `users` table, for example `admin`) are not the database password. `DB_PASSWORD` is only for the PostgreSQL connection and is never stored in `application.properties`.

## Running locally

1. Run `sql_scripts/users.sql` against the database. It creates the `users` table and seeds an `admin` account with a BCrypt hash.
2. Set the environment variables above.
3. Start the application:

   ```
   .\mvnw.cmd spring-boot:run
   ```

4. Open http://localhost:8080.

## Tests

```
.\mvnw.cmd test
```

**191 tests, 0 failures.** Most tests connect to the configured database, so `DB_PASSWORD` must be set. Integration tests run in a transaction that is rolled back.

| Test class | Covers |
|---|---|
| `config/SecurityAccessMatrixTests` | 43 route and role combinations from the access rules table, including the Lab 6 query GETs and Swagger sign-in |
| `config/SecurityBehaviorIntegrationTests` | Logout, CSRF on forms vs. the API, disabled accounts over HTTP Basic, full CRUD with real Basic credentials, hashed passwords on registration |
| `config/PasswordEncoderTests` | BCrypt hashing, matching and salting |
| `config/OpenApiDocsIntegrationTests` | Docs require sign-in, the HTTP Basic scheme, documented 401/403 responses, and the summaries endpoint, its filters and the `AlbumSummary` schema (no artist or track API) |
| `album/AlbumSecurityIntegrationTests` | USER read-only (including summaries) and ADMIN-only writes on the album API |
| `album/AlbumIntegrationTests` | Album CRUD, paging and sort, title filter, summaries with artist name and track count, artist filter, no `/api/artists` or `/api/tracks` |
| `album/AlbumRepositoryTests` | Paging, title filter, the summaries join and its filters, and track counts checked against a SQL `COUNT` in the database |
| `album/AlbumServiceTests` | Paging and filters passed to the repository with a stubbed repository (no database) |
| `album/AlbumControllerSliceTests` | Web-layer slice with a stubbed service (no database): Page JSON, default size 20, filters, summary fields, anonymous 401 |
| `album/AlbumDtoTests` | Entity to CRUD DTO mapping |
| `user/LoginIntegrationTests` | Form login success and failure, disabled users, password change |
| `user/RegistrationIntegrationTests`, `UserServiceTests` | Registration rules and encoded password storage |
| `user/UserAdminIntegrationTests` | Admin pages, plus 403 for USER and redirect for anonymous |
| `user/DatabaseUserDetailsServiceTests`, `AdminBootstrapInitializerTests` | Loading users for Spring Security and creating the first admin |
| `home/NavigationIntegrationTests`, `HomePageIntegrationTests` | Navbar links per role and the home page |

## Deploying to Render

The repository includes a multi-stage `Dockerfile`: Maven builds the jar, then a Java 21 JRE image runs it. Tests are skipped during the image build because they need the database.

1. In Render, choose **New > Web Service** and connect this GitHub repository (branch `main`).
2. Select **Docker** as the runtime. Render detects the `Dockerfile`.
3. Add the environment variable `DB_PASSWORD`. Do not set `PORT`. `ADMIN_INITIAL_PASSWORD` is only needed if the database has no admin yet.
4. Set the health check path to `/`.
5. Deploy. Every push to `main` redeploys automatically.

Render terminates HTTPS at its proxy. `server.forward-headers-strategy=framework` makes Spring trust the `X-Forwarded-*` headers, so login redirects and the Swagger server URL use `https`.

## Lab 5 branches and pull requests

| # | Branch | Pull request |
|---|---|---|
| 1 | `bgacusan-spring-security-dependency` | [#23](https://github.com/bbgacusan1/CST339-Lab2/pull/23) Add Spring Security dependency |
| 2 | `bgacusan-security-filter-chain` | [#24](https://github.com/bbgacusan1/CST339-Lab2/pull/24) Configure the SecurityFilterChain |
| 3 | `bgacusan-user-details-service` | [#25](https://github.com/bbgacusan1/CST339-Lab2/pull/25) Load users from the database |
| 4 | `bgacusan-bcrypt-authentication` | [#26](https://github.com/bbgacusan1/CST339-Lab2/pull/26) BCrypt and database authentication |
| 5 | `bgacusan-encode-registration` | [#27](https://github.com/bbgacusan1/CST339-Lab2/pull/27) Encode passwords on registration |
| 6 | `bgacusan-admin-role` | [#28](https://github.com/bbgacusan1/CST339-Lab2/pull/28) Restrict admin pages and role-based navbar |
| 7 | `bgacusan-rest-rules` | [#29](https://github.com/bbgacusan1/CST339-Lab2/pull/29) REST rules by HTTP method |
| 8 | `bgacusan-swagger-security` | [#30](https://github.com/bbgacusan1/CST339-Lab2/pull/30) Swagger HTTP Basic security scheme |
| 9 | `bgacusan-security-tests` | [#31](https://github.com/bbgacusan1/CST339-Lab2/pull/31) Security integration tests |
| 10 | `bgacusan-render-deploy` | [#32](https://github.com/bbgacusan1/CST339-Lab2/pull/32) Deploy to Render and update README |

## Lab 6 branches and pull requests

| # | Branch | Pull request |
|---|---|---|
| 1 | `feature/lab6-pr01-page-albums` | [#33](https://github.com/bbgacusan1/CST339-Lab2/pull/33) Page the album collection |
| 2 | `feature/lab6-pr02-filter-title` | [#34](https://github.com/bbgacusan1/CST339-Lab2/pull/34) Filter albums by title |
| 3 | `feature/lab6-pr03-album-summaries` | [#35](https://github.com/bbgacusan1/CST339-Lab2/pull/35) Join artist name into album summaries |
| 4 | `feature/lab6-pr04-filter-artist` | [#36](https://github.com/bbgacusan1/CST339-Lab2/pull/36) Filter album summaries by artist name |
| 5 | `feature/lab6-pr05-track-count` | [#37](https://github.com/bbgacusan1/CST339-Lab2/pull/37) Add track count to album summaries |
| 6 | `feature/lab6-pr06-query-tests` | [#38](https://github.com/bbgacusan1/CST339-Lab2/pull/38) Prove queries and keep Lab 5 security |
| 7 | `feature/lab6-pr07-document-queries` | [#39](https://github.com/bbgacusan1/CST339-Lab2/pull/39) Document the query API and require login for Swagger |
| Honors | `feature/lab6-honors-total-duration` | [#40](https://github.com/bbgacusan1/CST339-Lab2/pull/40) Total duration on album summaries |

## AI references

This lab was completed with help from **Claude Code** (Anthropic, Claude Opus model), used in the Claude desktop app.

How it was used:

- **Planning and explanations:** breaking the lab into ten branches and explaining Spring Security concepts (the filter chain, `UserDetailsService`, BCrypt, CSRF, form login vs. HTTP Basic, 401 vs. 403).
- **Code:** in early branches it gave hints and reviewed code I wrote. In later branches it provided or wrote code that I reviewed, ran and tested.
- **Tests:** it wrote and updated most test classes, and diagnosed failures (for example, missing CSRF tokens, missing `Accept: text/html` headers, and a 406 on `/v3/api-docs`).
- **Reviews:** it checked each branch before commit and suggested commit messages and PR descriptions.
- **Documentation:** it drafted this README and the Postman collection.

All code was run, tested manually (browser, Postman and Swagger UI) and committed by me.

**Lab 6** (December 13–16, 2026) used Claude Code (Anthropic, Claude Opus 5.5) in the same way: it summarized the lab document, planned the seven branches, provided the paging, filter, join and aggregate code that I pasted in, wrote most of the tests and this README update, and reviewed each branch before I committed. I ran the tests and the manual checks for every branch, fixed my own paste mistakes it found (unsaved files, a duplicate `@Query`), did the break-and-fix exercise in Branch 6, and chose to make Swagger require login in Branch 7.
