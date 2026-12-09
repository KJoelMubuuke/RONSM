package com.learningplatform.restapi.http;

import com.learningplatform.accounts.application.AuthenticationService;
import com.learningplatform.sharedkernel.AccessDeniedException;
import com.learningplatform.sharedkernel.Actor;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.util.Objects;

/**
 * Lets a controller method take the signed-in {@link Actor} as a parameter. It reads the bearer token and asks
 * Accounts who it belongs to (FR-009). With no token, or one that is unknown, expired or signed out, the request
 * gets 401 and the method never runs.
 */
public final class SignedInActorResolver implements HandlerMethodArgumentResolver {

    private static final String ATTRIBUTE = SignedInActorResolver.class.getName() + ".actor";

    private final AuthenticationService authentication;

    public SignedInActorResolver(AuthenticationService authentication) {
        this.authentication = Objects.requireNonNull(authentication);
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType() == Actor.class;
    }

    @Override
    public Actor resolveArgument(MethodParameter parameter, ModelAndViewContainer container, NativeWebRequest request,
                                 WebDataBinderFactory binderFactory) {
        String token = BearerToken.from(request.getHeader(HttpHeaders.AUTHORIZATION))
                .orElseThrow(() -> new AccessDeniedException(
                        "Sign in first, then send the session token as 'Authorization: Bearer <token>'"));
        Actor actor = authentication.authenticate(token);
        request.setAttribute(ATTRIBUTE, actor, RequestAttributes.SCOPE_REQUEST);
        return actor;
    }

    /** True once this request's token was accepted: an access error after that means "not allowed" (403). */
    static boolean isSignedIn(WebRequest request) {
        return request.getAttribute(ATTRIBUTE, RequestAttributes.SCOPE_REQUEST) != null;
    }
}
