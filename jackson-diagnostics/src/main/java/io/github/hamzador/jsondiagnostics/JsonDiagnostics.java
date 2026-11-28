package io.github.hamzador.jsondiagnostics;

import com.fasterxml.jackson.core.JsonLocation;
import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.fasterxml.jackson.databind.exc.MismatchedInputException;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;

import java.util.List;
import java.util.Objects;

/** Converts Jackson 2.x exceptions to structured diagnostics. */
public final class JsonDiagnostics {
    private JsonDiagnostics() {
    }

    /**
     * Describes a Jackson failure without retaining its payload or original exception.
     *
     * @param exception the original Jackson processing exception
     * @return a diagnostic whose pointer can contain input-derived property names
     */
    public static JsonDiagnostic explain(JsonProcessingException exception) {
        Objects.requireNonNull(exception, "exception");
        DiagnosticCode code = classify(exception);
        Class<?> target = exception instanceof MismatchedInputException mismatch
                ? mismatch.getTargetType() : null;
        String expectedType = target == null ? null : target.getTypeName();
        JsonLocation location = exception.getLocation();

        return new JsonDiagnostic(
                code,
                pointer(exception),
                expectedType,
                location == null ? null : positiveOrNull(location.getLineNr()),
                location == null ? null : positiveOrNull(location.getColumnNr()),
                message(code, expectedType));
    }

    private static DiagnosticCode classify(JsonProcessingException exception) {
        if (exception instanceof UnrecognizedPropertyException) {
            return DiagnosticCode.UNKNOWN_PROPERTY;
        }
        if (exception instanceof InvalidFormatException invalid
                && invalid.getTargetType() != null && invalid.getTargetType().isEnum()) {
            return DiagnosticCode.INVALID_ENUM_VALUE;
        }
        if (exception instanceof MismatchedInputException) {
            return DiagnosticCode.TYPE_MISMATCH;
        }
        if (exception instanceof JsonParseException) {
            return DiagnosticCode.MALFORMED_JSON;
        }
        return DiagnosticCode.UNCLASSIFIED;
    }

    private static String pointer(JsonProcessingException exception) {
        if (!(exception instanceof JsonMappingException mapping)) {
            return null;
        }
        List<JsonMappingException.Reference> path = mapping.getPath();
        if (path.isEmpty()) {
            return null;
        }

        StringBuilder pointer = new StringBuilder();
        for (JsonMappingException.Reference reference : path) {
            if (reference.getFieldName() != null) {
                pointer.append('/').append(reference.getFieldName()
                        .replace("~", "~0").replace("/", "~1"));
            } else if (reference.getIndex() >= 0) {
                pointer.append('/').append(reference.getIndex());
            } else {
                break;
            }
        }
        return pointer.isEmpty() ? null : pointer.toString();
    }

    private static Integer positiveOrNull(int value) {
        return value > 0 ? value : null;
    }

    private static String message(DiagnosticCode code, String expectedType) {
        return switch (code) {
            case MALFORMED_JSON -> "The input is malformed JSON.";
            case TYPE_MISMATCH -> expectedType == null
                    ? "The JSON value is incompatible with the Java target."
                    : "The JSON value is incompatible with " + expectedType + ".";
            case INVALID_ENUM_VALUE -> "The JSON value is not accepted by the target enum.";
            case UNKNOWN_PROPERTY -> "The Java target does not recognize the JSON property.";
            case UNCLASSIFIED -> "Jackson could not process the JSON input.";
        };
    }
}
