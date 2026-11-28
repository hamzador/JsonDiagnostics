# JsonDiagnostics — Jackson deserialization errors for Java

**Find the JSON field that failed to deserialize, see the expected Java type, and get a stable error code for logs, tests, or API responses.**

JsonDiagnostics is a Java library in design for applications using Jackson's `ObjectMapper`. The examples below describe the proposed API and output. Maven installation instructions will be added with the first release.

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

With a model that declares `postalCode` as a `String`, the proposed diagnostic looks like this:

```json
{
  "code": "TYPE_MISMATCH",
  "pointer": "/customers/1/address/postalCode",
  "expectedJavaType": "java.lang.String",
  "message": "Expected a string at /customers/1/address/postalCode."
}
```

JSON Pointer array indexes start at zero, so `/customers/1` points to the second customer. To fix this payload, send `"postalCode": "69001"` or change the Java model if the object is the intended contract.

## Proposed Java API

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

## Planned diagnostics for the first release

| Case | Jackson exception | Proposed code | Example fix |
| --- | --- | --- | --- |
| Malformed JSON | `JsonParseException` | `MALFORMED_JSON` | Remove a trailing comma when strict JSON parsing is enabled. |
| Incompatible input | `MismatchedInputException` | `TYPE_MISMATCH` | Send a JSON string for a Java `String` field. |
| Invalid enum value | `InvalidFormatException` with an enum target | `INVALID_ENUM_VALUE` | Send a value accepted by the mapper's enum configuration. |
| Unknown property | `UnrecognizedPropertyException` | `UNKNOWN_PROPERTY` | Correct a misspelled property such as `stauts`. |

## Diagnostic contract

- **Code** is stable across message wording changes. Specific exceptions take precedence over broader mapping failures. Unclassified Jackson processing errors receive `UNCLASSIFIED`.
- **Pointer** follows RFC 6901, including escaped property names. An empty string denotes a known root path. The field is omitted when Jackson supplies no usable path. It represents Jackson's reported path and can be partial.
- **Expected Java type and location** are included when Jackson provides them. Line and column are one-based. The received JSON kind can be added when reliably available without interpreting exception text.
- **Messages** use library-owned templates. Diagnostics omit raw payload values, source excerpts, and Jackson's original message by default. Property names can come from input, so applications should decide whether to expose pointers outside their service.

## Documentation and roadmap

- [Troubleshoot common Jackson deserialization errors](docs/jackson-deserialization-errors.md)
- First release planned as a single Maven module for Jackson 2.x. Supported Java and Jackson versions will be listed once verified.
- A Spring Boot integration is planned after the core release. It would let applications opt into returning selected diagnostic fields via Spring's `ProblemDetail`.

Have a Jackson error you would like the library to explain? [Open a GitHub issue](https://github.com/hamzador/JsonDiagnostics/issues/new) with a minimal Java model, a synthetic JSON example, and your Jackson version.
