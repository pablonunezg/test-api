package com.pumapunku.pet.test.context;

import io.restassured.response.Response;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Thread-safe bag shared across all step definition classes within one scenario.
 *
 * <p>PicoContainer instantiates a fresh {@code ScenarioContext} per scenario
 * and injects it via constructor into every step class that declares it.</p>
 */
public class ScenarioContext {

    // ── HTTP state ────────────────────────────────────────────────────────────
    private String   baseUrl   = System.getProperty("BASE_URL", "http://localhost:8080");
    private Response response;
    private long     responseTimeMs;

    // ── Auth state ────────────────────────────────────────────────────────────
    private String authToken;

    // ── General-purpose store (e.g. "lastCreatedPetId", "lastCreatedRefugeId") ─
    private final Map<String, Object> store = new HashMap<>();

    // ── Headers accumulated per scenario ─────────────────────────────────────
    private final Map<String, String> headers = new HashMap<>();

    // ── DB rows to delete after the scenario ─────────────────────────────────
    // Each entry: { "table": "app_user", "pkColumns": ["id"], "pkValues": ["abc-123"] }
    private final List<Map<String, Object>> pendingDeletes = new ArrayList<>();

    // ─── Accessors ────────────────────────────────────────────────────────────

    public String getBaseUrl()                     { return baseUrl; }
    public void   setBaseUrl(String url)           { this.baseUrl = url; }

    public Response getResponse()                  { return response; }
    public void     setResponse(Response r)        { this.response = r; }

    public long getResponseTimeMs()                { return responseTimeMs; }
    public void setResponseTimeMs(long ms)         { this.responseTimeMs = ms; }

    public String getAuthToken()                   { return authToken; }
    public void   setAuthToken(String token)       { this.authToken = token; }

    public void   put(String key, Object value)    { store.put(key, value); }
    public Object get(String key)                  { return store.get(key); }
    public String getString(String key)            { return (String) store.get(key); }

    public Map<String, String> getHeaders()        { return headers; }
    public void addHeader(String name, String val) { headers.put(name, val); }
    public void clearHeaders()                     { headers.clear(); }

    public List<Map<String, Object>> getPendingDeletes() { return pendingDeletes; }

    /**
     * Registers a DB row for deletion after the scenario ends.
     *
     * @param table     table name
     * @param pkColumns list of primary key column names (without the {@code *} prefix)
     * @param pkValues  corresponding primary key values in the same order
     */
    public void registerForCleanup(String table, List<String> pkColumns, List<String> pkValues) {
        Map<String, Object> entry = new HashMap<>();
        entry.put("table",     table);
        entry.put("pkColumns", pkColumns);
        entry.put("pkValues",  pkValues);
        pendingDeletes.add(entry);
    }
}
