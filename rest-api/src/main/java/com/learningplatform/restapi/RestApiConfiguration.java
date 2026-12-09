package com.learningplatform.restapi;

import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

/**
 * Everything HTTP: the controllers in the sub-packages and the error format. Bootstrap imports this class and
 * provides the use-case services; this module never builds services or adapters itself.
 */
@Configuration(proxyBeanMethods = false)
@ComponentScan
public class RestApiConfiguration {
}
