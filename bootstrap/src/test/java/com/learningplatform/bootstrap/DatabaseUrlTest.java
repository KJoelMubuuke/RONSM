package com.learningplatform.bootstrap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The database address may be pasted as Neon shows it; the app turns it into what Java needs. */
class DatabaseUrlTest {

    @Test
    void aJdbcAddressIsKeptWithTheGivenAccount() {
        var settings = DatabaseUrl.from("jdbc:postgresql://db.example.org/ronsm?sslmode=require", "ronsm", "secret");
        assertEquals("jdbc:postgresql://db.example.org/ronsm?sslmode=require", settings.url());
        assertEquals("ronsm", settings.username());
        assertEquals("secret", settings.password());
    }

    @Test
    void neonsConnectionStringIsTurnedIntoAJdbcAddressAndAnAccount() {
        var settings = DatabaseUrl.from(
                "postgresql://neondb_owner:npg_Ab%40c@ep-cool-1.eu-central-1.aws.neon.tech/neondb?sslmode=require&channel_binding=require",
                "ignored", "ignored");
        assertEquals("jdbc:postgresql://ep-cool-1.eu-central-1.aws.neon.tech/neondb?sslmode=require", settings.url());
        assertEquals("neondb_owner", settings.username());
        assertEquals("npg_Ab@c", settings.password());
    }

    @Test
    void spacesQuotesAndThePsqlWordFromACopiedSnippetAreDropped() {
        var settings = DatabaseUrl.from("  psql 'postgres://u:p@host.example/db?channel_binding=require'\n", null, null);
        assertEquals("jdbc:postgresql://host.example/db", settings.url());
        assertEquals("u", settings.username());
        assertEquals("p", settings.password());
    }

    @Test
    void anAccountInsideAJdbcAddressIsTakenOutOfIt() {
        var settings = DatabaseUrl.from("jdbc:postgresql://u:p@host.example:5432/db?sslmode=require", "other", "other");
        assertEquals("jdbc:postgresql://host.example:5432/db?sslmode=require", settings.url());
        assertEquals("u", settings.username());
        assertEquals("p", settings.password());
    }

    @Test
    void theLogLineNamesTheAddressAndAccountButNeverThePassword() {
        var settings = DatabaseUrl.from("postgresql://u:topsecret@host.example/db", null, null);
        assertEquals("jdbc:postgresql://host.example/db as u", settings.describe());
    }
}
