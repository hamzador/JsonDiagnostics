# Troubleshoot Jackson deserialization errors in Java

Start with the exception class, then use the field path or line and column to find the offending input. This guide applies to Jackson 2.x and is usable before JsonDiagnostics is released.

## MismatchedInputException when Jackson expects a string

If a Java field is a `String` and the JSON value is an object, Jackson normally raises `MismatchedInputException`. Compare the JSON shape with the Java model at the reported path.

```json
{"address":{"postalCode":{"value":"69001"}}}
```

For a string field, change the payload to:

```json
{"address":{"postalCode":"69001"}}
```

If the object is part of the API contract, model it with a Java type that contains a `value` property. Jackson coercion settings can affect other type mismatches.

## InvalidFormatException for an enum value

Given `enum Status { ACTIVE, INACTIVE }`, a default mapper rejects the value in `{"status":"ACTVE"}`. Send `"ACTIVE"`. If the wire format intentionally uses a different spelling, map that spelling explicitly. Jackson settings, annotations, or custom deserializers can change which enum values are accepted.

## UnrecognizedPropertyException for an unknown JSON field

If the model exposes a `status` property, `{"stauts":"ACTIVE"}` has a misspelled key. Correct it to `{"status":"ACTIVE"}`. If the producer intentionally added a field, update the Java model or choose an unknown-field policy for your API. Jackson raises this exception only when the mapper rejects the extra property.

## JsonParseException for malformed JSON

A strict JSON parser rejects `{"status":"ACTIVE",}` because of the trailing comma. Remove it to produce valid JSON. Use the line and column reported by Jackson to find the area that needs attention. Jackson can detect a syntax error before it has a complete path to the field.

## How to get the JSON field path from a Jackson exception

For mapping failures, inspect `JsonMappingException.getPath()`. Each reference can provide a field name or an array index. A location, when available, comes from `JsonProcessingException.getLocation()`. In Spring MVC, a JSON read failure may be wrapped in `HttpMessageNotReadableException`; inspect the cause chain for the underlying Jackson exception.

When converting a path to RFC 6901 JSON Pointer, replace `~` with `~0` and `/` with `~1` in each field name. For example, the field `a/b` at the root becomes `/a~1b`. Test against the path and exception type so your tests can survive changes to exception wording.

[See the proposed JsonDiagnostics API and diagnostic format](../README.md).
