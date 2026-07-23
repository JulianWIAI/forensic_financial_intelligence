package com.portfolio.controlling.controller;

import com.portfolio.controlling.model.entity.CostCenter;
import com.portfolio.controlling.repository.CostCenterRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.NoSuchElementException;

/**
 * REST controller for cost centre (Kostenstelle) CRUD operations.
 *
 * <p>Base path: {@code /api/cost-centers}
 *
 * <p>Intentionally thin — delegates directly to the repository because cost centres
 * are reference data with no complex business rules.  If business logic is needed
 * later, introduce a dedicated service class rather than adding logic here.
 */
@RestController
@RequestMapping("/api/cost-centers")
@RequiredArgsConstructor
public class CostCenterController {

    private final CostCenterRepository costCenterRepository;

    /**
     * Returns all cost centres.
     * <pre>GET /api/cost-centers</pre>
     */
    @GetMapping
    public List<CostCenter> getAll() {
        return costCenterRepository.findAll();
    }

    /**
     * Returns a single cost centre by its primary key.
     * <pre>GET /api/cost-centers/{id}</pre>
     *
     * @throws NoSuchElementException → 404 if not found (mapped by Spring's default handler)
     */
    @GetMapping("/{id}")
    public CostCenter getById(@PathVariable Long id) {
        return costCenterRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("CostCenter not found: " + id));
    }

    /**
     * Creates a new cost centre.
     * <pre>POST /api/cost-centers</pre>
     *
     * @param costCenter request body (name and departmentHead required)
     * @return the persisted entity with its generated ID, status 201
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CostCenter create(@RequestBody @Valid CostCenter costCenter) {
        // Clear any client-supplied ID to prevent accidental overwrites of existing records
        costCenter.setId(null);
        return costCenterRepository.save(costCenter);
    }

    /**
     * Replaces an existing cost centre.
     * <pre>PUT /api/cost-centers/{id}</pre>
     *
     * @return 200 with the updated entity, or 404 if the ID does not exist
     */
    @PutMapping("/{id}")
    public ResponseEntity<CostCenter> update(
            @PathVariable Long id,
            @RequestBody @Valid CostCenter costCenter) {

        if (!costCenterRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        costCenter.setId(id);
        return ResponseEntity.ok(costCenterRepository.save(costCenter));
    }

    /**
     * Deletes a cost centre by ID.
     * <pre>DELETE /api/cost-centers/{id}</pre>
     *
     * @return 204 No Content on success, 404 if not found
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        if (!costCenterRepository.existsById(id)) {
            return ResponseEntity.notFound().build();
        }
        costCenterRepository.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
