package com.pumapunku.pet.test.steps;

import com.pumapunku.pet.test.context.ScenarioContext;
import com.pumapunku.pet.test.util.DbHelper;
import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.Scenario;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Cucumber lifecycle hooks.
 *
 * <h2>@Before</h2>
 * Logs the scenario name so each test run is traceable in CI output.
 *
 * <h2>@After</h2>
 * <ol>
 *   <li>Deletes every DB row that was registered by the
 *       {@code "I have data in the table"} step during the scenario.</li>
 *   <li>Logs PASSED / FAILED and prints the last response body on failure.</li>
 * </ol>
 *
 * <p>Cleanup is <b>best-effort</b>: a failure in one DELETE is logged and
 * skipped so the remaining rows are still attempted.</p>
 */
public class CucumberHooks {

    private static final Logger LOG = LogManager.getLogger(CucumberHooks.class);

    private final ScenarioContext ctx;

    public CucumberHooks(ScenarioContext ctx) {
        this.ctx = ctx;
    }

    // ── @Before ───────────────────────────────────────────────────────────────

    @Before
    public void beforeScenario(Scenario scenario) {
        LOG.info("▶ START  [{}]", scenario.getName());
    }

    // ── @After ────────────────────────────────────────────────────────────────

    /**
     * Runs after every scenario.
     *
     * <ol>
     *   <li>Iterates {@link ScenarioContext#getPendingDeletes()} and executes a
     *       {@code DELETE} for each registered row using its PK columns.</li>
     *   <li>Logs the scenario outcome and, on failure, prints the last response
     *       body to speed up debugging.</li>
     * </ol>
     */
    @After
    @SuppressWarnings("unchecked")
    public void afterScenario(Scenario scenario) {
        // ── 1. Clean up DB rows inserted by "I have data in the table" ────────
        List<Map<String, Object>> pending = ctx.getPendingDeletes();
        if (!pending.isEmpty()) {
            LOG.info("  ↩ Cleaning up {} DB row(s) inserted during this scenario", pending.size());
            for (Map<String, Object> entry : pending) {
                String       table     = (String)       entry.get("table");
                List<String> pkColumns = (List<String>) entry.get("pkColumns");
                List<String> pkValues  = (List<String>) entry.get("pkValues");

                String whereClause = buildWhereClause(pkColumns, pkValues);
                String sql = "DELETE FROM " + table + " WHERE " + whereClause;

                try {
                    DbHelper.executeSqlScript(sql);
                    LOG.info("    ✔ DELETE FROM {} WHERE {}", table, whereClause);
                } catch (Exception e) {
                    // Best-effort: log and continue so other rows are still cleaned up
                    LOG.warn("    ✘ Could not clean up row in '{}': {} — SQL: {}", table, e.getMessage(), sql);
                }
            }
        }

        // ── 2. Log scenario outcome ───────────────────────────────────────────
        if (scenario.isFailed()) {
            LOG.error("✘ FAILED [{}]", scenario.getName());
            if (ctx.getResponse() != null) {
                LOG.error("  Last response ({}) body: {}",
                        ctx.getResponse().statusCode(),
                        ctx.getResponse().body().asString());
            }
        } else {
            LOG.info("✔ PASSED [{}]", scenario.getName());
        }
    }

    // ── Private helpers ───────────────────────────────────────────────────────

    /**
     * Builds a SQL WHERE clause from parallel lists of column names and values.
     * Example: {@code id = 'abc-123' AND tenant_id = 'xyz-456'}
     */
    private static String buildWhereClause(List<String> columns, List<String> values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) sb.append(" AND ");
            sb.append(columns.get(i))
              .append(" = '")
              .append(values.get(i).replace("'", "''"))
              .append("'");
        }
        return sb.toString();
    }
}
