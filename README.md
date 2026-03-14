# api-tests

Generic, API-agnostic test suite built with **Java 25 · Gradle 9.3 · Cucumber 7 · REST Assured 5**.

Designed to test any REST API without modifying Java code — add a feature file and run.

---

## Stack

| Tool | Purpose |
|---|---|
| [Cucumber 7](https://cucumber.io/) | BDD feature files & step definitions |
| [REST Assured 5](https://rest-assured.io/) | HTTP client |
| [JUnit 5 Platform](https://junit.org/junit5/) | Test runner |
| [PicoContainer](https://picocontainer.com/) | Dependency injection (`ScenarioContext` per scenario) |
| [AssertJ](https://assertj.github.io/doc/) | Fluent assertions |
| [Jackson](https://github.com/FasterXML/jackson) | JSON parsing & dot-path extraction |
| [PostgreSQL JDBC](https://jdbc.postgresql.org/) | Direct DB seeding & assertions |
| [Log4j 2](https://logging.apache.org/log4j/2.x/) | Structured test logging |

---

## Project layout

```
src/test/
├── java/com/pumapunku/pet/test/
│   ├── context/
│   │   └── ScenarioContext.java      # Per-scenario shared state (headers, response, store)
│   ├── runner/
│   │   └── CucumberRunner.java       # JUnit Platform Suite entry point
│   ├── steps/
│   │   ├── CommonSteps.java          # All generic HTTP + assertion + DB steps
│   │   ├── AuthSteps.java            # JWT token assertions
│   │   └── CucumberHooks.java        # @Before / @After lifecycle (logging + DB cleanup)
│   └── util/
│       ├── DbHelper.java             # JDBC helper (execute SQL, query table)
│       ├── EnvConfig.java            # Loads environments/*.properties at startup
│       └── FixtureLoader.java        # Classpath → File resolver for uploads
└── resources/
    ├── environments/
    │   ├── local.properties          # Default environment
    │   ├── staging.properties
    │   └── production.properties
    ├── features/
    │   ├── 01_auth.feature
    │   ├── 02_pets.feature
    │   └── 03_refuges.feature
    ├── sql/
    │   └── README.md
    ├── cucumber.properties
    └── log4j2.xml
```

---

## Setup

### Prerequisites

- Java 25+
- Gradle 9.3+ (or use the included `./gradlew` wrapper)
- A running instance of the API under test
- PostgreSQL (only needed for DB seed/assertion steps)

### Environment configuration

Each environment has its own `.properties` file under `src/test/resources/environments/`.
Copy an existing one and fill in your values:

```properties
# environments/local.properties (default)
BASE_URL=http://localhost:8080

AUTH_TOKEN_FIELD=token          # dot-path to the token in the login response
AUTH_SCHEME=Bearer              # Bearer | Basic | ApiKey
AUTH_HEADER_NAME=Authorization  # header name (relevant for ApiKey scheme)

AUTH_USER=admin
AUTH_PASS=admin123

DB_URL=jdbc:postgresql://localhost:5432/mydb
DB_USER=postgres
DB_PASS=postgres
```

**`AUTH_TOKEN_FIELD`** supports dot notation for nested responses:

| Login response | `AUTH_TOKEN_FIELD` value |
|---|---|
| `{ "token": "..." }` | `token` |
| `{ "access_token": "..." }` | `access_token` |
| `{ "data": { "token": "..." } }` | `data.token` |
| `{ "auth": { "jwt": "..." } }` | `auth.jwt` |

---

## Running tests

```bash
# Run all scenarios against local environment (default)
./gradlew test

# Run against a different environment
./gradlew test -Penv=staging
./gradlew test -Penv=production

# Filter by tag
./gradlew test -Penv=staging -Dcucumber.filter.tags="@smoke"
./gradlew test -Dcucumber.filter.tags="@auth and @negative"
./gradlew test -Dcucumber.filter.tags="not @skip"

# Override a single property without changing the .properties file
./gradlew test -Penv=staging -DBASE_URL=https://custom-url.example.com
```

### Reports

After every run, HTML and JSON reports are generated at:
```
build/reports/cucumber/report.html
build/reports/cucumber/report.json
```

---

## Writing feature files

### Minimal feature skeleton

```gherkin
@my-api
Feature: My API
  Background:
    Given the API base URL is "{env}"
    And I authenticate and obtain an access token from "/auth/login" with:
      """
      {
        "username": "admin",
        "password": "admin123"
      }
      """
    And I set the Authorization header with the obtained token

  @smoke
  Scenario: Create a resource and retrieve it by id
    When I send a POST request to "/resource" with JSON body:
      """
      { "name": "Example" }
      """
    Then the response status code should be 201
    And  I store the "id" field from the response as "resourceId"
    When I send a GET request to "/resource/{resourceId}"
    Then the response status code should be 200
    And  the response should contain:
      """
      {
        "id":   "{uuid}",
        "name": "Example"
      }
      """
```

> **`"{env}"`** reads `BASE_URL` from the active environment file.
> Use a hard-coded URL only when you always target a single host.

---

## Step reference

### Environment & headers

```gherkin
Given the API base URL is "{env}"
Given the API base URL is "https://my-api.com"

Given I have the following headers:
  | header       | value            |
  | Accept       | application/json |
  | X-Request-Id | test-001         |

Given I remove the Authorization header
Given I clear all request headers
```

### Authentication

```gherkin
# Login and store the token (field path comes from AUTH_TOKEN_FIELD in env config)
Given I authenticate and obtain an access token from "/auth/login" with:
  """
  { "username": "admin", "password": "admin123" }
  """
And I set the Authorization header with the obtained token
```

### HTTP requests

```gherkin
# GET
When I send a GET request to "/users"
When I send a GET request to "/users/{userId}"
When I send a GET request to "/users" with query parameters:
  | status   | active |
  | pageSize | 10     |

# POST / PUT / PATCH with JSON body
When I send a POST request to "/users" with JSON body:
  """
  { "name": "John", "email": "john@example.com" }
  """
When I send a PUT request to "/users/{userId}" with JSON body:
  """
  { "name": "John Updated" }
  """

# POST / PUT with multipart form (for file uploads)
When I send a POST request to "/products" with multipart form:
  | key   | value                          | contentType |
  | data  | {"name":"Widget","price":9.99} | text/plain  |
  | image | /absolute/path/to/photo.jpg    | image/jpeg  |

# DELETE
When I send a DELETE request to "/users/{userId}"
```

### Storing and reusing values

```gherkin
# Store a root-level field
And I store the "id" field from the response as "userId"

# Store a nested field (dot notation)
And I store the "data.id"          field from the response as "userId"
And I store the "auth.accessToken" field from the response as "token"

# Use stored values in endpoint placeholders
When I send a GET request to "/users/{userId}"
When I send a DELETE request to "/orders/{orderId}"
```

### Response assertions

```gherkin
# Status and performance
Then the response status code should be 200
And  the response time should be less than 2000ms

# Headers
And the response header "X-Total-Count" should be present
And the response header "X-Total-Count" should be a positive number

# JSON body — strict exact match
# Every field in the template must exist in the response,
# and every field in the response must be declared in the template.
And the response should contain:
  """
  {
    "id":        "{uuid}",
    "createdAt": "{datetime}",
    "name":      "John",
    "role":      "ADMIN",
    "picture":   "{any}",
    "deletedAt": null
  }
  """
```

**Placeholders:**

| Placeholder | Validates |
|---|---|
| `"{uuid}"` | Any valid UUID (`xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx`) |
| `"{datetime}"` | Any ISO-8601 datetime (`2024-01-15T10:30:00...`) |
| `"{any}"` | Any non-null value |
| `null` | Field must be `null` |
| `"exact value"` | Exact string equality |

### Array assertions

```gherkin
# Size checks
Then the response array should have 3 items
Then the response array should have at least 1 item(s)

# Check a specific item by index (zero-based) — strict match
And the response array item 0 should contain:
  """
  {
    "id":   "{uuid}",
    "name": "John"
  }
  """

# Check at least one item matches — partial match (order-independent)
And the response array should contain an item matching:
  """
  {
    "status": "ACTIVE"
  }
  """
```

> Array steps support both bare arrays `[...]` and paginated wrappers
> with `content`, `data`, `items`, `results`, or `records` fields automatically.

### JWT token assertions

```gherkin
Then the response should contain a valid JWT token
And  I save the token from the response
```

### Database seeding

```gherkin
# Insert rows — cleaned up automatically after the scenario (@After hook)
Given I have data in the table "app_user":
  | *id    | username  | password   | role        | is_locked | phone       |
  | {uuid} | seed_john | $2a$10$... | NORMAL_USER | false     | +1-555-0011 |
```

Rules:
- **`*`** prefix marks a column as primary key — used in the `@After` cleanup `DELETE`
- **`{uuid}`** generates a fresh UUID at runtime; if the column is `*id` it is also stored as `{<tableName>Id}` (e.g. `{app_userId}`)
- Multiple `*` columns supported for composite PKs
- The step is idempotent — it deletes any existing row with the same PK before inserting

```gherkin
# Composite PK example
Given I have data in the table "user_role":
  | *user_id | *role_id | granted_at          |
  | {uuid}   | {uuid}   | 2024-01-01T00:00:00 |
```

### Database assertions

```gherkin
And the database table "users" contains the following record:
  | username | email            |
  | john     | john@example.com |

And the database table "orders" has 3 record(s) matching:
  | status | PENDING |
```

### SQL scripts (for complex multi-table setups)

```gherkin
And I execute the SQL script "setup_orders.sql" to setup test data
```

Place scripts in `src/test/resources/sql/`. See `sql/README.md` for conventions.

---

## Complete scenario examples

### Example 1 — CRUD lifecycle

```gherkin
Scenario: Full user lifecycle — create, read, update, delete
  When I send a POST request to "/users" with JSON body:
    """
    {
      "username": "lifecycle_user",
      "email":    "lifecycle@example.com",
      "role":     "NORMAL_USER"
    }
    """
  Then the response status code should be 201
  And  the response should contain:
    """
    {
      "id":       "{uuid}",
      "username": "lifecycle_user",
      "email":    "lifecycle@example.com",
      "role":     "NORMAL_USER"
    }
    """
  And  I store the "id" field from the response as "userId"

  When I send a GET request to "/users/{userId}"
  Then the response status code should be 200

  When I send a PUT request to "/users/{userId}" with JSON body:
    """
    { "email": "updated@example.com" }
    """
  Then the response status code should be 204

  When I send a DELETE request to "/users/{userId}"
  Then the response status code should be 204

  When I send a GET request to "/users/{userId}"
  Then the response status code should be 404
```

### Example 2 — DB seed then API update

```gherkin
@db-seed
Scenario: Update a user seeded directly in the database
  Given I have data in the table "app_user":
    | *id    | username    | password   | role        | is_locked |
    | {uuid} | seed_alice  | $2a$10$... | NORMAL_USER | false     |
  When I send a PUT request to "/users/{app_userId}" with JSON body:
    """
    { "role": "ADMIN" }
    """
  Then the response status code should be 200
  And  the response should contain:
    """
    {
      "id":   "{uuid}",
      "role": "ADMIN"
    }
    """
  # Row is deleted automatically from app_user after this scenario
```

### Example 3 — File upload

```gherkin
@file-upload
Scenario: Upload a product with an image
  When I send a POST request to "/products" with multipart form:
    | key   | value                          | contentType |
    | data  | {"name":"Widget","price":9.99} | text/plain  |
    | image | /test-assets/product.jpg       | image/jpeg  |
  Then the response status code should be 201
  And  the response should contain:
    """
    {
      "id":       "{uuid}",
      "name":     "Widget",
      "imageUrl": "{any}"
    }
    """
```

### Example 4 — Paginated list with filters

```gherkin
Scenario: Filter active users and verify results
  When I send a GET request to "/users" with query parameters:
    | status   | ACTIVE |
    | pageSize | 5      |
  Then the response status code should be 200
  And  the response array should have at least 1 item(s)
  And  the response array should contain an item matching:
    """
    { "status": "ACTIVE" }
    """
```

### Example 5 — Nested response fields

```gherkin
Scenario: Store a token from a nested login response
  # With AUTH_TOKEN_FIELD=data.token in environment config,
  # the Background step handles this automatically.
  # For manual extraction:
  When I send a POST request to "/auth/login" with JSON body:
    """
    { "username": "admin", "password": "admin123" }
    """
  Then the response status code should be 200
  And  I store the "data.token" field from the response as "myToken"
```

### Example 6 — Security (unauthenticated access)

```gherkin
@security
Scenario: Access a protected endpoint without a token returns 401
  Given I remove the Authorization header
  When  I send a GET request to "/users"
  Then  the response status code should be 401
```

---

## Tags

| Tag | Purpose |
|---|---|
| `@smoke` | Critical happy-path scenarios — run on every deploy |
| `@negative` | Validation errors, 4xx responses |
| `@security` | Unauthenticated / unauthorized access |
| `@file-upload` | Scenarios that attach real files |
| `@db-seed` | Scenarios that insert rows via `I have data in the table` |
| `@e2e` | Full CRUD lifecycle |
| `@filter` | Scenarios that use query parameter filters |
| `@skip` | Temporarily excluded (broken / WIP) |

---

## Adding tests for a new API

1. Create `src/test/resources/features/my_api.feature`
2. Set `BASE_URL` and auth config in `environments/local.properties`
3. Run:
   ```bash
   ./gradlew test -Dcucumber.filter.tags="@my-api"
   ```

No Java code needed unless you require custom steps beyond what `CommonSteps` already provides.
