# JsonDiagnostics — Jackson deserialization errors for Java

**Find the JSON field that failed to deserialize, see the expected Java type, and get a stable error code for logs, tests, or API responses.**

JsonDiagnostics is a Java library for applications using Jackson's `ObjectMapper`. The current development snapshot targets Java 17+ and builds against Jackson 2.21.4.

## Build locally

Run `mvn clean install` from a checkout to run the tests and install the snapshot in your local Maven repository. Add it to your application's dependencies:

```xml
<dependency>
    <groupId>io.github.hamzador</groupId>
    <artifactId>jackson-diagnostics</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

Maven Central publication is pending.

## Why Jackson deserialization errors are hard to debug

An API returns a list of customers. One customer has an object where your model expects a string. Jackson raises a `MismatchedInputException`. Its path can identify the field, but every application that needs structured diagnostics has to translate Jackson's exception types, path references, and optional location into its own format.

### Example — object where Jackson expects a string

```json
{
  "customers": [
    { "address": { "postalCode": "75001" } },
    { "address": { "postalCode": { "value": "69001" } } }
  ]
}
```

With a model that declares `postalCode` as a `String`, the diagnostic includes these fields, shown here as JSON:

```json
{
  "code": "TYPE_MISMATCH",
  "pointer": "/customers/1/address/postalCode",
  "expectedJavaType": "java.lang.String",
  "message": "The JSON value is incompatible with java.lang.String."
}
```

JSON Pointer array indexes start at zero, so `/customers/1` points to the second customer. To fix this payload, send `"postalCode": "69001"` or change the Java model if the object is the intended contract.

## Java API

```java
import com.fasterxml.jackson.core.JsonProcessingException;
import io.github.hamzador.jsondiagnostics.JsonDiagnostic;
import io.github.hamzador.jsondiagnostics.JsonDiagnostics;
```

```java
try {
    return objectMapper.readValue(json, CustomerBatch.class);
} catch (JsonProcessingException exception) {
    JsonDiagnostic diagnostic = JsonDiagnostics.explain(exception);
    log.warn("JSON mapping failed: code={} pointer={}",
            diagnostic.code(), diagnostic.pointer());
    throw exception;
}
```

The application keeps its existing mapper and Jackson settings. The library translates failures that Jackson actually raises. For example, if the mapper ignores unknown properties, there is no unknown-property exception to explain. The original exception remains available to the application. Logging its full message or stack trace is a separate application decision.

## Supported diagnostics

| Case | Jackson exception | Diagnostic code | Example fix |
| --- | --- | --- | --- |
| Malformed JSON | `JsonParseException` | `MALFORMED_JSON` | Remove a trailing comma when strict JSON parsing is enabled. |
| Incompatible input | `MismatchedInputException` | `TYPE_MISMATCH` | Send a JSON string for a Java `String` field. |
| Invalid enum value | `InvalidFormatException` with an enum target | `INVALID_ENUM_VALUE` | Send a value accepted by the mapper's enum configuration. |
| Unknown property | `UnrecognizedPropertyException` | `UNKNOWN_PROPERTY` | Correct a misspelled property such as `stauts`. |

## Diagnostic contract

- **Code** is stable across message wording changes. Specific exceptions take precedence over broader mapping failures. Unclassified Jackson processing errors receive `UNCLASSIFIED`.
- **Pointer** follows RFC 6901, including escaped property names. The accessor returns `null` when Jackson supplies no usable path, including root-level failures without path references. It represents Jackson's reported path and can be partial.
- **Expected Java type and location** are included when Jackson provides them. Line and column are one-based. The corresponding accessors return `null` when Jackson supplies no value.
- **Messages** use library-owned templates. Diagnostics omit raw payload values, source excerpts, and Jackson's original message by default. Property names can come from input, so applications should decide whether to expose pointers outside their service.

## Spring Boot MVC — structured HTTP 400 responses

For a Spring Boot 3.5 application that already uses `spring-boot-starter-web`, install the snapshot from this repository and add:

```xml
<dependency>
    <groupId>io.github.hamzador</groupId>
    <artifactId>jackson-diagnostics-spring-boot</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

Enable the integration in `application.properties`:

```properties
jsondiagnostics.spring-mvc.enabled=true
```

For a controller that accepts `@RequestBody Order order`, where `Order` has a `Status` enum property, send an unsupported value:

```bash
curl -i http://localhost:8080/orders \
  -H 'Content-Type: application/json' \
  -H 'Accept: application/problem+json' \
  -d '{"status":"ACTVE"}'
```

The response is HTTP 400 with content type `application/problem+json`:

```json
{
  "type": "about:blank",
  "title": "Invalid JSON request body",
  "status": 400,
  "detail": "The request body could not be read as JSON.",
  "instance": "/orders",
  "code": "INVALID_ENUM_VALUE",
  "pointer": "/status"
}
```

The pointer is included when Jackson supplies it and can contain input-derived property names. The response uses a fixed description and omits raw values, the original exception text, and Java type names. A missing body follows Spring MVC's default error handling. Mapper settings still control which inputs fail, including whether unknown properties are accepted.

Controller-local exception handlers and higher-priority global advice take precedence. This includes Spring Boot's built-in advice when `spring.mvc.problemdetails.enabled=true` handles the same exception. To use JsonDiagnostics for these request-body errors, leave that Spring Boot setting at its default.

## Documentation

- [Troubleshoot common Jackson deserialization errors](docs/jackson-deserialization-errors.md)

Have a Jackson error you would like the library to explain? [Open a GitHub issue](https://github.com/hamzador/JsonDiagnostics/issues/new) with a minimal Java model, a synthetic JSON example, and your Jackson version.
