package com.learningplatform.restapi;

import com.learningplatform.accounts.application.AuthenticationService;
import com.learningplatform.restapi.http.SignedInActorResolver;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

/**
 * Everything HTTP: the controllers in the sub-packages, the error format, and how a request's session token becomes
 * the signed-in Actor. Bootstrap imports this class and provides the use-case services; this module never builds
 * services or adapters itself.
 */
@Configuration(proxyBeanMethods = false)
@ComponentScan
public class RestApiConfiguration implements WebMvcConfigurer {

    private final AuthenticationService authentication;

    public RestApiConfiguration(AuthenticationService authentication) {
        this.authentication = authentication;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(new SignedInActorResolver(authentication));
    }
}
