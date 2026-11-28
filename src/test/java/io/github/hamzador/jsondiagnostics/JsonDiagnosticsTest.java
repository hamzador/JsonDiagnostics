package io.github.hamzador.jsondiagnostics;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonDiagnosticsTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void reportsNestedTypeMismatchWithArrayIndex() {
        JsonDiagnostic diagnostic = explain("""
                {"customers":[{"address":{"postalCode":"75001"}},
                              {"address":{"postalCode":{"value":"69001"}}}]}
                """, CustomerBatch.class);

        assertEquals(DiagnosticCode.TYPE_MISMATCH, diagnostic.code());
        assertEquals("/customers/1/address/postalCode", diagnostic.pointer());
        assertEquals("java.lang.String", diagnostic.expectedJavaType());
        assertTrue(diagnostic.line() > 0);
        assertTrue(diagnostic.column() > 0);
    }

    @Test
    void classifiesInvalidEnumWithoutEchoingTheValue() {
        JsonDiagnostic diagnostic = explain("""
                {"status":"sensitive-test-value"}
                """, Order.class);

        assertEquals(DiagnosticCode.INVALID_ENUM_VALUE, diagnostic.code());
        assertEquals("/status", diagnostic.pointer());
        assertEquals(Status.class.getTypeName(), diagnostic.expectedJavaType());
        assertFalse(diagnostic.toString().contains("sensitive-test-value"));
    }

    @Test
    void escapesUnknownPropertyInJsonPointer() {
        JsonDiagnostic diagnostic = explain("""
                {"a~/b":"sensitive-test-value"}
                """, Order.class);

        assertEquals(DiagnosticCode.UNKNOWN_PROPERTY, diagnostic.code());
        assertEquals("/a~0~1b", diagnostic.pointer());
        assertFalse(diagnostic.toString().contains("sensitive-test-value"));
    }

    @Test
    void reportsMalformedJsonWithLocationButWithoutAFieldPath() {
        JsonDiagnostic diagnostic = explain("""
                {"status": !}
                """, Order.class);

        assertEquals(DiagnosticCode.MALFORMED_JSON, diagnostic.code());
        assertEquals(1, diagnostic.line());
        assertTrue(diagnostic.column() > 0);
        assertNull(diagnostic.pointer());
        assertNull(diagnostic.expectedJavaType());
    }

    @Test
    void omitsUnavailableMetadataForAnUnclassifiedFailure() {
        JsonMappingException exception = JsonMappingException.fromUnexpectedIOE(
                new java.io.IOException("sensitive-test-value"));
        exception.prependPath(Order.class, -1);
        exception.prependPath(CustomerBatch.class, "customers");

        JsonDiagnostic diagnostic = JsonDiagnostics.explain(exception);

        assertEquals(DiagnosticCode.UNCLASSIFIED, diagnostic.code());
        assertEquals("/customers", diagnostic.pointer());
        assertNull(diagnostic.line());
        assertNull(diagnostic.column());
        assertFalse(diagnostic.toString().contains("sensitive-test-value"));
    }

    @Test
    void omitsPathForMismatchWithoutJacksonPathReferences() {
        JsonDiagnostic diagnostic = explain("{}", String.class);

        assertEquals(DiagnosticCode.TYPE_MISMATCH, diagnostic.code());
        assertNull(diagnostic.pointer());
    }

    private JsonDiagnostic explain(String json, Class<?> target) {
        JsonProcessingException exception = assertThrows(
                JsonProcessingException.class, () -> mapper.readValue(json, target));
        return JsonDiagnostics.explain(exception);
    }

    record CustomerBatch(List<Customer> customers) {}
    record Customer(Address address) {}
    record Address(String postalCode) {}
    record Order(Status status) {}
    enum Status { ACTIVE }
}
