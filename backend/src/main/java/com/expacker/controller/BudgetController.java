package com.expacker.controller;

import com.expacker.dto.BudgetRequest;
import com.expacker.dto.BudgetResponse;
import com.expacker.service.BudgetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/budget")
@RequiredArgsConstructor
@Tag(name = "Budget Controller", description = "APIs for managing monthly spending budgets")
public class BudgetController {

    private final BudgetService budgetService;

    @GetMapping
    @Operation(summary = "Get current month's budget", description = "Retrieves the configured budget and active spending status for the current month")
    public ResponseEntity<BudgetResponse> getBudgetStatus() {
        return ResponseEntity.ok(budgetService.getBudgetStatus());
    }

    @PostMapping
    @Operation(summary = "Set current month's budget", description = "Configures a new budget limit for the current month")
    public ResponseEntity<BudgetResponse> createBudget(@Valid @RequestBody BudgetRequest request) {
        BudgetResponse response = budgetService.createBudget(request);
        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @PutMapping
    @Operation(summary = "Update current month's budget", description = "Modifies the budget limit for the current month")
    public ResponseEntity<BudgetResponse> updateBudget(@Valid @RequestBody BudgetRequest request) {
        return ResponseEntity.ok(budgetService.updateBudget(request));
    }
}
