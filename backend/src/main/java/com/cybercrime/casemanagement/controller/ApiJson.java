package com.cybercrime.casemanagement.controller;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

final class ApiJson {
    static final ObjectMapper MAPPER = new ObjectMapper();

    private ApiJson() { }

    static <T> T read(InputStream input, Class<T> type) throws IOException {
        return MAPPER.readValue(input, type);
    }

    static byte[] bytes(Object value) throws IOException {
        return MAPPER.writeValueAsBytes(value);
    }

    static Map<String, Object> error(String code, String message) {
        return Map.of("error", code, "message", message);
    }
}
