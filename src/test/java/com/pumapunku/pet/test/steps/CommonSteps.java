package com.pumapunku.pet.test.steps;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pumapunku.pet.test.context.ScenarioContext;
import com.pumapunku.pet.test.util.DbHelper;
import com.pumapunku.pet.test.util.EnvConfig;
import io.cucumber.datatable.DataTable;
import io.cucumber.java.en.And;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.restassured.RestAssured.given;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Generic, API-agnostic step definitions.
 *
 * <p>This class contains no assumptions about the API under test.
 * It can be reused unchanged for any REST API project.</p>
 *
 * <h2>Available steps</h2>
 * <h3>Setup</h3>
 * <ul>
 *   <li>{@code Given the API base URL is {string}}</li>
 *   <li>{@code Given the API endpoint {string} is available}</li>
 *   <li>{@code Given I have the following headers:} (DataTable)</li>
 *   <li>{@code Given I remove the Authorization header}</li>
 *   <li>{@code Given I clear all request headers}</li>
 * </ul>
 *
 * <h3>Authentication</h3>
 * <ul>
 *   <li>{@code Given I authenticate and obtain an access token from {string} with:}</li>
 *   <li>{@code Given I set the Authorization header with the obtained token}</li>
 * </ul>
 *
 * <h3>HTTP requests</h3>
 * <ul>
 *   <li>{@code When I send a GET request to {string}}</li>
 *   <li>{@code When I send a GET request to {string} with query parameters:} (DataTable)</li>
 *   <li>{@code When I send a DELETE request to {string}}</li>
 *   <li>{@code When I send a {string} request to {string} with JSON body:}</li>
 *   <li>{@code When I send a {string} request to {string} with multipart form:} (DataTable)</li>
 * </ul>
 *
 * <h3>Response assertions</h3>
 * <ul>
 *   <li>{@code Then the response status code should be {int}}</li>
 *   <li>{@code And the response time should be less than {long}ms}</li>
 *   <li>{@code And the response should contain:} (JSON doc-string with placeholders)</li>
 *   <li>{@code And the response header {string} should be present}</li>
 *   <li>{@code And the response header {string} should be a positive number}</li>
 * </ul>
 *
 * <h3>Context</h3>
 * <ul>
 *   <li>{@code And I store the {string} field from the response as {string}}</li>
 * </ul>
 *
 * <h3>Database</h3>
 * <ul>
 *   <li>{@code And the database table {string} contains the following record:} (DataTable)</li>
 *   <li>{@code And the database table {string} has {int} record(s) matching:} (DataTable)</li>
 * </ul>
 */
public class CommonSteps {

    // ── Placeholder patterns ──────────────────────────────────────────────────

    /** Any valid UUID: {@code xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx}. */
    private static final Pattern UUID_PATTERN =
            Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    /** Any ISO-8601 datetime. */
    private static final Pattern DATETIME_PATTERN =
            Pattern.compile("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}.*");

    /** {@code {key}} tokens inside endpoint / header strings. */
    private static final Pattern CTX_VAR = Pattern.compile("\\{([^}]+)}");

    private static final ObjectMapper MAPPER = new ObjectMapper().findAndRegisterModules();

    private final ScenarioContext ctx;

    public CommonSteps(ScenarioContext ctx) {
        this.ctx = ctx;
    }

    // ── Setup ─────────────────────────────────────────────────────────────────

    /**
     * Sets the base URL for all subsequent requests in this scenario.
     *
     * <p>The special value {@code "{env}"} reads {@code BASE_URL} from the
     * active environment config instead of hard-coding a URL in the feature
     * file — recommended for multi-environment suites:</p>
     * <pre>
     * # Hard-coded (ok for single-env use)
     * Given the API base URL is "http://localhost:8080"
     *
     * # Environment-aware (recommended)
     * Given the API base URL is "{env}"
     * </pre>
     */
    @Given("the API base URL is {string}")
    public void setBaseUrl(String baseUrl) {
        String resolved = "{env}".equals(baseUrl)
                ? EnvConfig.require("BASE_URL")
                : baseUrl;
        ctx.setBaseUrl(resolved);
        RestAssured.baseURI = resolved;
    }

    @Given("the API endpoint {string} is available")
    public void endpointIsAvailable(String endpoint) {
        int status = given().when().get(ctx.getBaseUrl() + resolve(endpoint)).statusCode();
        assertThat(status).as("Endpoint %s should not return 5xx", endpoint).isLessThan(500);
    }

    // ── Authentication ────────────────────────────────────────────────────────

