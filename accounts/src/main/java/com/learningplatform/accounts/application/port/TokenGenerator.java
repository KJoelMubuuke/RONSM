package com.learningplatform.accounts.application.port;

/** Port: produces unguessable tokens for sessions and reset codes. */
@FunctionalInterface
public interface TokenGenerator {
    String newToken();
}
