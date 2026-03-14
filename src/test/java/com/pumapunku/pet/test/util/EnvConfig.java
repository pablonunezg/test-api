package com.pumapunku.pet.test.util;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Loads the active environment's {@code .properties} file once at JVM startup
 * and exposes every key as a system property — so all existing
 * {@code System.getProperty(...)} calls in the project keep working unchanged.
 *
 * <h2>Selecting an environment</h2>
 * <pre>
 *   ./gradlew test               # uses local.properties (default)
 *   ./gradlew test -Penv=staging # uses staging.properties
 * </pre>
 *
 * <h2>Property resolution order (highest → lowest priority)</h2>
 * <ol>
 *   <li>JVM system property already set (e.g. {@code -DBASE_URL=...})</li>
 *   <li>Value from the active {@code environments/<env>.properties} file</li>
 * </ol>
 *
 * <h2>Available keys</h2>
 * <ul>
 *   <li>{@code BASE_URL}          — API base URL</li>
 *   <li>{@code AUTH_TOKEN_FIELD}  — dot-path to the token in the login response
 *                                   (e.g. {@code token}, {@code data.token})</li>
 *   <li>{@code AUTH_SCHEME}       — {@code Bearer}, {@code Basic}, or {@code ApiKey}</li>
 *   <li>{@code AUTH_HEADER_NAME}  — header to set the token on (default: {@code Authorization})</li>
 *   <li>{@code AUTH_USER}         — default login username</li>
 *   <li>{@code AUTH_PASS}         — default login password</li>
 *   <li>{@code DB_URL}            — JDBC connection string</li>
 *   <li>{@code DB_USER}           — database username</li>
 *   <li>{@code DB_PASS}           — database password</li>
 * </ul>
 */
public final class EnvConfig {

    private static final Properties PROPS = new Properties();

    static {
        String env = System.getProperty("env", "local");
        String path = "environments/" + env + ".properties";

        try (InputStream is = EnvConfig.class.getClassLoader().getResourceAsStream(path)) {
            if (is == null) {
                throw new IllegalStateException(
                        "Environment file not found on classpath: " + path
                        + "\nAvailable: local | staging | production"
                        + "\nUsage: ./gradlew test -Penv=<name>");
            }
            PROPS.load(is);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to load environment file: " + path, e);
        }

        // Inject into system properties — only if not already set by the caller
        for (String key : PROPS.stringPropertyNames()) {
            if (System.getProperty(key) == null) {
                System.setProperty(key, PROPS.getProperty(key));
            }
        }
    }

    private EnvConfig() {}

    /** Returns the value for {@code key}, or {@code defaultValue} if absent. */
    public static String get(String key, String defaultValue) {
        return System.getProperty(key, defaultValue);
    }

    /** Returns the value for {@code key}. Throws if not set. */
    public static String require(String key) {
        String value = System.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "Required config key '" + key + "' is not set. "
                    + "Check your environments/*.properties file.");
        }
        return value;
    }

    /**
     * Forces the static initializer to run.
     * Call once from {@code CucumberRunner} or any {@code @BeforeAll} hook.
     */
    public static void load() { /* triggers static block */ }
}