    /**
     * Logs in against any JSON-based login endpoint and stores the returned token.
     *
     * <p>The field path that holds the token is read from
     * {@code AUTH_TOKEN_FIELD} in the active environment config
     * (e.g. {@code token}, {@code access_token}, {@code data.token}).
     * Dot notation is supported for nested fields.</p>
     *
     * <pre>
     * Given I authenticate and obtain an access token from "/auth/login" with:
     *   """
     *   { "username": "admin", "password": "admin123" }
     *   """
     * </pre>
     */
    @Given("I authenticate and obtain an access token from {string} with:")
    public void authenticateAndObtainToken(String loginEndpoint, String credentialsJson) {
        Response r = given()
                .contentType(ContentType.JSON)
                .body(credentialsJson)
                .when()
                .post(ctx.getBaseUrl() + loginEndpoint)
                .then()
                .statusCode(200)
                .extract().response();

        String tokenField = EnvConfig.get("AUTH_TOKEN_FIELD", "token");
        String token = extractNestedField(r.body().asString(), tokenField);
        assertThat(token)
                .as("Token not found at field path '%s' in login response. "
                        + "Check AUTH_TOKEN_FIELD in your environment config.", tokenField)
                .isNotNull();
        ctx.setAuthToken(token);
    }

    /**
     * Adds the authentication header using the scheme defined in
     * {@code AUTH_SCHEME} ({@code Bearer}, {@code Basic}, or {@code ApiKey})
     * and the header name from {@code AUTH_HEADER_NAME} (default:
     * {@code Authorization}).
     *
     * <ul>
     *   <li>{@code Bearer}  → {@code Authorization: Bearer <token>}</li>
     *   <li>{@code Basic}   → {@code Authorization: Basic <token>}</li>
     *   <li>{@code ApiKey}  → {@code <AUTH_HEADER_NAME>: <token>}
     *                         (set {@code AUTH_HEADER_NAME=X-Api-Key} in your env file)</li>
     * </ul>
     */
    @Given("I set the Authorization header with the obtained token")
    public void setAuthorizationHeader() {
        assertThat(ctx.getAuthToken()).as("Auth token must be set before this step").isNotNull();
        String scheme     = EnvConfig.get("AUTH_SCHEME",      "Bearer");
        String headerName = EnvConfig.get("AUTH_HEADER_NAME", "Authorization");
        String headerValue = switch (scheme.toLowerCase()) {
            case "apikey" -> ctx.getAuthToken();
            default       -> scheme + " " + ctx.getAuthToken();
        };
        ctx.addHeader(headerName, headerValue);
    }

    // ── Header management ─────────────────────────────────────────────────────

    /**
     * Adds arbitrary headers for all subsequent requests in this scenario.
     *
     * <pre>
     * Given I have the following headers:
     *   | header        | value            |
     *   | Accept        | application/json |
     *   | X-Request-Id  | test-001         |
     * </pre>
     */
    @Given("I have the following headers:")
    public void setCustomHeaders(DataTable table) {
        for (Map<String, String> row : table.asMaps()) {
            ctx.addHeader(row.get("header"), row.get("value"));
        }
    }

    /**
     * Removes ONLY the {@code Authorization} header.
     *
     * <p>Use this as the first step in every {@code @security} scenario inside a
     * {@code Background} that authenticates — otherwise the Bearer token set by
     * the Background is forwarded and the test becomes a false positive.</p>
     */
    @Given("I remove the Authorization header")
    public void removeAuthorizationHeader() {
        ctx.getHeaders().remove("Authorization");
    }

    /** Wipes every accumulated header so the next request starts clean. */
    @Given("I clear all request headers")
    public void clearAllRequestHeaders() {
        ctx.clearHeaders();
    }

    // ── GET ───────────────────────────────────────────────────────────────────

    /**
     * Sends a plain GET request.
     *
     * <pre>
     * When I send a GET request to "/pet"
     * When I send a GET request to "/pet/{petId}"
     * </pre>
     */
    @When("I send a GET request to {string}")
    public void sendGetRequest(String endpoint) {
        long start = System.currentTimeMillis();
        Response r = given()
                .headers(ctx.getHeaders())
                .when()
                .get(ctx.getBaseUrl() + resolve(endpoint))
                .then().extract().response();
        ctx.setResponse(r);
        ctx.setResponseTimeMs(System.currentTimeMillis() - start);
    }

    /**
     * Sends a GET request with query parameters from a DataTable.
     *
     * <pre>
     * When I send a GET request to "/pet" with query parameters:
     *   | status      | FOR_ADOPTION |
     *   | energyLevel | HIGH         |
     *   | pageNumber  | 1            |
     *   | pageSize    | 10           |
     * </pre>
     */
    @When("I send a GET request to {string} with query parameters:")
    public void sendGetRequestWithParams(String endpoint, DataTable dataTable) {
        Map<String, String> params = dataTable.asMap();
        long start = System.currentTimeMillis();
        Response r = given()
                .headers(ctx.getHeaders())
                .queryParams(params)
                .when()
                .get(ctx.getBaseUrl() + resolve(endpoint))
                .then().extract().response();
        ctx.setResponse(r);
        ctx.setResponseTimeMs(System.currentTimeMillis() - start);
    }

