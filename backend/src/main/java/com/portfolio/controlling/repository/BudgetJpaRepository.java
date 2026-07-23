package com.portfolio.controlling.repository;

import com.portfolio.controlling.model.entity.Prediction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Spring Data JPA repository for {@link Prediction} entities.
 *
 * <p>Predictions are written by {@link com.portfolio.controlling.ai.PredictionEngine}
 * after each successful call to the Python microservice and read back by
 * {@link com.portfolio.controlling.service.VarianceAnalysisService} to enrich
 * {@link com.portfolio.controlling.model.dto.BudgetVarianceDTO} responses.
 */
@Repository
public interface BudgetJpaRepository extends JpaRepository<Prediction, Long> {

    /**
     * Retrieves all predictions for a given budget, most-recent first.
     * The service layer typically picks the head of the list as the current forecast.
     */
    List<Prediction> findByBudgetIdOrderByCalculatedAtDesc(Long budgetId);
}
