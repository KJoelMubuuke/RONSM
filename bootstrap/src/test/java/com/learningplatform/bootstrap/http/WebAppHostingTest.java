package com.learningplatform.bootstrap.http;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The API's server also serves the screens (A-46), so students whose network cannot reach the web app's own host can
 * still use it. Screens and API share one address, as with frontend/server.js.
 */
@TestPropertySource(properties = "platform.web.files=../frontend/src")
class WebAppHostingTest extends ApiTest {

    private static final String STUDENT_LOGIN = "/accounts/pages/student-login/StudentLogin.html";

    private HttpResponse<String> open(String path, String... headers) throws IOException, InterruptedException {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (headers.length > 0) {
            request.headers(headers);
        }
        return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    /** SRS 7.3: no page inside another site's frame, no guessing a file's type, no address passed to other sites. */
    @Test
    void everyAnswerCarriesTheSecurityHeaders() throws Exception {
        for (String path : List.of(STUDENT_LOGIN, "/api/health", "/api/no-such-thing")) {
            HttpResponse<String> answer = open(path);

            assertEquals("SAMEORIGIN", answer.headers().firstValue("X-Frame-Options").orElse(""), path);
            assertEquals("nosniff", answer.headers().firstValue("X-Content-Type-Options").orElse(""), path);
            assertEquals("same-origin", answer.headers().firstValue("Referrer-Policy").orElse(""), path);
        }
    }

    @Test
    void theAddressItselfOpensTheStudentLogin() throws Exception {
        HttpResponse<String> home = open("/");

        assertEquals(302, home.statusCode(), "browsers must not remember the first screen for ever");
        assertTrue(home.headers().firstValue("Location").orElse("").endsWith(STUDENT_LOGIN));
    }

    @Test
    void aScreenAndItsScriptsAreServed() throws Exception {
        HttpResponse<String> screen = open(STUDENT_LOGIN);
        HttpResponse<String> script = open("/accounts/ui/accounts.js");

        assertEquals(200, screen.statusCode());
        assertTrue(screen.headers().firstValue("Content-Type").orElse("").startsWith("text/html"));
        assertTrue(screen.body().contains("<title>Student Login — RONSM"), "the sign-in screen itself, found by its title");
        assertEquals(200, script.statusCode());
        assertTrue(script.headers().firstValue("Content-Type").orElse("").contains("javascript"), "browsers refuse modules of another type");
    }

    @Test
    void aBrowserKeepsItsCopyButAsksWhetherItChanged() throws Exception {
        HttpResponse<String> first = open(STUDENT_LOGIN);

        assertEquals("no-cache", first.headers().firstValue("Cache-Control").orElse(""));
        assertEquals(304, open(STUDENT_LOGIN, "If-Modified-Since",
                first.headers().firstValue("Last-Modified").orElseThrow()).statusCode());
    }

    /** A-51: Android opens the site full screen in the RONSM app only when the site names the app here. */
    @Test
    void theSiteNamesItsAndroidApp() throws Exception {
        HttpResponse<String> links = open("/.well-known/assetlinks.json");

        assertEquals(200, links.statusCode());
        assertTrue(links.headers().firstValue("Content-Type").orElse("").startsWith("application/json"));
        assertTrue(links.body().contains("com.ronsm.app"));
    }

    @Test
    void browsersFindTheSiteIconWhereTheyLookFirst() throws Exception {
        HttpResponse<String> icon = open("/favicon.ico");
        HttpResponse<String> drawing = open("/shared/ui/favicon.svg");

        assertEquals(200, icon.statusCode());
        assertTrue(icon.headers().firstValue("Content-Type").orElse("").startsWith("image/"));
        assertEquals(200, drawing.statusCode());
        assertTrue(drawing.headers().firstValue("Content-Type").orElse("").startsWith("image/svg+xml"));
    }

    @Test
    void theApiAnswersAtTheSameAddress() throws Exception {
        assertEquals(200, http.get("/api/health", null).status());
        assertEquals(401, http.get("/api/me", null).status());
        assertEquals(404, http.get("/api/no-such-path", null).status());
    }

    @Test
    void nothingOutsideTheScreensIsServed() throws Exception {
        for (String path : new String[] {"/../package.json", "/%2e%2e/package.json", "/..%2fpackage.json", "/application.properties", "/no-such-screen.html"}) {
            assertFalse(open(path).statusCode() == 200, path);
        }
    }

    @Test
    void theContainerCarriesTheScreens() throws Exception {
        String dockerfile = Files.readString(Path.of("../Dockerfile"));

        assertTrue(dockerfile.contains("COPY frontend/src site"));
        assertTrue(dockerfile.contains("PLATFORM_WEB_FILES=/app/site"));
        assertFalse(Files.readAllLines(Path.of("../.dockerignore")).contains("frontend"), "the build must see the screens");
    }
}