    // ── DELETE ────────────────────────────────────────────────────────────────

    /**
     * Sends a DELETE request.
     *
     * <pre>
     * When I send a DELETE request to "/pet/{petId}"
     * When I send a DELETE request to "/refuge/00000000-0000-0000-0000-000000000000"
     * </pre>
     */
    @When("I send a DELETE request to {string}")
    public void sendDeleteRequest(String endpoint) {
        long start = System.currentTimeMillis();
        Response r = given()
                .headers(ctx.getHeaders())
                .when()
                .delete(ctx.getBaseUrl() + resolve(endpoint))
                .then().extract().response();
        ctx.setResponse(r);
        ctx.setResponseTimeMs(System.currentTimeMillis() - start);
    }

    // ── JSON body (POST / PUT / PATCH) ────────────────────────────────────────

    /**
     * Sends a request with a plain JSON body.
     * Use this for endpoints that accept {@code application/json} (e.g. auth, plain CRUD).
     *
     * <pre>
     * When I send a POST request to "/auth/login" with JSON body:
     *   """
     *   { "username": "admin", "password": "admin123" }
     *   """
     *
     * When I send a POST request to "/auth/register" with JSON body:
     *   """
     *   { "username": "newuser", "password": "pass", "role": "NORMAL_USER" }
     *   """
     * </pre>
     */
    @When("I send a {word} request to {string} with JSON body:")
    public void sendJsonRequest(String method, String endpoint, String body) {
        long start = System.currentTimeMillis();
        Response r = given()
                .headers(ctx.getHeaders())
                .contentType(ContentType.JSON)
                .body(body)
                .when()
                .request(method, ctx.getBaseUrl() + resolve(endpoint))
                .then().extract().response();
        ctx.setResponse(r);
        ctx.setResponseTimeMs(System.currentTimeMillis() - start);
    }

    // ── Multipart form (POST / PUT) ───────────────────────────────────────────

    /**
     * Sends a request with a {@code multipart/form-data} body built from a DataTable.
     *
     * <h3>DataTable columns</h3>
     * <pre>
     * | key   | value                               | contentType      |
     * | pet   | {"name":"Buddy","status":"..."}      | text/plain       |
     * | files | /absolute/path/to/photo.jpg         | image/jpeg       |
     * </pre>
     *
     * <ul>
     *   <li><b>key</b>         — multipart part name.</li>
     *   <li><b>value</b>       — string payload <em>or</em> absolute filesystem path
     *                            (used when contentType is {@code image/*}, {@code video/*},
     *                            {@code audio/*}, or {@code application/octet-stream}).</li>
     *   <li><b>contentType</b> — MIME type for this part.</li>
     * </ul>
     *
     * <p><b>⚠ Never add {@code Content-Type: multipart/form-data} manually.</b>
     * REST Assured generates the boundary token automatically.
     * Any manually-set Content-Type header is silently removed before the request
     * is sent to avoid stripping the boundary (which would cause HTTP 400).</p>
     *
     * <pre>
     * When I send a POST request to "/pet" with multipart form:
     *   | key   | value                             | contentType |
     *   | pet   | {"name":"Buddy","status":"..."}    | text/plain  |
     *   | files | /home/user/photos/dog.jpg          | image/jpeg  |
     *
     * When I send a PUT request to "/pet/{petId}" with multipart form:
     *   | key | value                                   | contentType |
     *   | pet | {"name":"Buddy Updated","status":"..."} | text/plain  |
     * </pre>
     */
    @When("I send a {word} request to {string} with multipart form:")
    public void sendMultipartRequest(String method, String endpoint, DataTable dataTable) {
        // Build multipart parts first, then add headers last.
        // REST Assured can drop headers if they are set before multiPart() calls,
        // so we always apply headers as the final step before executing the request.
        RequestSpecification spec = given();

        for (Map<String, String> row : dataTable.asMaps()) {
            String key         = row.get("key");
            String value       = row.get("value");
            String contentType = row.getOrDefault("contentType", "text/plain");

            if (isFilePart(contentType)) {
                // If value is just a filename (no path separator), resolve it from
                // src/test/resources/fixtures/ automatically.
                // Otherwise treat it as an absolute path.
                File file = value.contains("/") || value.contains("\\")
                        ? new File(value)
                        : new File(getFixturesPath(), value);
                assertThat(file).as(
                        "File not found: '%s'.\n"
                        + "  Tip: place test images in src/test/resources/fixtures/ "
                        + "and use just the filename, e.g. dog.jpg",
                        file.getAbsolutePath()).exists();
                spec = spec.multiPart(key, file, contentType);
            } else {
                // Use MultiPartSpecBuilder to avoid REST Assured adding "filename=file"
                // to text parts — some backends reject the request if a non-file part
                // has a filename in its Content-Disposition header.
                spec = spec.multiPart(
                    new io.restassured.builder.MultiPartSpecBuilder(value)
                        .controlName(key)
                        .mimeType(contentType)
                        .build()
                );
            }
        }

        // Apply each header individually after all multiPart() calls.
        System.out.println("[DEBUG] multipart headers in ctx: " + ctx.getHeaders());
        System.out.println("[DEBUG] authToken in ctx: " + ctx.getAuthToken());
        for (Map.Entry<String, String> h : ctx.getHeaders().entrySet()) {
            if (!"Content-Type".equalsIgnoreCase(h.getKey())) {
                System.out.println("[DEBUG] adding header: " + h.getKey() + " = " + h.getValue());
                spec = spec.header(h.getKey(), h.getValue());
            }
        }

        long start = System.currentTimeMillis();
        Response r = spec
                .log().all()   // DEBUG: log full request headers + body
                .when()
                .request(method, ctx.getBaseUrl() + resolve(endpoint))
                .then()
                .log().all()   // DEBUG: log full response
                .extract().response();
        ctx.setResponse(r);
        ctx.setResponseTimeMs(System.currentTimeMillis() - start);
    }

