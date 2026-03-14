@auth @pablo
Feature: Authentication API
  As an API client
  I want to authenticate and register users
  So that I can access protected endpoints

  # Login response shape  : { token, userType }
  # Register response shape: { id, username, role, phone, refugeId }

  Background:
    Given I execute the SQL script "setupDatabase.sql" to setup test data
    Given the API base URL is "{env}"

  # ──────────────────────────────────────────────────────────────────────────
  # POST /auth/login
  # ──────────────────────────────────────────────────────────────────────────

  @smoke @login
  Scenario: Successful login with valid credentials returns a JWT token
    When I send a POST request to "/auth/login" with JSON body:
      """
      {
        "username": "admin",
        "password": "admin123"
      }
      """
    Then the response status code should be 200
    And  the response should contain a valid JWT token
    And  the response should contain:
      """
      {
        "token":    "{any}",
        "userType": "SUPER_ADMIN"
      }
      """
    And  the response time should be less than 2000ms

  @login @negative
  Scenario: Login with wrong password returns 403
    When I send a POST request to "/auth/login" with JSON body:
      """
      {
        "username": "admin",
        "password": "wrong-password"
      }
      """
    Then the response status code should be 403

  @login @negative
  Scenario: Login with non-existing username returns 403
    When I send a POST request to "/auth/login" with JSON body:
      """
      {
        "username": "user-does-not-exist-xyz",
        "password": "irrelevant"
      }
      """
    Then the response status code should be 403

  @login @negative
  Scenario: Login with empty credentials returns 403
    When I send a POST request to "/auth/login" with JSON body:
      """
      {
        "username": "",
        "password": ""
      }
      """
    Then the response status code should be 403

  # ──────────────────────────────────────────────────────────────────────────
  # POST /auth/register
  # ──────────────────────────────────────────────────────────────────────────

  @smoke @register @pablo1
  Scenario: Register a new NORMAL_USER successfully returns 201 with user details
    Given I authenticate and obtain an access token from "/auth/login" with:
      """
      {
        "username": "admin",
        "password": "admin123"
      }
      """
    And I set the Authorization header with the obtained token
    When I send a POST request to "/auth/register" with JSON body:
      """
      {
        "username": "newuser_test_001",
        "password": "P@ssw0rd!",
        "role":     "NORMAL_USER",
        "refugeId": "019cb687-e294-7d79-be0e-f8d8c6b8f59e,
        "phone":    "+1-555-0100"
      }
      """
    Then the response status code should be 201
    And  the response should contain:
      """
      {
        "id":       "{uuid}",
        "username": "newuser_test_001",
        "role":     "NORMAL_USER",
        "phone":    "+1-555-0100",
        "refugeId": "019cb687-e294-7d79-be0e-f8d8c6b8f59e"
      }
      """
    And  the response time should be less than 2000ms

  @register @negative
  Scenario: Register with a duplicate username returns 409
    Given I authenticate and obtain an access token from "/auth/login" with:
      """
      {
        "username": "admin",
        "password": "admin123"
      }
      """
    And I set the Authorization header with the obtained token
    When I send a POST request to "/auth/register" with JSON body:
      """
      {
        "username": "admin",
        "password": "P@ssw0rd!",
        "role":     "NORMAL_USER",
        "refugeId": "019cb687-e294-7d79-be0e-f8d8c6b8f59e",
        "phone":    "+1-555-0101"
      }
      """
    Then the response status code should be 409

  @register @negative
  Scenario: Register with missing required fields returns 400
    Given I authenticate and obtain an access token from "/auth/login" with:
      """
      {
        "username": "admin",
        "password": "admin123"
      }
      """
    And I set the Authorization header with the obtained token
    When I send a POST request to "/auth/register" with JSON body:
      """
      {
        "password": "P@ssw0rd!"
      }
      """
    Then the response status code should be 400

  @register @negative
  Scenario: Register with username exceeding max length returns 400
    Given I authenticate and obtain an access token from "/auth/login" with:
      """
      {
        "username": "admin",
        "password": "admin123"
      }
      """
    And I set the Authorization header with the obtained token
    When I send a POST request to "/auth/register" with JSON body:
      """
      {
        "username": "this_username_is_way_too_long_and_exceeds_the_one_hundred_character_limit_set_by_validation",
        "password": "P@ssw0rd!",
        "role":     "NORMAL_USER",
        "refugeId": "00000000-0000-0000-0000-000000000001",
        "phone":    "+1-555-0102"
      }
      """
    Then the response status code should be 400

  # ──────────────────────────────────────────────────────────────────────────
  # DB seed → API update — reference scenario
  #
  # Shows how to insert a row directly into the database and then drive the
  # API against that known row.  Use this pattern when you need a pre-existing
  # record for update / delete / read scenarios without relying on a prior
  # POST response.
  #
  # Steps:
  #   1. Insert the user row via JDBC (idempotent — safe to re-run).
  #   2. The "id" column uses {uuid} → auto-stored as {app_userId}.
  #   3. Authenticate to obtain a Bearer token.
  #   4. Call PUT /auth/user/{app_userId} to update the phone number.
  #   5. Assert the response reflects the change.
  # ──────────────────────────────────────────────────────────────────────────

  @db-seed @user-update
  Scenario: Update an existing user's phone number seeded directly in the database
    Given I have data in the table "app_user":
      | *id    | username         | password                                                             | role        | is_locked | phone        |
      | {uuid} | seed_update_user | $2a$10$dXJ3SW6G7P50lGmMkkmwe.20cQQubK3.HZWzG3YB1tlRy.fqvM/BG | NORMAL_USER | false     | +1-555-0001  |
    And I authenticate and obtain an access token from "/auth/login" with:
      """
      {
        "username": "admin",
        "password": "admin123"
      }
      """
    And I set the Authorization header with the obtained token
    When I send a PUT request to "/auth/user/{app_userId}" with JSON body:
      """
      {
        "phone": "+1-555-9999"
      }
      """
    Then the response status code should be 200
    And  the response should contain:
      """
      {
        "id":       "{uuid}",
        "username": "seed_update_user",
        "role":     "NORMAL_USER",
        "phone":    "+1-555-9999",
        "refugeId": null
      }
      """
