package com.portfolio.controlling;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.web.client.RestTemplate;

/**
 * Root entry point for the Predictive Variance Analysis Spring Boot application.
 *
 * <p>@SpringBootApplication triggers:
 * <ul>
 *   <li>Component scanning of all sub-packages under {@code com.portfolio.controlling}</li>
 *   <li>Auto-configuration of JPA, web MVC, and validation</li>
 *   <li>Bean discovery in {@code config/}, {@code service/}, {@code controller/} etc.</li>
 * </ul>
 *
 * <p>@EnableScheduling activates all {@code @Scheduled} methods found during component
 * scanning — required for {@link com.portfolio.controlling.service.ScheduledAuditService}
 * to run its nightly Benford's Law sweep.
 *
 * <p>Two RestTemplate beans exist in this context:
 * <ul>
 *   <li>{@code restTemplate} (declared here) — plain, no base URL; used by
 *       {@link com.portfolio.controlling.ai.AiServiceClient} which builds full URLs itself.</li>
 *   <li>{@code aiRestTemplate} (declared in {@link com.portfolio.controlling.config.AppConfig})
 *       — pre-configured with the AI service base URL; used by PredictionEngine and
 *       the legacy AnomalyDetector HTTP client.</li>
 * </ul>
 * Spring resolves the two-bean ambiguity through constructor-parameter name matching:
 * a field named {@code restTemplate} receives this bean; one named {@code aiRestTemplate}
 * receives the AppConfig bean. No {@code @Qualifier} annotations are required.
 */
@SpringBootApplication
@EnableScheduling
public class ControllingApplication {

    public static void main(String[] args) {
        SpringApplication.run(ControllingApplication.class, args);
    }

    /**
     * Generic, URL-agnostic {@link RestTemplate} bean.
     *
     * <p>Intentionally carries no base URL so that callers (e.g.
     * {@link com.portfolio.controlling.ai.AiServiceClient}) can construct
     * and version their own endpoint paths without being coupled to the
     * pre-configured path handler in {@code AppConfig}.
     */
    @Bean
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }
}
