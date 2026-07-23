package com.portfolio.controlling.model.entity;

import jakarta.persistence.*;
import lombok.*;

/**
 * Represents an organisational cost centre (Kostenstelle) within the controlling system.
 *
 * <p>A cost centre is the smallest unit of budgetary responsibility: each one is assigned
 * an {@code allocatedAmount} via {@link Budget} and accumulates actual spend through
 * {@link Transaction} records.
 */
@Entity
@Table(name = "cost_centers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CostCenter {

    /** Surrogate primary key — auto-incremented by the database. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * Human-readable name of the cost centre (e.g. "IT Infrastructure", "Marketing DACH").
     * Must be unique across the organisation.
     */
    @Column(name = "name", nullable = false, unique = true, length = 150)
    private String name;

    /**
     * Full name of the person accountable for this cost centre's budget.
     * Used for notification routing and approval workflows.
     */
    @Column(name = "department_head", nullable = false, length = 100)
    private String departmentHead;
}
