package com.expacker.dto.ai;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BudgetPlanResponse {
    private BigDecimal availableAmount;
    private int days;
    private BigDecimal savingsBuffer;
    private BigDecimal spendableBudget;
    private BigDecimal dailySpendingLimit;
    private BigDecimal historicalDailyAverage;
    private boolean basedOnHistoricalData;
    private List<CategoryAllocationDto> allocations;
    private String explanation;
    private String clarifyingQuestion;

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class CategoryAllocationDto {
        private String category;
        private BigDecimal allocatedAmount;
        private double percentage;
        private BigDecimal historicalSharePct;
    }
}
