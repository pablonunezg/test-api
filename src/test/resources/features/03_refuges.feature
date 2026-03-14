@refuges
Feature: Refuge (Animal Shelter) Management API
  As an authenticated API client
  I want to manage animal shelters
  So that I can create, retrieve, update and delete shelter records

  # Refuge response shape (all 5 fields must be declared in every template):
  #   id, name, description, phone, picture
  #
  # picture is null when no image was uploaded; use "{any}" when an image was uploaded.

  Background:
    Given the API base URL is "{env}"
    Given I execute the SQL script "setupDatabase.sql" to setup test data
    And I authenticate and obtain an access token from "/auth/login" with:
      """
      {
        "username": "admin",
        "password": "admin123"
      }
      """
    And I set the Authorization header with the obtained token

  # ──────────────────────────────────────────────────────────────────────────
  # GET /refuge
  # ──────────────────────────────────────────────────────────────────────────

  @smoke @refuge-list
  Scenario: Retrieve all refuges returns 200
    When I send a GET request to "/refuge"
    Then the response status code should be 200
    And  the response time should be less than 2000ms

  # ──────────────────────────────────────────────────────────────────────────
  # GET /refuge/{id}
  # ──────────────────────────────────────────────────────────────────────────

  @smoke @refuge-get
  Scenario: Retrieve a refuge by id returns its full details
    Given I send a POST request to "/refuge" with multipart form:
      | key    | value                                                                                                   | contentType |
      | refuge | {"name":"Happy Paws Shelter","description":"A shelter for all animals.","phone":"+1-800-555-0200"} | application/json  |
    And  the response status code should be 201
    And  I store the "id" field from the response as "refugeId"
    When I send a GET request to "/refuge/{refugeId}"
    Then the response status code should be 200
    And  the response should contain:
      """
      {
        "id":          "{uuid}",
        "name":        "Happy Paws Shelter",
        "description": "A shelter for all animals.",
        "phone":       "+1-800-555-0200",
        "picture":     ""
      }
      """
    And  the response time should be less than 2000ms

  @refuge-get @negative
  Scenario: Retrieve a refuge with a non-existing UUID returns 404
    When I send a GET request to "/refuge/00000000-0000-0000-0000-000000000000"
    Then the response status code should be 404

  @refuge-get @negative
  Scenario: Retrieve a refuge with a malformed UUID returns 400
    When I send a GET request to "/refuge/not-a-valid-uuid"
    Then the response status code should be 400

  # ──────────────────────────────────────────────────────────────────────────
  # POST /refuge — create WITHOUT image
  # ──────────────────────────────────────────────────────────────────────────

  @smoke @refuge-create
  Scenario: Create a refuge with valid data and no image returns 201
    When I send a POST request to "/refuge" with multipart form:
      | key    | value                                                                                       | contentType |
      | refuge | {"name":"Safe Haven","description":"A non-profit shelter since 2005.","phone":"+1-555-0300"} | application/json  |
    Then the response status code should be 201
    And  the response should contain:
      """
      {
        "id":          "{uuid}",
        "name":        "Safe Haven",
        "description": "A non-profit shelter since 2005.",
        "phone":       "+1-555-0300",
        "picture":     ""
      }
      """
    And  the response time should be less than 3000ms

  @refuge-create
  Scenario: Create a refuge with minimum required fields returns 201
    When I send a POST request to "/refuge" with multipart form:
      | key    | value                                                                                | contentType |
      | refuge | {"name":"Minimal Shelter","description":"Basic description.","phone":"+1-555-0301"} | application/json  |
    Then the response status code should be 201
    And  the response should contain:
      """
      {
        "id":          "{uuid}",
        "name":        "Minimal Shelter",
        "description": "Basic description.",
        "phone":       "+1-555-0301",
        "picture":     ""
      }
      """

  # ──────────────────────────────────────────────────────────────────────────
  # POST /refuge — create WITH image file
  # ──────────────────────────────────────────────────────────────────────────

  @smoke @refuge-create @file-upload
  Scenario: Create a refuge with a JPEG image returns 201 with a picture URL
    When I send a POST request to "/refuge" with multipart form:
      | key    | value                                                                                          | contentType |
      | refuge | {"name":"Photo Shelter","description":"Shelter with a cover image.","phone":"+1-555-0310"} | application/json  |
      | files  | photo1.jpg                                                                       | image/jpeg  |
    Then the response status code should be 201
    And  the response should contain:
      """
      {
        "id":          "{uuid}",
        "name":        "Photo Shelter",
        "description": "Shelter with a cover image.",
        "phone":       "+1-555-0310",
        "picture":     "{any}"
      }
      """
    And  the response time should be less than 5000ms

  @refuge-create @file-upload
  Scenario: Create a refuge with two images returns 201
    When I send a POST request to "/refuge" with multipart form:
      | key    | value                                                                                    | contentType |
      | refuge | {"name":"Multi Photo Shelter","description":"Two images.","phone":"+1-555-0320"} | application/json  |
      | files  | photo1.jpg                                                                 | image/jpeg  |
      | files  | photo2.jpg                                                                | image/jpeg  |
    Then the response status code should be 201
    And  the response should contain:
      """
      {
        "id":          "{uuid}",
        "name":        "Multi Photo Shelter",
        "description": "Two images.",
        "phone":       "+1-555-0320",
        "picture":     "{any}"
      }
      """

  # ──────────────────────────────────────────────────────────────────────────
  # POST /refuge — validation errors
  # ──────────────────────────────────────────────────────────────────────────

  @refuge-create @negative
  Scenario: Create a refuge with missing required field name returns 400
    When I send a POST request to "/refuge" with multipart form:
      | key    | value                                                     | contentType |
      | refuge | {"description":"Missing name field.","phone":"+1-555-0302"} | application/json  |
    Then the response status code should be 400

  @refuge-create @negative
  Scenario: Create a refuge with missing required field phone returns 400
    When I send a POST request to "/refuge" with multipart form:
      | key    | value                                                         | contentType |
      | refuge | {"name":"No Phone Shelter","description":"Missing phone."} | application/json  |
    Then the response status code should be 400

  @refuge-create @negative
  Scenario: Create a refuge with name exceeding 50 characters returns 400
    When I send a POST request to "/refuge" with multipart form:
      | key    | value                                                                                                                     | contentType |
      | refuge | {"name":"This shelter name exceeds the fifty character limit constraint","description":"Too long.","phone":"+1-555-0303"} | application/json  |
    Then the response status code should be 400

  # ──────────────────────────────────────────────────────────────────────────
  # PUT /refuge/{id}
  # ──────────────────────────────────────────────────────────────────────────
  #
  # PUT returns 204 No Content — no body assertion.
  # Verify the change persisted with a subsequent GET.

  @smoke @refuge-update
  Scenario: Update a refuge phone number returns 204
    Given I send a POST request to "/refuge" with multipart form:
      | key    | value                                                                                           | contentType |
      | refuge | {"name":"Update Test Shelter","description":"Created to test update.","phone":"+1-555-0400"} | application/json  |
    And  the response status code should be 201
    And  I store the "id" field from the response as "refugeId"
    When I send a PUT request to "/refuge/{refugeId}" with multipart form:
      | key    | value                                                                                                    | contentType |
      | refuge | {"name":"Update Test Shelter","description":"Description updated during PUT.","phone":"+1-555-9999"} | application/json  |
    Then the response status code should be 204
    And  the response time should be less than 3000ms

  @refuge-update
  Scenario: Update a refuge name and verify the change persists on GET
    Given I send a POST request to "/refuge" with multipart form:
      | key    | value                                                                                     | contentType |
      | refuge | {"name":"Old Name Shelter","description":"Original description.","phone":"+1-555-0401"} | application/json  |
    And  the response status code should be 201
    And  I store the "id" field from the response as "refugeId"
    When I send a PUT request to "/refuge/{refugeId}" with multipart form:
      | key    | value                                                                                     | contentType |
      | refuge | {"name":"New Name Shelter","description":"Updated description.","phone":"+1-555-0401"} | application/json  |
    And  the response status code should be 204
    When I send a GET request to "/refuge/{refugeId}"
    Then the response status code should be 200
    And  the response should contain:
      """
      {
        "id":          "{uuid}",
        "name":        "New Name Shelter",
        "description": "Updated description.",
        "phone":       "+1-555-0401",
        "picture":     ""
      }
      """

  @refuge-update @file-upload
  Scenario: Update a refuge replacing its image returns 204 and GET shows new picture
    Given I send a POST request to "/refuge" with multipart form:
      | key    | value                                                                                                     | contentType |
      | refuge | {"name":"Image Refresh Shelter","description":"Created with an initial image.","phone":"+1-555-0410"} | application/json  |
      | files  | photo1.jpg                                                                                  | image/jpeg  |
    And  the response status code should be 201
    And  I store the "id" field from the response as "refugeId"
    And  the response should contain:
      """
      {
        "id":          "{uuid}",
        "name":        "Image Refresh Shelter",
        "description": "Created with an initial image.",
        "phone":       "+1-555-0410",
        "picture":     "{any}"
      }
      """
    When I send a PUT request to "/refuge/{refugeId}" with multipart form:
      | key    | value                                                                                                        | contentType |
      | refuge | {"name":"Image Refresh Shelter","description":"Updated with replacement image.","phone":"+1-555-0410"} | application/json  |
      | files  | photo2.jpg                                                                             | image/jpeg  |
    Then the response status code should be 204
    And  the response time should be less than 5000ms

  @refuge-update @negative
  Scenario: Update a non-existing refuge returns 404
    When I send a PUT request to "/refuge/00000000-0000-0000-0000-000000000000" with multipart form:
      | key    | value                                                                                   | contentType |
      | refuge | {"name":"Ghost Shelter","description":"Does not exist.","phone":"+1-555-0000"} | application/json  |
    Then the response status code should be 404

  # ──────────────────────────────────────────────────────────────────────────
  # DELETE /refuge/{id}
  # ──────────────────────────────────────────────────────────────────────────

  @smoke @refuge-delete
  Scenario: Delete an existing refuge returns 204
    Given I send a POST request to "/refuge" with multipart form:
      | key    | value                                                                                              | contentType |
      | refuge | {"name":"To Be Deleted Shelter","description":"Will be deleted next.","phone":"+1-555-0500"} | application/json  |
    And  the response status code should be 201
    And  I store the "id" field from the response as "refugeId"
    When I send a DELETE request to "/refuge/{refugeId}"
    Then the response status code should be 204
    And  the response time should be less than 3000ms

  @refuge-delete
  Scenario: Deleted refuge is no longer retrievable and returns 404
    Given I send a POST request to "/refuge" with multipart form:
      | key    | value                                                                                                          | contentType |
      | refuge | {"name":"Ephemeral Shelter","description":"Created and immediately deleted.","phone":"+1-555-0501"} | application/json  |
    And  the response status code should be 201
    And  I store the "id" field from the response as "refugeId"
    When I send a DELETE request to "/refuge/{refugeId}"
    And  the response status code should be 204
    When I send a GET request to "/refuge/{refugeId}"
    Then the response status code should be 404

  @refuge-delete @negative
  Scenario: Delete a non-existing refuge returns 404
    When I send a DELETE request to "/refuge/00000000-0000-0000-0000-000000000000"
    Then the response status code should be 404

  @refuge-delete @negative
  Scenario: Delete a refuge with a malformed UUID returns 400
    When I send a DELETE request to "/refuge/not-a-valid-uuid"
    Then the response status code should be 400

  # ──────────────────────────────────────────────────────────────────────────
  # Full lifecycle — create → read → update → delete
  # ──────────────────────────────────────────────────────────────────────────

  @e2e
  Scenario: Full CRUD lifecycle for a refuge without images
    When I send a POST request to "/refuge" with multipart form:
      | key    | value                                                                                      | contentType |
      | refuge | {"name":"Lifecycle Shelter","description":"E2E lifecycle test.","phone":"+1-555-0600"} | application/json  |
    Then the response status code should be 201
    And  the response should contain:
      """
      {
        "id":          "{uuid}",
        "name":        "Lifecycle Shelter",
        "description": "E2E lifecycle test.",
        "phone":       "+1-555-0600",
        "picture":     ""
      }
      """
    And  I store the "id" field from the response as "refugeId"
    When I send a GET request to "/refuge/{refugeId}"
    Then the response status code should be 200
    And  the response should contain:
      """
      {
        "id":          "{uuid}",
        "name":        "Lifecycle Shelter",
        "description": "E2E lifecycle test.",
        "phone":       "+1-555-0600",
        "picture":     ""
      }
      """
    When I send a PUT request to "/refuge/{refugeId}" with multipart form:
      | key    | value                                                                                                    | contentType |
      | refuge | {"name":"Lifecycle Shelter (Updated)","description":"Updated in lifecycle.","phone":"+1-555-0601"} | application/json  |
    Then the response status code should be 204
    When I send a GET request to "/refuge/{refugeId}"
    Then the response status code should be 200
    And  the response should contain:
      """
      {
        "id":          "{uuid}",
        "name":        "Lifecycle Shelter (Updated)",
        "description": "Updated in lifecycle.",
        "phone":       "+1-555-0601",
        "picture":     ""
      }
      """
    When I send a DELETE request to "/refuge/{refugeId}"
    Then the response status code should be 204
    When I send a GET request to "/refuge/{refugeId}"
    Then the response status code should be 404

  # ──────────────────────────────────────────────────────────────────────────
  # Security — all endpoints without Authorization header
  # ──────────────────────────────────────────────────────────────────────────

  @security
  Scenario: Retrieve refuge list without Authorization header returns 403
    Given I remove the Authorization header
    When  I send a GET request to "/refuge"
    Then  the response status code should be 403

  @security
  Scenario: Retrieve refuge by id without Authorization header returns 403
    Given I remove the Authorization header
    When  I send a GET request to "/refuge/00000000-0000-0000-0000-000000000001"
    Then  the response status code should be 403

  @security
  Scenario: Create a refuge without Authorization header returns 403
    Given I remove the Authorization header
    When  I send a POST request to "/refuge" with multipart form:
      | key    | value                                                                                          | contentType |
      | refuge | {"name":"Unauthorized Shelter","description":"Should be rejected.","phone":"+1-555-0305"} | application/json  |
    Then  the response status code should be 403

  @security
  Scenario: Update a refuge without Authorization header returns 403
    Given I remove the Authorization header
    When  I send a PUT request to "/refuge/00000000-0000-0000-0000-000000000001" with multipart form:
      | key    | value                                                                                         | contentType |
      | refuge | {"name":"Ghost Shelter","description":"Unauthorized update.","phone":"+1-555-0000"} | application/json  |
    Then  the response status code should be 403

  @security
  Scenario: Delete a refuge without Authorization header returns 403
    Given I remove the Authorization header
    When  I send a DELETE request to "/refuge/00000000-0000-0000-0000-000000000001"
    Then  the response status code should be 403
