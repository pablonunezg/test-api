package com.pumapunku.pet.test.steps;

import com.pumapunku.pet.test.context.ScenarioContext;
import io.cucumber.java.en.And;
import io.cucumber.java.en.Then;
import io.restassured.response.Response;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Step definitions for JWT token handling.
 *
 * <p>These steps complement the generic login step in {@link CommonSteps}
 * ({@code "I authenticate and obtain an access token from ... with:"})
 * with token-specific assertions and helpers.</p>
 */
public class AuthSteps {

    private final ScenarioContext ctx;

    public AuthSteps(ScenarioContext ctx) {
        this.ctx = ctx;
    }

    /**
     * Asserts that the last response contains a well-formed JWT token
     * (three Base64-URL parts separated by dots) in the {@code token} field.
     *
     * <pre>
     * Then the response should contain a valid JWT token
     * </pre>
     */
    @Then("the response should contain a valid JWT token")
    public void responseShouldContainValidJwtToken() {
        Response r = ctx.getResponse();
        String token = r.jsonPath().getString("token");
        assertThat(token).as("JWT token must be present and non-blank").isNotBlank();
        assertThat(token.split("\\."))
                .as("JWT must have three parts (header.payload.signature)")
                .hasSize(3);
    }

    /**
     * Saves the {@code token} field from the last response into
     * {@link ScenarioContext} so it can be referenced as {@code {token}}
     * in subsequent endpoint strings or header values.
     *
     * <pre>
     * And I save the token from the response
     * </pre>
     */
    @And("I save the token from the response")
    public void saveTokenFromResponse() {
        String token = ctx.getResponse().jsonPath().getString("token");
        assertThat(token).as("token field must be present in the response").isNotBlank();
        ctx.setAuthToken(token);
        ctx.put("token", token);
    }
}
