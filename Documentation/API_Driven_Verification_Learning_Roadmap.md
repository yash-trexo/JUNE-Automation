# 📘 API-Driven Data Verification: Comprehensive Learning & Implementation Roadmap

> **Author**: Yash Shrivastava  
> **Target Audience**: Automation Engineers, QA Leads, and SDETs  
> **Scope**: Transitioning the JUNE Test Automation Framework from Local File Baseline Comparison to Asynchronous API-Driven Verification.

---

## 📑 Table of Contents
1. [Prerequisites & Core Foundations](#1-prerequisites--core-foundations)
2. [Module 1: RESTful Architecture & Asynchronous Processing Patterns](#2-module-1-restful-architecture--asynchronous-processing-patterns)
3. [Module 2: Java API Testing with REST Assured](#3-module-2-java-api-testing-with-rest-assured)
4. [Module 3: JSON Manipulation, Schema Validation & JsonPath](#4-module-3-json-manipulation-schema-validation--jsonpath)
5. [Module 4: Authentication, Tokens & Security Lifecycle](#5-module-4-authentication-tokens--security-lifecycle)
6. [Module 5: Advanced Software Design Patterns for Test Automation](#6-module-5-advanced-software-design-patterns-for-test-automation)
7. [Module 6: Asynchronous Polling, Resilience & Awaitility](#7-module-6-asynchronous-polling-resilience--awaitility)
8. [Module 7: Hands-On Practice Exercises & Code Labs](#8-module-7-hands-on-practice-exercises--code-labs)
9. [Recommended Books, Official Docs & Free Courses](#9-recommended-books-official-docs--free-courses)

---

## 1. Prerequisites & Core Foundations

Before jumping into advanced API automation, ensure you are comfortable with:
- **Core Java (Java 11+)**: OOP concepts, Interfaces, Collections (`Map`, `List`, `Set`), Generics, Lambdas, Exception Handling, and Multithreading basics (`synchronized`, `ReentrantLock`, `ThreadLocal`).
- **Build Tools (Maven)**: `pom.xml` dependencies, plugins (`maven-surefire-plugin`, `maven-compiler-plugin`), profiles (`qa`, `uat`, `prod`), and transitive dependency management.
- **TestNG**: Annotations (`@Test`, `@BeforeClass`, `@DataProvider`), Listeners (`ITestListener`, `IAnnotationTransformer`), and Assertions (`Assert`, `SoftAssert`).
- **Current JUNE Framework**: [AbstractWorkflowTest](file:///c:/Users/YashShrivastava%28Trex/Trexo-Automation/trexo-selenium%20-%20JUNE/JUNE%20Smoke/JUNE/JUNE%20Smoke/src/test/java/test/AbstractWorkflowTest.java), [OutputFileWorkflowManager](file:///c:/Users/YashShrivastava%28Trex/Trexo-Automation/trexo-selenium%20-%20JUNE/JUNE%20Smoke/JUNE/JUNE%20Smoke/src/main/java/utils/OutputFileWorkflowManager.java), [DataComparisonReportStore](file:///c:/Users/YashShrivastava%28Trex/Trexo-Automation/trexo-selenium%20-%20JUNE/JUNE%20Smoke/JUNE/JUNE%20Smoke/src/main/java/utils/DataComparisonReportStore.java), and [ReportGenerator](file:///c:/Users/YashShrivastava%28Trex/Trexo-Automation/trexo-selenium%20-%20JUNE/JUNE%20Smoke/JUNE/JUNE%20Smoke/src/main/java/utils/ReportGenerator.java).

---

## 2. Module 1: RESTful Architecture & Asynchronous Processing Patterns

### Key Topics to Master:
1. **HTTP Protocol Fundamentals**:
   - Methods: `GET` (fetch data), `POST` (create / trigger action), `PUT` / `PATCH` (update), `DELETE`.
   - Headers: `Authorization` (Bearer token / API key), `Content-Type: application/json`, `Accept: application/json`.
   - Status Codes & Semantics:
     - `200 OK` (Successful synchronous response)
     - `201 Created` (Resource created)
     - `202 Accepted` (Standard for async task submission — processing started in background)
     - `400 Bad Request` / `422 Unprocessable Entity` (Invalid payload / parameter)
     - `401 Unauthorized` (Missing or invalid token)
     - `403 Forbidden` (Token valid, but insufficient role permissions)
     - `404 Not Found` (Resource / Task ID does not exist)
     - `429 Too Many Requests` (Rate limited — inspect `Retry-After` header)
     - `500 Internal Server Error`, `502 Bad Gateway`, `503 Service Unavailable`, `504 Gateway Timeout`.

2. **Asynchronous Polling Workflows in Modern Platforms**:
   When a user submits 500 patent numbers in JUNE:
   - **Step 1**: The backend accepts the request and returns a `requestId` with status `QUEUED` / `IN_PROGRESS`.
   - **Step 2**: The client polls `GET /api/v1/tasks/{requestId}` until status becomes `COMPLETED` or `FAILED`.
   - **Step 3**: The client queries `GET /api/v1/tasks/{requestId}/results` to fetch the authoritative JSON payload.

---

## 3. Module 2: Java API Testing with REST Assured

**REST Assured** is the industry-standard Java DSL for testing RESTful services.

### Core Concepts to Learn:
1. **Given-When-Then BDD Syntax**:
   ```java
   Response response = given()
       .baseUri("https://api-qa.trexoglobal.com")
       .header("Authorization", "Bearer " + token)
       .contentType(ContentType.JSON)
       .pathParam("requestId", "REQ-12345")
   .when()
       .get("/api/v1/tasks/{requestId}")
   .then()
       .statusCode(200)
       .extract().response();
   ```

2. **RequestSpecification & ResponseSpecification**:
   Avoid code repetition by defining reusable specifications:
   ```java
   RequestSpecification defaultSpec = new RequestSpecBuilder()
       .setBaseUri(config.getProperty("api.baseUrl"))
       .addHeader("Authorization", "Bearer " + token)
       .setContentType(ContentType.JSON)
       .build();
   ```

3. **Logging & Diagnostics**:
   - `given().log().ifValidationFails()` or `given().log().all()` for debugging failing API calls.

---

## 4. Module 3: JSON Manipulation, Schema Validation & JsonPath

Unlike Excel cells that have strict `(row, col)` coordinates, API data is structured hierarchically.

### 1. Jayway JsonPath
Learn to write expressions to query complex JSON trees:
- Single field: `$.status`
- Nested field: `$.data.patentDetails.filingDate`
- Array element by index: `$.records[0].applicationNumber`
- Filter expression: `$.records[?(@.applicationNumber == '16520775')].status`
- Length / Aggregations: `$.records.length()`

### 2. Jackson Databind (`ObjectMapper` & `JsonNode`)
For dynamic or schema-flexible responses:
```java
ObjectMapper mapper = new ObjectMapper();
JsonNode rootNode = mapper.readTree(responseBodyString);
String status = rootNode.path("status").asText();
JsonNode recordsArray = rootNode.path("records");
for (JsonNode record : recordsArray) {
    String patentId = record.path("patentId").asText();
}
```

### 3. JSONAssert (SkyScreamer)
Compare complex expected JSON objects with actual API responses:
```java
// LENIENT: Verifies expected fields match, ignores additional unexpected fields or different order
JSONAssert.assertEquals(expectedJsonStr, actualJsonStr, JSONCompareMode.LENIENT);

// STRICT: Exact match including field order and strict array element positioning
JSONAssert.assertEquals(expectedJsonStr, actualJsonStr, JSONCompareMode.STRICT);
```

---

## 5. Module 4: Authentication, Tokens & Security Lifecycle

### Core Concepts to Master:
1. **OAuth 2.0 & JWT (JSON Web Tokens)**:
   - Understand JWT components: `Header.Payload.Signature` (Base64Url encoded).
   - Inspect the `exp` (expiration timestamp) claim without needing the secret key to proactively refresh tokens.
2. **Thread-Safe Token Manager**:
   - Use double-checked locking or `ReentrantLock` so parallel test threads share a single cached token without triggering race conditions or hitting rate limits.
3. **Environment Security**:
   - Read API secrets from JVM system properties (`-Dapi.clientSecret=...`) or environment variables rather than hardcoding in Git.

---

## 6. Module 5: Advanced Software Design Patterns for Test Automation

### 1. Strategy Pattern (`IVerificationStrategy`)
Allows running tests in `API`, `LOCAL` (Excel/PDF files), or `HYBRID` mode with a simple config flag (`verification.mode=API`).

```mermaid
classDiagram
    class IVerificationStrategy {
        <<interface>>
        +verify(ScenarioContext ctx) VerificationResult
    }
    class ApiVerificationStrategy {
        +verify(ScenarioContext ctx)
    }
    class LocalFileVerificationStrategy {
        +verify(ScenarioContext ctx)
    }
    IVerificationStrategy <|.. ApiVerificationStrategy
    IVerificationStrategy <|.. LocalFileVerificationStrategy
```

### 2. Builder Pattern for Scenario Definitions
Expand [ScenarioConfig](file:///c:/Users/YashShrivastava%28Trex/Trexo-Automation/trexo-selenium%20-%20JUNE/JUNE%20Smoke/JUNE/JUNE%20Smoke/src/test/java/test/ScenarioConfig.java) with fluent API verification criteria:
```java
ScenarioConfig scenario = ScenarioConfig.builder("Scenario 1 (valid)")
    .input("16520775,16994325")
    .expectedApiField("status", "COMPLETED")
    .expectedApiField("totalRecords", 2)
    .expectedApiField("records[0].status", "PUBLISHED")
    .build();
```

---

## 7. Module 6: Asynchronous Polling, Resilience & Awaitility

Instead of using `Thread.sleep()`, implement non-blocking condition polling using **Awaitility** or custom polling loops:

```java
import static org.awaitility.Awaitility.await;
import java.time.Duration;

await()
    .atMost(Duration.ofSeconds(180))
    .pollInterval(Duration.ofSeconds(3))
    .pollDelay(Duration.ofSeconds(2))
    .until(() -> {
        Response r = given().spec(spec).get("/tasks/" + requestId);
        return "COMPLETED".equalsIgnoreCase(r.jsonPath().getString("status"));
    });
```

---

## 8. Module 7: Step-by-Step Hands-On Learning Schedule (4-Week Plan)

```
Week 1: Core REST Fundamentals & REST Assured Basics
 ├── Day 1-2: HTTP Methods, Status Codes & Headers in Postman/curl
 ├── Day 3-4: REST Assured syntax, Given-When-Then, RequestSpecBuilder
 └── Day 5: Write your first 5 automated GET/POST API tests in Java

Week 2: JSON Parsing, JsonPath & Jackson Databind
 ├── Day 1-2: JsonPath filtering, complex arrays, aggregations
 ├── Day 3-4: Jackson ObjectMapper, JsonNode tree model & POJO mapping
 └── Day 5: JSONAssert lenient vs strict comparisons

Week 3: Auth Lifecycle & Asynchronous Polling
 ├── Day 1-2: OAuth2 Client Credentials & JWT Token parsing
 ├── Day 3-4: Thread-safe AuthManager singleton with auto-refresh
 └── Day 5: Polling engine with timeouts, retry jitter, and Awaitility

Week 4: Refactoring JUNE Automation Framework
 ├── Day 1-2: Implement IVerificationStrategy & ApiVerificationEngine
 ├── Day 3: Wire into AbstractWorkflowTest and DataComparisonReportStore
 ├── Day 4: Run US Patent & AU Trademark in HYBRID mode
 └── Day 5: Validate Extent and Email Report HTML synchronization
```

---

## 9. Recommended Books, Official Docs & Free Courses

### 📚 Books:
1. **"RESTful Web Services"** by Leonard Richardson & Sam Ruby.
2. **"Java Testing with Spock and REST Assured"** by Konstantinos Kapelonis.
3. **"Clean Code" & "Design Patterns (GoF)"** (for Strategy, Factory, and Builder patterns).

### 🌐 Official Documentation:
- **REST Assured**: [https://rest-assured.io/](https://rest-assured.io/)
- **Jayway JsonPath**: [https://github.com/json-path/JsonPath](https://github.com/json-path/JsonPath)
- **Jackson Databind**: [https://github.com/FasterXML/jackson-databind](https://github.com/FasterXML/jackson-databind)
- **Awaitility**: [http://www.awaitility.org/](http://www.awaitility.org/)

### 🎓 Recommended Practice Platforms:
- **ReqRes (Free Mock API for Testing)**: [https://reqres.in/](https://reqres.in/)
- **JSONPlaceholder**: [https://jsonplaceholder.typicode.com/](https://jsonplaceholder.typicode.com/)
- **Postman Learning Center & API 101**: [https://learning.postman.com/](https://learning.postman.com/)
