package com.learningplatform.bootstrap;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Turns the database address given in SPRING_DATASOURCE_URL into what the PostgreSQL driver needs. Hosts such as Neon
 * show {@code postgresql://user:password@host/db?sslmode=require&channel_binding=require}; the driver wants
 * {@code jdbc:postgresql://host/db?sslmode=require} and the account apart. An account inside the address wins over
 * SPRING_DATASOURCE_USERNAME and _PASSWORD, because it was copied together with the address.
 */
record DatabaseUrl(String url, String username, String password) {

    private static final String JDBC = "jdbc:postgresql://";

    static DatabaseUrl from(String given, String username, String password) {
        String text = given.strip();
        if (text.startsWith("psql ")) {
            text = text.substring("psql ".length()).strip();
        }
        text = text.replaceAll("^['\"]|['\"]$", "");
        if (text.startsWith("jdbc:")) {
            text = text.substring("jdbc:".length());
        }
        int scheme = text.indexOf("://");
        if (scheme < 0 || !text.substring(0, scheme).matches("postgres(ql)?")) {
            return new DatabaseUrl(given.strip(), username, password); // not ours to change
        }
        String rest = text.substring(scheme + 3);
        int slash = rest.indexOf('/');
        int at = rest.lastIndexOf('@', slash < 0 ? rest.length() : slash);
        if (at >= 0) {
            String account = rest.substring(0, at);
            rest = rest.substring(at + 1);
            int colon = account.indexOf(':');
            username = decode(colon < 0 ? account : account.substring(0, colon));
            password = colon < 0 ? password : decode(account.substring(colon + 1));
        }
        return new DatabaseUrl(JDBC + withoutChannelBinding(rest), username, password);
    }

    /** The driver does not know channel_binding (that is libpq's name); it keeps its own default. */
    private static String withoutChannelBinding(String address) {
        int question = address.indexOf('?');
        if (question < 0) {
            return address;
        }
        String kept = Arrays.stream(address.substring(question + 1).split("&"))
                .filter(parameter -> !parameter.isEmpty() && !parameter.startsWith("channel_binding="))
                .collect(Collectors.joining("&"));
        return address.substring(0, question) + (kept.isEmpty() ? "" : "?" + kept);
    }

    private static String decode(String text) {
        return URLDecoder.decode(text.replace("+", "%2B"), StandardCharsets.UTF_8);
    }

    /** For the start-up log: the address and the account, never the password. */
    String describe() {
        return url + " as " + username;
    }
}