    // ── Context store ─────────────────────────────────────────────────────────

    /**
     * Reads a field from the last response body and stores it under an alias.
     *
     * <p>Supports dot notation for nested fields:</p>
     * <pre>
     * And I store the "id" field from the response as "petId"
     * And I store the "data.user.id" field from the response as "userId"
     * And I store the "auth.access_token" field from the response as "token"
     *
     * # The alias is then usable in endpoint placeholders:
     * When I send a GET request to "/user/{userId}"
     * </pre>
     */
    @And("I store the {string} field from the response as {string}")
    public void storeFieldFromResponse(String fieldPath, String alias) {
        String value = extractNestedField(ctx.getResponse().body().asString(), fieldPath);
        assertThat(value)
                .as("Field '%s' not found in the response. "
                        + "Use dot notation for nested fields, e.g. 'data.id'.", fieldPath)
                .isNotNull();
        ctx.put(alias, value);
    }

    // ── SQL setup ─────────────────────────────────────────────────────────────

    @And("I execute the SQL script {string} to setup test data")
    public void executeSqlScript(String scriptFilename) throws IOException, SQLException {
        String path = "src/test/resources/sql/" + scriptFilename;
        String sql  = Files.readString(Paths.get(path));
        DbHelper.executeSqlScript(sql);
    }

