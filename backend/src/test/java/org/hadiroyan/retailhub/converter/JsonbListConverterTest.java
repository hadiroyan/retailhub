package org.hadiroyan.retailhub.converter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class JsonbListConverterTest {

    JsonbListConverter converter = new JsonbListConverter();

    // convertToDatabaseColumn()
    @Test
    void should_convert_list_to_json() {
        assertEquals("[\"products/a\",\"products/b\"]",
                converter.convertToDatabaseColumn(List.of("products/a", "products/b")));
    }

    @Test
    void should_convert_empty_or_null_list_to_empty_json_array() {
        assertEquals("[]", converter.convertToDatabaseColumn(null));
        assertEquals("[]", converter.convertToDatabaseColumn(List.of()));
    }

    // convertToEntityAttribute()
    @Test
    void should_convert_json_to_list() {
        assertEquals(List.of("products/a", "products/b"),
                converter.convertToEntityAttribute("[\"products/a\", \"products/b\"]"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = { "", " ", "not-json", "{\"a\":1}" })
    void should_return_empty_list_when_json_is_missing_or_invalid(String dbData) {
        assertTrue(converter.convertToEntityAttribute(dbData).isEmpty());
    }
}
