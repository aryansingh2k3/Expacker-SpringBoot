package com.expacker.dto.ai;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SpendingForecastResponse {
    private boolean isEstimate;
    private boolean sufficientData;
    private String method;
    private BigDecimal spentSoFarThisMonth;
    private int daysElapsed;
    private int daysInMonth;
    private BigDecimal historicalDailyAverage;
    private BigDecimal currentMonthDailyAverage;
    private BigDecimal expectedMonthlyExpenses;
    private BigDecimal estimatedRemainingMonthSpending;
    private BigDecimal monthlyBudgetLimit;
    private BigDecimal potentialSavingsOrOverrun;
    private List<CategoryForecastDto> expectedCategorySpending;
    private String explanation;
    private String disclaimer;

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class CategoryForecastDto {
        private String category;
        private BigDecimal spentSoFar;
        private BigDecimal estimatedMonthEndTotal;
    }
}