    /**
     * Inserts one or more rows into any table using a DataTable, and registers
     * each inserted row for automatic deletion after the scenario ends.
     *
     * <h3>Primary key columns</h3>
     * <p>Prefix any column name with {@code *} to mark it as part of the primary
     * key.  The cleanup {@code DELETE} uses the PK columns to target exactly the
     * rows that were inserted — nothing more, nothing less.  Multiple columns can
     * be marked as PK for composite keys.</p>
     *
     * <h3>{uuid} placeholder</h3>
     * <p>Any cell with value {@code {uuid}} is replaced at runtime with a freshly
     * generated UUID.  If the column is a PK column named {@code *id}, the
     * generated value is also stored in {@link ScenarioContext} under the key
     * {@code "<tableName>Id"} so it can be referenced in endpoint strings.</p>
     *
     * <pre>
     * Given I have data in the table "app_user":
     *   | *id    | username         | password   | role        | is_locked | phone       |
     *   | {uuid} | seed_update_user | $2a$10$... | NORMAL_USER | false     | +1-555-0001 |
     *
     * # {app_userId} is now available in ScenarioContext:
     * When I send a PUT request to "/auth/user/{app_userId}" with JSON body: ...
     * </pre>
     *
     * <p>After the scenario the step framework calls {@code CucumberHooks.afterScenario()}
     * which executes {@code DELETE FROM app_user WHERE id = '<generated-uuid>'} automatically.</p>
     */
    @Given("I have data in the table {string}:")
    public void insertDataIntoTable(String tableName, DataTable dataTable) throws SQLException {
        List<Map<String, String>> rows = dataTable.asMaps();
        if (rows.isEmpty()) return;

        // Separate PK columns (prefixed with *) from regular columns
        List<String> rawHeaders = new java.util.ArrayList<>(rows.get(0).keySet());
        List<String> pkColumns  = new java.util.ArrayList<>();
        for (String h : rawHeaders) {
            if (h.startsWith("*")) pkColumns.add(h.substring(1));
        }
        // Fallback if no PK was marked: use "id" if present, otherwise first column
        if (pkColumns.isEmpty()) {
            pkColumns.add(rawHeaders.contains("id") ? "id" : rawHeaders.get(0).replaceFirst("^\\*", ""));
        }

        for (Map<String, String> row : rows) {
            // Build resolved map with clean column names (strip leading *)
            Map<String, String> resolved = new java.util.LinkedHashMap<>();
            for (Map.Entry<String, String> entry : row.entrySet()) {
                String col   = entry.getKey().replaceFirst("^\\*", "");
                String value = entry.getValue();
                if ("{uuid}".equals(value)) {
                    value = java.util.UUID.randomUUID().toString();
                    // Store PK uuid values in context (e.g. {app_userId})
                    if (entry.getKey().startsWith("*")) {
                        ctx.put(tableName + capitalize(col) + "Id", value);
                        // Also store plain tableName + "Id" for the common single-PK case
                        if ("id".equals(col)) ctx.put(tableName + "Id", value);
                    }
                }
                resolved.put(col, value);
            }

            // Idempotent pre-delete using PK columns
            String whereClause = pkColumns.stream()
                    .map(pk -> pk + " = '" + resolved.get(pk) + "'")
                    .collect(java.util.stream.Collectors.joining(" AND "));
            DbHelper.executeSqlScript("DELETE FROM " + tableName + " WHERE " + whereClause);

            // INSERT
            String cols   = String.join(", ", resolved.keySet());
            String values = resolved.values().stream()
                    .map(v -> "'" + v.replace("'", "''") + "'")
                    .collect(java.util.stream.Collectors.joining(", "));
            DbHelper.executeSqlScript("INSERT INTO " + tableName + " (" + cols + ") VALUES (" + values + ")");

            // Register this row for post-scenario cleanup
            List<String> pkValues = pkColumns.stream()
                    .map(resolved::get)
                    .collect(java.util.stream.Collectors.toList());
            ctx.registerForCleanup(tableName, pkColumns, pkValues);
        }
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    // ── Response status ───────────────────────────────────────────────────────

    @Then("the response status code should be {int}")
    public void responseStatusCodeShouldBe(int expected) {
        assertThat(ctx.getResponse().statusCode())
                .as("HTTP status code — body: %s", ctx.getResponse().body().asString())
                .isEqualTo(expected);
    }

    // ── Response time ─────────────────────────────────────────────────────────

    @And("the response time should be less than {long}ms")
    public void responseTimeShouldBeLessThan(long maxMs) {
        assertThat(ctx.getResponseTimeMs())
                .as("Response time (ms) should be < %d", maxMs)
                .isLessThan(maxMs);
    }

    // ── Response headers ──────────────────────────────────────────────────────

    /**
     * Asserts that a response header is present (non-null).
     *
     * <pre>
     * And the response header "X-Total-Count" should be present
     * </pre>
     */
    @And("the response header {string} should be present")
    public void responseHeaderShouldBePresent(String headerName) {
        assertThat(ctx.getResponse().getHeader(headerName))
                .as("Header '%s' should be present", headerName)
                .isNotNull();
    }

    /**
     * Asserts that a response header is present and its value is a non-negative number.
     *
     * <pre>
     * And the response header "X-Total-Count" should be a positive number
     * </pre>
     */
    @And("the response header {string} should be a positive number")
    public void responseHeaderShouldBePositiveNumber(String headerName) {
        String value = ctx.getResponse().getHeader(headerName);
        assertThat(value).as("Header '%s' should be present", headerName).isNotNull();
        assertThat(Long.parseLong(value))
                .as("Header '%s' value should be >= 0", headerName)
                .isGreaterThanOrEqualTo(0);
    }

    // ── Response body — JSON assertion with placeholder support ───────────────

    /**
     * Validates the response body against a JSON template (partial match).
     *
     * <p>The match is <b>strict</b>: every field in the template must be present
     * in the response, and every field in the response must be declared in the
     * template. Omitting a response field from the template causes a test failure.
     * Use {@code "{any}"} for fields whose value you do not need to assert.</p>
     *
     * <h3>Supported placeholders</h3>
     * <table>
     *   <tr><td>{@code "{uuid}"}</td>    <td>any valid UUID string</td></tr>
     *   <tr><td>{@code "{datetime}"}</td><td>any ISO-8601 datetime string</td></tr>
     *   <tr><td>{@code "{any}"}</td>     <td>any non-null value</td></tr>
     *   <tr><td>anything else</td>       <td>exact string equality</td></tr>
     * </table>
     *
     * <pre>
     * And the response should contain:
     *   """
     *   {
     *     "id":        "{uuid}",
     *     "createdAt": "{datetime}",
     *     "picture":   "{any}",
     *     "name":      "Buddy",
     *     "status":    "FOR_ADOPTION"
     *   }
     *   """
     * </pre>
     */
    @And("the response should contain:")
    public void responseBodyShouldContain(String expectedJson) throws Exception {
        String actualJson = ctx.getResponse().body().asString();
        assertThat(actualJson).as("Response body must not be empty").isNotBlank();

        Map<String, Object> expected = MAPPER.readValue(expectedJson, new TypeReference<>() {});
        Map<String, Object> actual   = MAPPER.readValue(actualJson,   new TypeReference<>() {});
        assertJsonSubset(expected, actual, "");
    }

    // ── Response body — array assertions ─────────────────────────────────────

    /**
     * Asserts that the response body is a JSON array with exactly {@code n} items.
     *
     * <pre>
     * Then the response array should have 3 items
     * </pre>
     */
    @Then("the response array should have {int} items")
    public void responseArrayShouldHaveNItems(int expected) throws Exception {
        List<?> array = parseResponseArray();
        assertThat(array)
                .as("Response array size")
                .hasSize(expected);
    }

    /**
     * Asserts that the response array has at least {@code n} items.
     *
     * <pre>
     * Then the response array should have at least 1 item
     * </pre>
     */
    @Then("the response array should have at least {int} item(s)")
    public void responseArrayShouldHaveAtLeastNItems(int min) throws Exception {
        List<?> array = parseResponseArray();
        assertThat(array)
                .as("Response array should have at least %d item(s) — got %d", min, array.size())
                .hasSizeGreaterThanOrEqualTo(min);
    }

    /**
     * Validates a specific item in the response array against a JSON template.
     * Supports the same placeholders as {@code "the response should contain:"}.
     * Index is zero-based.
     *
     * <pre>
     * And the response array item 0 should contain:
     *   """
     *   {
     *     "id":     "{uuid}",
     *     "name":   "Buddy",
     *     "status": "FOR_ADOPTION"
     *   }
     *   """
     * </pre>
     */
    @And("the response array item {int} should contain:")
    public void responseArrayItemShouldContain(int index, String expectedJson) throws Exception {
        List<?> array = parseResponseArray();
        assertThat(array)
                .as("Array index %d is out of bounds (size: %d)", index, array.size())
                .hasSizeGreaterThan(index);

        @SuppressWarnings("unchecked")
        Map<String, Object> item     = (Map<String, Object>) array.get(index);
        Map<String, Object> expected = MAPPER.readValue(expectedJson, new TypeReference<>() {});
        assertJsonSubset(expected, item, "[" + index + "]");
    }

    /**
     * Asserts that at least one item in the response array matches the given
     * JSON template (partial match — useful when array order is not guaranteed).
     *
     * <pre>
     * And the response array should contain an item matching:
     *   """
     *   {
     *     "name":   "Buddy",
     *     "status": "FOR_ADOPTION"
     *   }
     *   """
     * </pre>
     */
    @And("the response array should contain an item matching:")
    public void responseArrayShouldContainItemMatching(String expectedJson) throws Exception {
        List<?> array = parseResponseArray();
        Map<String, Object> expected = MAPPER.readValue(expectedJson, new TypeReference<>() {});

        boolean found = false;
        for (Object element : array) {
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> item = (Map<String, Object>) element;
                // Only check the keys present in the template (partial match for "contains" semantics)
                assertPartialMatch(expected, item, "");
                found = true;
                break;
            } catch (AssertionError ignored) {
                // This item doesn't match — try the next one
            }
        }
        assertThat(found)
                .as("No item in the response array matched the expected template:\n%s\n\nActual array:\n%s",
                        expectedJson, MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(array))
                .isTrue();
    }

