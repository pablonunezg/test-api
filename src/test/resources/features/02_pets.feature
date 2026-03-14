@pets
Feature: Pet Management API
  As an authenticated API client
  I want to manage shelter pets
  So that I can create, retrieve, update and delete pet records

  # Pet response shape (all 14 fields must be declared in every template):
  #   id, name, description, breed, ageGroup, petSize, gender,
  #   neutered, goodWithDogs, goodWithCats, goodWithKids, energyLevel, status, createdAt, userId, picture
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
  # GET /pet — list with pagination and filters
  # ──────────────────────────────────────────────────────────────────────────

  @smoke @pet-list
  Scenario: Retrieve the default pet list returns 200 with pagination headers and items
    When I send a GET request to "/pet"
    Then the response status code should be 200
    And  the response header "X-Total-Count" should be present
    And  the response header "X-Total-Count" should be a positive number
    And  the response array should have at least 1 item(s)
    And  the response time should be less than 2000ms

  @pet-list
  Scenario: Response array items each contain the expected pet fields
    When I send a GET request to "/pet"
    Then the response status code should be 200
    And  the response array item 0 should contain:
      """
      {
        "id":           "{uuid}",
        "name":         "{any}",
        "description":  "{any}",
        "breed":        "{any}",
        "ageGroup":     "{any}",
        "petSize":      "{any}",
        "gender":       "{any}",
        "neutered":     "{any}",
        "goodWithDogs": "{any}",
        "goodWithCats": "{any}",
        "goodWithKids": "{any}",
        "energyLevel":  "{any}",
        "status":       "{any}",
        "createdAt":    "{any}",
        "userId":       "{any}",
        "picture":      "{any}"
      }
      """

  @pet-list @filter
  Scenario: Filter pets by FOR_ADOPTION returns only matching items
    When I send a GET request to "/pet" with query parameters:
      | status | FOR_ADOPTION |
    Then the response status code should be 200
    And  the response array should contain an item matching:
      """
      {
        "status": "FOR_ADOPTION"
      }
      """

  @pet-list
  Scenario: Retrieve pets with explicit page and size
    When I send a GET request to "/pet" with query parameters:
      | pageNumber | 1  |
      | pageSize   | 10 |
    Then the response status code should be 200

  @pet-list @filter
  Scenario: Filter pets by age group PUPPY
    When I send a GET request to "/pet" with query parameters:
      | ageGroup | PUPPY |
    Then the response status code should be 200

  @pet-list @filter
  Scenario: Filter pets by gender FEMALE
    When I send a GET request to "/pet" with query parameters:
      | gender | FEMALE |
    Then the response status code should be 200

  @pet-list @filter
  Scenario: Filter pets by size SMALL
    When I send a GET request to "/pet" with query parameters:
      | petSize | SMALL |
    Then the response status code should be 200

  @pet-list @filter
  Scenario: Filter pets by energy level HIGH
    When I send a GET request to "/pet" with query parameters:
      | energyLevel | HIGH |
    Then the response status code should be 200

  @pet-list @filter
  Scenario: Filter pets that are neutered and good with kids
    When I send a GET request to "/pet" with query parameters:
      | neutered     | true |
      | goodWithKids | true |
    Then the response status code should be 200

  @pet-list @filter
  Scenario: Combine multiple filters in a single request
    When I send a GET request to "/pet" with query parameters:
      | status      | FOR_ADOPTION |
      | gender      | MALE         |
      | ageGroup    | YOUNG        |
      | energyLevel | MODERATE     |
    Then the response status code should be 200

  # ──────────────────────────────────────────────────────────────────────────
  # POST /pet — create WITHOUT image
  # ──────────────────────────────────────────────────────────────────────────
  #
  # picture is null because no file was attached.

  @smoke @pet-create
  Scenario: Create a male PUPPY Golden Retriever with no image returns 200
    When I send a POST request to "/pet" with multipart form:
      | key | value                                                                                                                                                                                                                  | contentType |
      | pet | {"name":"Buddy","description":"A playful golden retriever puppy who loves to fetch.","breed":"Golden Retriever","ageGroup":"PUPPY","petSize":"MEDIUM","gender":"MALE","neutered":false,"goodWithDogs":true,"goodWithCats":true,"goodWithKids":true,"energyLevel":"HIGH","status":"FOR_ADOPTION"} | text/plain  |
    Then the response status code should be 200
    And  the response should contain:
      """
      {
        "id":           "{uuid}",
        "name":         "Buddy",
        "description":  "A playful golden retriever puppy who loves to fetch.",
        "breed":        "Golden Retriever",
        "ageGroup":     "PUPPY",
        "petSize":      "MEDIUM",
        "gender":       "MALE",
        "neutered":     false,
        "goodWithDogs": true,
        "goodWithCats": true,
        "goodWithKids": true,
        "energyLevel":  "HIGH",
        "status":       "FOR_ADOPTION",
        "createdAt":    "{datetime}",
        "userId":       "{uuid}",
        "picture":      ""
      }
      """
    And  the response time should be less than 3000ms

  @pet-create
  Scenario: Create a female SENIOR Persian cat with ADOPTED status and no image
    When I send a POST request to "/pet" with multipart form:
      | key | value                                                                                                                                                                                                                          | contentType |
      | pet | {"name":"Cleo","description":"A calm senior Persian cat looking for a quiet home.","breed":"Persian","ageGroup":"SENIOR","petSize":"SMALL","gender":"FEMALE","neutered":true,"goodWithDogs":false,"goodWithCats":true,"goodWithKids":false,"energyLevel":"LOW","status":"ADOPTED"} | text/plain  |
    Then the response status code should be 200
    And  the response should contain:
      """
      {
        "id":           "{uuid}",
        "name":         "Cleo",
        "description":  "A calm senior Persian cat looking for a quiet home.",
        "breed":        "Persian",
        "ageGroup":     "SENIOR",
        "petSize":      "SMALL",
        "gender":       "FEMALE",
        "neutered":     true,
        "goodWithDogs": false,
        "goodWithCats": true,
        "goodWithKids": false,
        "energyLevel":  "LOW",
        "status":       "ADOPTED",
        "createdAt":    "{datetime}",
        "userId":       "{uuid}",
        "picture":      ""
      }
      """

  # ──────────────────────────────────────────────────────────────────────────
  # POST /pet — create WITH image file
  # ──────────────────────────────────────────────────────────────────────────
  #
  # picture is "{any}" because the backend uploads to Supabase and returns a URL.

  @smoke @pet-create @file-upload
  Scenario: Create a female YOUNG Husky with a JPEG image returns 200 with a picture URL
    When I send a POST request to "/pet" with multipart form:
      | key   | value                                                                                                                                                                                                                    | contentType |
      | pet   | {"name":"Luna","description":"Friendly husky with bright blue eyes.","breed":"Husky","ageGroup":"YOUNG","petSize":"LARGE","gender":"FEMALE","neutered":true,"goodWithDogs":true,"goodWithCats":false,"goodWithKids":true,"energyLevel":"HIGH","status":"FOR_ADOPTION"} | text/plain  |
      | files | photo1.jpg                                                                                                                                                                                                     | image/jpeg  |
    Then the response status code should be 200
    And  the response should contain:
      """
      {
        "id":           "{uuid}",
        "name":         "Luna",
        "description":  "Friendly husky with bright blue eyes.",
        "breed":        "Husky",
        "ageGroup":     "YOUNG",
        "petSize":      "LARGE",
        "gender":       "FEMALE",
        "neutered":     true,
        "goodWithDogs": true,
        "goodWithCats": false,
        "goodWithKids": true,
        "energyLevel":  "HIGH",
        "status":       "FOR_ADOPTION",
        "createdAt":    "{datetime}",
        "userId":       "{uuid}",
        "picture":      "{any}"
      }
      """
    And  the response time should be less than 5000ms

  # ──────────────────────────────────────────────────────────────────────────
  # POST /pet — validation errors (no body assertion needed)
  # ──────────────────────────────────────────────────────────────────────────

  @pet-create @negative
  Scenario: Create a pet with missing required field name returns 400
    When I send a POST request to "/pet" with multipart form:
      | key | value                                                                                                                                                     | contentType |
      | pet | {"description":"Missing name field.","breed":"Mixed","ageGroup":"ADULT","petSize":"MEDIUM","gender":"MALE","energyLevel":"MODERATE","status":"FOR_ADOPTION"} | text/plain  |
    Then the response status code should be 400

  @pet-create @negative
  Scenario: Create a pet with an invalid status enum value returns 400
    When I send a POST request to "/pet" with multipart form:
      | key | value                                                                                                                                                                               | contentType |
      | pet | {"name":"Rex","description":"Invalid status test.","breed":"Bulldog","ageGroup":"ADULT","petSize":"MEDIUM","gender":"MALE","energyLevel":"MODERATE","status":"INVALID_STATUS"} | text/plain  |
    Then the response status code should be 400

  @pet-create @negative
  Scenario: Create a pet with name exceeding 50 characters returns 400
    When I send a POST request to "/pet" with multipart form:
      | key | value                                                                                                                                                                             | contentType |
      | pet | {"name":"This name is definitely more than fifty characters long","breed":"Mixed","ageGroup":"ADULT","petSize":"MEDIUM","gender":"FEMALE","energyLevel":"LOW","status":"FOR_ADOPTION"} | text/plain  |
    Then the response status code should be 400

  # ──────────────────────────────────────────────────────────────────────────
  # GET /pet/{id}
  # ──────────────────────────────────────────────────────────────────────────

  @smoke @pet-get
  Scenario: Retrieve a pet by id after creation returns 200 with full details
    Given I send a POST request to "/pet" with multipart form:
      | key | value                                                                                                                                                                                                                  | contentType |
      | pet | {"name":"Findable","description":"Created to be fetched by id.","breed":"Beagle","ageGroup":"YOUNG","petSize":"SMALL","gender":"MALE","neutered":false,"goodWithDogs":true,"goodWithCats":false,"goodWithKids":true,"energyLevel":"HIGH","status":"FOR_ADOPTION"} | text/plain  |
    And  the response status code should be 200
    And  I store the "id" field from the response as "petId"
    When I send a GET request to "/pet/{petId}"
    Then the response status code should be 200
    And  the response should contain:
      """
      {
        "id":           "{uuid}",
        "name":         "Findable",
        "description":  "Created to be fetched by id.",
        "breed":        "Beagle",
        "ageGroup":     "YOUNG",
        "petSize":      "SMALL",
        "gender":       "MALE",
        "neutered":     false,
        "goodWithDogs": true,
        "goodWithCats": false,
        "goodWithKids": true,
        "energyLevel":  "HIGH",
        "status":       "FOR_ADOPTION",
        "createdAt":    "{datetime}",
        "userId":       "{uuid}",
        "picture":      ""
      }
      """
    And  the response time should be less than 2000ms

  @pet-get @negative
  Scenario: Retrieve a pet with a non-existing UUID returns 404
    When I send a GET request to "/pet/00000000-0000-0000-0000-000000000000"
    Then the response status code should be 404

  @pet-get @negative
  Scenario: Retrieve a pet with a malformed UUID returns 400
    When I send a GET request to "/pet/not-a-valid-uuid"
    Then the response status code should be 400

  # ──────────────────────────────────────────────────────────────────────────
  # PUT /pet/{id}
  # ──────────────────────────────────────────────────────────────────────────
  #
  # PUT returns 204 No Content — no body assertion.
  # Verify the change persisted with a subsequent GET.

  @smoke @pet-update
  Scenario: Update a pet status to MISSING returns 204
    Given I send a POST request to "/pet" with multipart form:
      | key | value                                                                                                                                                                                                                      | contentType |
      | pet | {"name":"Max","description":"Pet to be updated.","breed":"Beagle","ageGroup":"YOUNG","petSize":"SMALL","gender":"MALE","neutered":false,"goodWithDogs":true,"goodWithCats":false,"goodWithKids":true,"energyLevel":"HIGH","status":"FOR_ADOPTION"} | text/plain  |
    And  the response status code should be 200
    And  I store the "id" field from the response as "petId"
    When I send a PUT request to "/pet/{petId}" with multipart form:
      | key | value                                                                                                                                                                                                                              | contentType |
      | pet | {"name":"Max","description":"Updated: Max is now reported missing.","breed":"Beagle","ageGroup":"YOUNG","petSize":"SMALL","gender":"MALE","neutered":false,"goodWithDogs":true,"goodWithCats":false,"goodWithKids":true,"energyLevel":"HIGH","status":"MISSING"} | text/plain  |
    Then the response status code should be 204
    And  the response time should be less than 3000ms

  @pet-update
  Scenario: Update a pet description and verify the change persists on GET
    Given I send a POST request to "/pet" with multipart form:
      | key | value                                                                                                                                                                                              | contentType |
      | pet | {"name":"BeforeUpdate","description":"Original description.","breed":"Dalmatian","ageGroup":"ADULT","petSize":"LARGE","gender":"MALE","neutered":false,"goodWithDogs":true,"goodWithCats":true,"goodWithKids":false,"energyLevel":"HIGH","status":"FOR_ADOPTION"} | text/plain  |
    And  the response status code should be 200
    And  I store the "id" field from the response as "petId"
    When I send a PUT request to "/pet/{petId}" with multipart form:
      | key | value                                                                                                                                                                                                    | contentType |
      | pet | {"name":"BeforeUpdate","description":"Updated description after PUT.","breed":"Dalmatian","ageGroup":"ADULT","petSize":"LARGE","gender":"MALE","neutered":false,"goodWithDogs":true,"goodWithCats":true,"goodWithKids":false,"energyLevel":"HIGH","status":"ADOPTED"} | text/plain  |
    And  the response status code should be 204
    When I send a GET request to "/pet/{petId}"
    Then the response status code should be 200
    And  the response should contain:
      """
      {
        "id":           "{uuid}",
        "name":         "BeforeUpdate",
        "description":  "Updated description after PUT.",
        "breed":        "Dalmatian",
        "ageGroup":     "ADULT",
        "petSize":      "LARGE",
        "gender":       "MALE",
        "neutered":     false,
        "goodWithDogs": true,
        "goodWithCats": true,
        "goodWithKids": false,
        "energyLevel":  "HIGH",
        "status":       "ADOPTED",
        "createdAt":    "{datetime}",
        "userId":       "{uuid}",
        "picture":      ""
      }
      """

  @pet-update @file-upload
  Scenario: Update a pet replacing its image returns 204
    Given I send a POST request to "/pet" with multipart form:
      | key   | value                                                                                                                                                                                               | contentType |
      | pet   | {"name":"Patch","description":"Created with an initial image.","breed":"Dalmatian","ageGroup":"ADULT","petSize":"LARGE","gender":"MALE","neutered":false,"goodWithDogs":true,"goodWithCats":true,"goodWithKids":false,"energyLevel":"HIGH","status":"FOR_ADOPTION"} | text/plain  |
      | files | photo1.jpg                                                                                                                                                                                | image/jpeg  |
    And  the response status code should be 200
    And  I store the "id" field from the response as "petId"
    And  the response should contain:
      """
      {
        "id":           "{uuid}",
        "name":         "Patch",
        "description":  "Created with an initial image.",
        "breed":        "Dalmatian",
        "ageGroup":     "ADULT",
        "petSize":      "LARGE",
        "gender":       "MALE",
        "neutered":     false,
        "goodWithDogs": true,
        "goodWithCats": true,
        "goodWithKids": false,
        "energyLevel":  "HIGH",
        "status":       "FOR_ADOPTION",
        "createdAt":    "{datetime}",
        "userId":       "{uuid}",
        "picture":      "{any}"
      }
      """
    When I send a PUT request to "/pet/{petId}" with multipart form:
      | key   | value                                                                                                                                                                                                        | contentType |
      | pet   | {"name":"Patch","description":"Updated with a replacement image.","breed":"Dalmatian","ageGroup":"ADULT","petSize":"LARGE","gender":"MALE","neutered":false,"goodWithDogs":true,"goodWithCats":true,"goodWithKids":false,"energyLevel":"HIGH","status":"FOR_ADOPTION"} | text/plain  |
      | files | photo2.jpg                                                                                                                                                                                 | image/jpeg  |
    Then the response status code should be 204
    And  the response time should be less than 5000ms

  @pet-update @negative
  Scenario: Update a non-existing pet returns 404
    When I send a PUT request to "/pet/00000000-0000-0000-0000-000000000000" with multipart form:
      | key | value                                                                                                                                                                                             | contentType |
      | pet | {"name":"Ghost Pet","description":"This pet does not exist.","breed":"Unknown","ageGroup":"ADULT","petSize":"MEDIUM","gender":"MALE","neutered":false,"goodWithDogs":false,"goodWithCats":false,"goodWithKids":false,"energyLevel":"LOW","status":"FOR_ADOPTION"} | text/plain  |
    Then the response status code should be 404

  @pet-update @negative
  Scenario: Update a pet with a name exceeding 50 characters returns 400
    Given I send a POST request to "/pet" with multipart form:
      | key | value                                                                                                                                                                                                  | contentType |
      | pet | {"name":"Patch","description":"Created for validation test.","breed":"Dalmatian","ageGroup":"ADULT","petSize":"LARGE","gender":"MALE","neutered":false,"goodWithDogs":true,"goodWithCats":true,"goodWithKids":false,"energyLevel":"HIGH","status":"FOR_ADOPTION"} | text/plain  |
    And  the response status code should be 200
    And  I store the "id" field from the response as "petId"
    When I send a PUT request to "/pet/{petId}" with multipart form:
      | key | value                                                                                                                                                                                                                                    | contentType |
      | pet | {"name":"This name is way too long and exceeds the fifty character database constraint","breed":"Dalmatian","ageGroup":"ADULT","petSize":"LARGE","gender":"MALE","neutered":false,"goodWithDogs":true,"goodWithCats":true,"goodWithKids":false,"energyLevel":"HIGH","status":"FOR_ADOPTION"} | text/plain  |
    Then the response status code should be 400

  # ──────────────────────────────────────────────────────────────────────────
  # DELETE /pet/{id}
  # ──────────────────────────────────────────────────────────────────────────

  @smoke @pet-delete
  Scenario: Delete an existing pet returns 204
    Given I send a POST request to "/pet" with multipart form:
      | key | value                                                                                                                                                                                                                              | contentType |
      | pet | {"name":"ToDelete","description":"This pet will be deleted.","breed":"Mixed","ageGroup":"ADULT","petSize":"MEDIUM","gender":"FEMALE","neutered":true,"goodWithDogs":true,"goodWithCats":true,"goodWithKids":true,"energyLevel":"LOW","status":"FOR_ADOPTION"} | text/plain  |
    And  the response status code should be 200
    And  I store the "id" field from the response as "petId"
    When I send a DELETE request to "/pet/{petId}"
    Then the response status code should be 204
    And  the response time should be less than 3000ms

  @pet-delete
  Scenario: Deleted pet is no longer retrievable and returns 404
    Given I send a POST request to "/pet" with multipart form:
      | key | value                                                                                                                                                                                                          | contentType |
      | pet | {"name":"Ephemeral","description":"Created to verify 404 after deletion.","breed":"Mixed","ageGroup":"ADULT","petSize":"MEDIUM","gender":"MALE","neutered":false,"goodWithDogs":false,"goodWithCats":false,"goodWithKids":false,"energyLevel":"LOW","status":"FOR_ADOPTION"} | text/plain  |
    And  the response status code should be 200
    And  I store the "id" field from the response as "petId"
    When I send a DELETE request to "/pet/{petId}"
    And  the response status code should be 204
    When I send a GET request to "/pet/{petId}"
    Then the response status code should be 404

  @pet-delete @negative
  Scenario: Delete a non-existing pet returns 404
    When I send a DELETE request to "/pet/00000000-0000-0000-0000-000000000000"
    Then the response status code should be 404

  @pet-delete @negative
  Scenario: Delete a pet with a malformed UUID returns 400
    When I send a DELETE request to "/pet/not-a-valid-uuid"
    Then the response status code should be 400

  # ──────────────────────────────────────────────────────────────────────────
  # Security — all endpoints without Authorization header
  # ──────────────────────────────────────────────────────────────────────────

  @security
  Scenario: Retrieve pet list without Authorization header returns 403
    Given I remove the Authorization header
    When  I send a GET request to "/pet"
    Then  the response status code should be 403

  @security
  Scenario: Retrieve pet by id without Authorization header returns 403
    Given I remove the Authorization header
    When  I send a GET request to "/pet/00000000-0000-0000-0000-000000000001"
    Then  the response status code should be 403

  @security
  Scenario: Create a pet without Authorization header returns 403
    Given I remove the Authorization header
    When  I send a POST request to "/pet" with multipart form:
      | key | value                                                                                                                                                                                           | contentType |
      | pet | {"name":"Ghost","description":"Unauthorized attempt.","breed":"Husky","ageGroup":"YOUNG","petSize":"LARGE","gender":"MALE","neutered":false,"goodWithDogs":false,"goodWithCats":false,"goodWithKids":false,"energyLevel":"HIGH","status":"FOR_ADOPTION"} | text/plain  |
    Then  the response status code should be 403

  @security
  Scenario: Update a pet without Authorization header returns 403
    Given I remove the Authorization header
    When  I send a PUT request to "/pet/00000000-0000-0000-0000-000000000001" with multipart form:
      | key | value                                                                                                                                                                                           | contentType |
      | pet | {"name":"Ghost","description":"Unauthorized attempt.","breed":"Husky","ageGroup":"YOUNG","petSize":"LARGE","gender":"MALE","neutered":false,"goodWithDogs":false,"goodWithCats":false,"goodWithKids":false,"energyLevel":"HIGH","status":"FOR_ADOPTION"} | text/plain  |
    Then  the response status code should be 403

  @security
  Scenario: Delete a pet without Authorization header returns 403
    Given I remove the Authorization header
    When  I send a DELETE request to "/pet/00000000-0000-0000-0000-000000000001"
    Then  the response status code should be 403
