package com.portfolio.controlling.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.DefaultUriBuilderFactory;

/**
 * Central application configuration.
 *
 * <p>Declares infrastructure beans shared across the {@code ai/} layer:
 * <ul>
 *   <li>A pre-configured {@link RestTemplate} for synchronous HTTP calls to the
 *       Python FastAPI microservice.</li>
 * </ul>
 *
 * <p>The base URL is injected from {@code application.properties} so it can be
 * overridden per environment without code changes (e.g. via K8s ConfigMap).
 */
@Configuration
public class AppConfig {

    /**
     * Base URL of the Python AI microservice.
     * Defaults to {@code http://localhost:8000} as defined in application.properties.
     */
    @Value("${ai.service.base-url}")
    private String aiServiceBaseUrl;

    /**
     * Creates a {@link RestTemplate} pre-configured with the AI service base URL.
     *
     * <p>Using a shared, pre-configured instance avoids repeating the base URL
     * in every {@code ai/} component and centralises timeout / error-handler config here.
     *
     * @return application-scoped RestTemplate bean
     */
    @Bean
    public RestTemplate aiRestTemplate() {
        RestTemplate restTemplate = new RestTemplate();

        // Attach base URL so callers only specify the path segment (e.g. "/predict-variance")
        DefaultUriBuilderFactory factory = new DefaultUriBuilderFactory(aiServiceBaseUrl);
        factory.setEncodingMode(DefaultUriBuilderFactory.EncodingMode.VALUES_ONLY);
        restTemplate.setUriTemplateHandler(factory);

        return restTemplate;
    }
}