    /**
     * Parses the response body as a JSON array.
     * Handles both bare arrays ({@code [...]}) and paginated wrappers
     * with a {@code content} field ({@code {"content":[...],"total":5}}).
     */
    @SuppressWarnings("unchecked")
    private List<?> parseResponseArray() throws Exception {
        String body = ctx.getResponse().body().asString();
        assertThat(body).as("Response body must not be empty").isNotBlank();

        Object parsed = MAPPER.readValue(body, Object.class);

        if (parsed instanceof List) {
            return (List<?>) parsed;
        }
        if (parsed instanceof Map) {
            // Support common pagination wrappers: { "content": [...] } or { "data": [...] }
            Map<String, Object> map = (Map<String, Object>) parsed;
            for (String key : new String[]{"content", "data", "items", "results", "records"}) {
                if (map.get(key) instanceof List) {
                    return (List<?>) map.get(key);
                }
            }
        }
        throw new AssertionError(
                "Response body is not a JSON array and does not contain a recognised "
                + "array wrapper field (content / data / items / results / records).\n"
                + "Body: " + body);
    }

    /**
     * Like {@link #assertJsonSubset} but checks only the keys present in
     * {@code expected} — used for "contains an item matching" semantics.
     */
    @SuppressWarnings("unchecked")
    private void assertPartialMatch(Map<String, Object> expected,
                                    Map<String, Object> actual,
                                    String path) {
        for (Map.Entry<String, Object> entry : expected.entrySet()) {
            String fieldPath   = path.isEmpty() ? entry.getKey() : path + "." + entry.getKey();
            Object expectedVal = entry.getValue();
            Object actualVal   = actual.get(entry.getKey());

            assertThat(actual).containsKey(entry.getKey());

            if (expectedVal instanceof String placeholder) {
                switch (placeholder) {
                    case "{uuid}" ->
                        assertThat(String.valueOf(actualVal)).matches(UUID_PATTERN.asPredicate());
                    case "{datetime}" ->
                        assertThat(String.valueOf(actualVal)).matches(DATETIME_PATTERN.asPredicate());
                    case "{any}" ->
                        assertThat(actualVal).isNotNull();
                    default ->
                        assertThat(String.valueOf(actualVal)).isEqualTo(placeholder);
                }
            } else if (expectedVal instanceof Map<?, ?> nestedMap) {
                assertThat(actualVal).isInstanceOf(Map.class);
                assertPartialMatch((Map<String, Object>) nestedMap,
                                   (Map<String, Object>) actualVal, fieldPath);
            } else if (expectedVal != null) {
                assertThat(String.valueOf(actualVal)).isEqualTo(String.valueOf(expectedVal));
            }
        }
    }

