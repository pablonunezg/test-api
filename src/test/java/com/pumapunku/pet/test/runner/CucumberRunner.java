package com.pumapunku.pet.test.runner;

import com.pumapunku.pet.test.util.EnvConfig;
import org.junit.platform.suite.api.ConfigurationParameter;
import org.junit.platform.suite.api.IncludeEngines;
import org.junit.platform.suite.api.SelectClasspathResource;
import org.junit.platform.suite.api.Suite;

import static io.cucumber.junit.platform.engine.Constants.*;

/**
 * JUnit 5 suite that drives all Cucumber feature files.
 *
 * <p>Environment selection:</p>
 * <pre>
 *   ./gradlew test                  # local (default)
 *   ./gradlew test -Penv=staging    # staging
 *   ./gradlew test -Penv=production # production
 * </pre>
 *
 * <p>Tag filter:</p>
 * <pre>
 *   ./gradlew test -Penv=staging -Dcucumber.filter.tags="@smoke"
 * </pre>
 */
@Suite
@IncludeEngines("cucumber")
@SelectClasspathResource("features")
@ConfigurationParameter(key = GLUE_PROPERTY_NAME,        value = "com.pumapunku.pet.test.steps")
@ConfigurationParameter(key = PLUGIN_PROPERTY_NAME,      value = "pretty, html:build/reports/cucumber/report.html, json:build/reports/cucumber/report.json")
// Tag filter is set via -Dcucumber.filter.tags="@tag" on the command line.
// Fallback "not @skip" is configured in build.gradle.
public class CucumberRunner {
    // Load the active environment .properties before any test runs
    static { EnvConfig.load(); }
}
