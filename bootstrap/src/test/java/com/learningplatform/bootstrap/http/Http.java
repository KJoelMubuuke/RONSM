package com.learningplatform.bootstrap.http;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/** A small JSON client for the HTTP tests: sends one request and returns the status, headers and parsed body. */
final class Http {

    /** One response. The body is a Map for a JSON object, a List for a JSON array, or null when there is none. */
    record Reply(int status, HttpHeaders headers, Object body) {

        @SuppressWarnings("unchecked")
        Map<String, Object> json() {
            return (Map<String, Object>) body;
        }

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> list() {
            return (List<Map<String, Object>>) body;
        }

        /** A field of the JSON object as text, or null when it is missing or null. */
        String text(String field) {
            Object value = json().get(field);
            return value == null ? null : value.toString();
        }
    }

    private final RestClient client;

    Http(int port) {
        client = RestClient.builder()
                .baseUrl("http://localhost:" + port)
                .defaultStatusHandler(HttpStatusCode::isError, (request, response) -> {
                    // no exception: the tests check error statuses themselves
                })
                .build();
    }

    Reply get(String path, String token) {
        return send(HttpMethod.GET, path, null, token);
    }

    Reply post(String path, Object body) {
        return send(HttpMethod.POST, path, body, null);
    }

    Reply post(String path, Object body, String token) {
        return send(HttpMethod.POST, path, body, token);
    }

    Reply put(String path, Object body, String token) {
        return send(HttpMethod.PUT, path, body, token);
    }

    Reply delete(String path, String token) {
        return send(HttpMethod.DELETE, path, null, token);
    }

    /** Sends the text exactly as given, as JSON: for testing malformed requests. */
    Reply postRaw(String path, String json) {
        return send(HttpMethod.POST, path, json, null);
    }

    private Reply send(HttpMethod method, String path, Object body, String token) {
        RestClient.RequestBodySpec request = client.method(method).uri(path);
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).body(body);
        }
        ResponseEntity<Object> response = request.retrieve().toEntity(Object.class);
        return new Reply(response.getStatusCode().value(), response.getHeaders(), response.getBody());
    }
}