    // ── Database assertions ───────────────────────────────────────────────────

    @And("the database table {string} contains the following record:")
    public void databaseTableContainsRecord(String tableName, DataTable dataTable)
            throws SQLException {
        Map<String, String> criteria = dataTable.asMaps().get(0);
        List<Map<String, Object>> rows = DbHelper.queryTable(tableName, criteria);
        assertThat(rows)
                .as("Table '%s' should contain a record matching %s", tableName, criteria)
                .isNotEmpty();
    }

    @And("the database table {string} has {int} record(s) matching:")
    public void databaseTableHasNRecordsMatching(String tableName, int count, DataTable dataTable)
            throws SQLException {
        Map<String, String> criteria = dataTable.asMaps().get(0);
        List<Map<String, Object>> rows = DbHelper.queryTable(tableName, criteria);
        assertThat(rows)
                .as("Table '%s' should have %d record(s) matching %s", tableName, count, criteria)
                .hasSize(count);
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /**
     * Replaces every {@code {key}} token in {@code text} with the value stored
     * in {@link ScenarioContext} under that key.
     *
     * <p>Used on endpoint strings and header values so scenarios can write
     * {@code /pet/{petId}} instead of hard-coding the UUID.</p>
     */
    private String resolve(String text) {
        Matcher m = CTX_VAR.matcher(text);
        StringBuffer sb = new StringBuffer();
        while (m.find()) {
            String key   = m.group(1);
            String value = ctx.getString(key);
            assertThat(value)
                    .as("Context variable '{%s}' is not set. "
                            + "Store it first with: And I store the \"...\" field from the response as \"%s\"",
                            key, key)
                    .isNotNull();
            m.appendReplacement(sb, Matcher.quoteReplacement(value));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /**
     * Returns {@code true} when the MIME type indicates binary file content,
     * so the DataTable {@code value} column is treated as a filesystem path.
     */
    private static boolean isFilePart(String contentType) {
        if (contentType == null) return false;
        String ct = contentType.toLowerCase();
        return ct.startsWith("image/")
                || ct.startsWith("video/")
                || ct.startsWith("audio/")
                || ct.equals("application/octet-stream");
    }

    /**
     * Recursively asserts that {@code expected} and {@code actual} have exactly
     * the same set of keys at every level, and each value matches (or satisfies
     * a placeholder).
     *
     * <p>Fails with a descriptive message if:</p>
     * <ul>
     *   <li>The response contains fields not declared in the template (extra fields).</li>
     *   <li>The template declares fields absent from the response (missing fields).</li>
     *   <li>A field value does not match the expected value or placeholder.</li>
     * </ul>
     */
    @SuppressWarnings("unchecked")
    private void assertJsonSubset(Map<String, Object> expected,
                                  Map<String, Object> actual,
                                  String path) {
        String location = path.isEmpty() ? "root" : "'" + path + "'";

        java.util.Set<String> extra   = difference(actual.keySet(),   expected.keySet());
        java.util.Set<String> missing = difference(expected.keySet(), actual.keySet());

        assertThat(extra)
                .as("Response has EXTRA fields at %s not declared in the expected template.\n"
                        + "  Extra   : %s\n"
                        + "  Expected: %s\n"
                        + "  Actual  : %s\n"
                        + "  Tip: add the missing fields to your template (use \"{any}\" if you don't care about the value).",
                        location, extra, expected.keySet(), actual.keySet())
                .isEmpty();

        assertThat(missing)
                .as("Response is MISSING fields declared in the expected template at %s.\n"
                        + "  Missing : %s\n"
                        + "  Expected: %s\n"
                        + "  Actual  : %s",
                        location, missing, expected.keySet(), actual.keySet())
                .isEmpty();

        for (Map.Entry<String, Object> entry : expected.entrySet()) {
            String fieldPath   = path.isEmpty() ? entry.getKey() : path + "." + entry.getKey();
            Object expectedVal = entry.getValue();
            Object actualVal   = actual.get(entry.getKey());

            if (expectedVal == null) {
                assertThat(actualVal)
                        .as("Field '%s' should be null in the response — got: %s", fieldPath, actualVal)
                        .isNull();
            } else if (expectedVal instanceof String placeholder) {
                switch (placeholder) {
                    case "{uuid}" ->
                        assertThat(String.valueOf(actualVal))
                                .as("Field '%s' should be a valid UUID — got: %s", fieldPath, actualVal)
                                .matches(UUID_PATTERN.asPredicate());
                    case "{datetime}" ->
                        assertThat(String.valueOf(actualVal))
                                .as("Field '%s' should be a valid ISO-8601 datetime — got: %s", fieldPath, actualVal)
                                .matches(DATETIME_PATTERN.asPredicate());
                    case "{any}" ->
                        assertThat(actualVal)
                                .as("Field '%s' should not be null", fieldPath)
                                .isNotNull();
                    default ->
                        assertThat(String.valueOf(actualVal))
                                .as("Field '%s'", fieldPath)
                                .isEqualTo(placeholder);
                }
            } else if (expectedVal instanceof Map<?, ?> expectedMap) {
                assertThat(actualVal)
                        .as("Field '%s' should be a JSON object", fieldPath)
                        .isInstanceOf(Map.class);
                assertJsonSubset((Map<String, Object>) expectedMap,
                                 (Map<String, Object>) actualVal,
                                 fieldPath);
            } else if (expectedVal instanceof List<?> expectedList) {
                assertThat(actualVal)
                        .as("Field '%s' should be a JSON array", fieldPath)
                        .isInstanceOf(List.class);
                assertThat(((List<?>) actualVal).size())
                        .as("Field '%s' array size", fieldPath)
                        .isEqualTo(expectedList.size());
            } else if (expectedVal != null) {
                assertThat(String.valueOf(actualVal))
                        .as("Field '%s'", fieldPath)
                        .isEqualTo(String.valueOf(expectedVal));
            }
        }
    }

    /**
     * Extracts a value from a JSON string using a dot-separated field path.
     * Works for both root-level fields ({@code "id"}) and nested fields
     * ({@code "data.user.id"}, {@code "auth.access_token"}).
     *
     * @param json      raw JSON string
     * @param fieldPath dot-separated path, e.g. {@code "data.user.id"}
     * @return the string value, or {@code null} if not found
     */
    @SuppressWarnings("unchecked")
    private static String extractNestedField(String json, String fieldPath) {
        try {
            Object node = MAPPER.readValue(json, new TypeReference<Map<String, Object>>() {});
            for (String key : fieldPath.split("\\.")) {
                if (!(node instanceof Map)) return null;
                node = ((Map<String, Object>) node).get(key);
            }
            return node == null ? null : String.valueOf(node);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Returns the absolute path to {@code src/test/resources/fixtures/}.
     * Used to resolve the {@code {fixtures}} placeholder in file paths.
     */
    private static String getFixturesPath() {
        java.net.URL url = CommonSteps.class.getClassLoader().getResource("fixtures");
        if (url != null) {
            return new File(url.getFile()).getAbsolutePath();
        }
        // Fallback: resolve relative to working directory (project root)
        return new File("src/test/resources/fixtures").getAbsolutePath();
    }

    /** Returns elements that are in {@code a} but not in {@code b}. */
    private static java.util.Set<String> difference(java.util.Set<String> a,
                                                     java.util.Set<String> b) {
        java.util.Set<String> diff = new java.util.LinkedHashSet<>(a);
        diff.removeAll(b);
        return diff;
    }
}
