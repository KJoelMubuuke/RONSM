package com.learningplatform.bootstrap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;

/**
 * Serves the web app's screens from the API's own server (A-46) when {@code platform.web.files} names their folder,
 * as the container does. Some networks cannot reach the web app's usual host; at this address the screens and the API
 * share one origin, so nothing else changes. Without the setting the server answers {@code /api} only.
 */
@Configuration
@ConditionalOnProperty("platform.web.files")
class WebAppHosting implements WebMvcConfigurer {

    /** The first screen, the same as frontend/server.js and frontend/vercel.json open. */
    private static final String HOME = "/accounts/pages/student-login/StudentLogin.html";

    private final String folder;

    WebAppHosting(@Value("${platform.web.files}") String folder) {
        this.folder = Path.of(folder).toAbsolutePath().normalize().toUri().toString();
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addRedirectViewController("/", HOME);
    }

    /** Browsers keep each file but ask whether it changed, so a new version shows at once. */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations(folder.endsWith("/") ? folder : folder + "/")
                .setCacheControl(CacheControl.noCache());
    }
}
