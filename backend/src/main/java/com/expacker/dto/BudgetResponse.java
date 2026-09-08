package com.expacker.dto;

import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BudgetResponse {
    private BigDecimal monthlyLimit;
    private BigDecimal currentMonthExpense;
    private BigDecimal remainingBudget;
    private double percentageUsed;
    private boolean exceeded;
    private int month;
    private int year;
}
