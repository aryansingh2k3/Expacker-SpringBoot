package com.expacker.service;

import com.expacker.dto.BudgetRequest;
import com.expacker.dto.BudgetResponse;
import com.expacker.entity.Budget;
import com.expacker.entity.User;
import com.expacker.exception.ResourceNotFoundException;
import com.expacker.repository.BudgetRepository;
import com.expacker.repository.ExpenseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final ExpenseRepository expenseRepository;
    private final AuthService authService;

    @Transactional(readOnly = true)
    public BudgetResponse getBudgetStatus() {
        User currentUser = authService.getAuthenticatedUser();
        LocalDate today = LocalDate.now();
        int month = today.getMonthValue();
        int year = today.getYear();

        // 1. Fetch user-configured monthly limit
        Optional<Budget> budgetOpt = budgetRepository.findByUserAndMonthAndYear(currentUser, month, year);
        BigDecimal monthlyLimit = budgetOpt.map(Budget::getMonthlyLimit).orElse(BigDecimal.ZERO);

        // 2. Fetch current month expenses belonging to this user
        BigDecimal spent = expenseRepository.sumAmountByUserAndYearAndMonth(currentUser, year, month);

        // 3. Calculate remaining budget
        BigDecimal remainingBudget = monthlyLimit.subtract(spent);

        // 4. Calculate percentage used
        double percentageUsed = 0.0;
        if (monthlyLimit.compareTo(BigDecimal.ZERO) > 0) {
            percentageUsed = spent.multiply(BigDecimal.valueOf(100))
                    .divide(monthlyLimit, 2, RoundingMode.HALF_UP)
                    .doubleValue();
        }

        // 5. Check if exceeded
        boolean exceeded = monthlyLimit.compareTo(BigDecimal.ZERO) > 0 && spent.compareTo(monthlyLimit) > 0;

        return BudgetResponse.builder()
                .monthlyLimit(monthlyLimit)
                .currentMonthExpense(spent)
                .remainingBudget(remainingBudget)
                .percentageUsed(percentageUsed)
                .exceeded(exceeded)
                .month(month)
                .year(year)
                .build();
    }

    @Transactional
    public BudgetResponse createBudget(BudgetRequest request) {
        User currentUser = authService.getAuthenticatedUser();
        LocalDate today = LocalDate.now();
        int month = today.getMonthValue();
        int year = today.getYear();

        if (budgetRepository.findByUserAndMonthAndYear(currentUser, month, year).isPresent()) {
            throw new IllegalArgumentException("Budget for the current month is already configured. Use PUT to update it.");
        }

        Budget budget = Budget.builder()
                .monthlyLimit(request.getMonthlyLimit())
                .month(month)
                .year(year)
                .user(currentUser)
                .build();

        budgetRepository.save(budget);
        return getBudgetStatus();
    }

    @Transactional
    public BudgetResponse updateBudget(BudgetRequest request) {
        User currentUser = authService.getAuthenticatedUser();
        LocalDate today = LocalDate.now();
        int month = today.getMonthValue();
        int year = today.getYear();

        Budget budget = budgetRepository.findByUserAndMonthAndYear(currentUser, month, year)
                .orElseThrow(() -> new ResourceNotFoundException("No budget set for the current month. Use POST to create one."));

        budget.setMonthlyLimit(request.getMonthlyLimit());
        budgetRepository.save(budget);
        return getBudgetStatus();
    }
}
