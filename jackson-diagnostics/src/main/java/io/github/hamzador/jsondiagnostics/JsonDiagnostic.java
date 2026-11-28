package io.github.hamzador.jsondiagnostics;

/**
 * Structured details about a Jackson processing failure.
 *
 * @param code stable category identifier
 * @param pointer RFC 6901 pointer, or null when unavailable
 * @param expectedJavaType expected Java type name, or null when unavailable
 * @param line one-based line, or null when unavailable
 * @param column one-based column, or null when unavailable
 * @param message library-owned message without raw input values
 */
public record JsonDiagnostic(
        DiagnosticCode code,
        String pointer,
        String expectedJavaType,
        Integer line,
        Integer column,
        String message) {
}
