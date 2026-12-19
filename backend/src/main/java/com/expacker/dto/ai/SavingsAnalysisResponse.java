package com.expacker.dto.ai;

import lombok.*;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SavingsAnalysisResponse {
    private BigDecimal currentMonthSpend;
    private BigDecimal previousMonthSpend;
    private BigDecimal averageDailySpend;
    private BigDecimal monthlyBudgetLimit;
    private BigDecimal estimatedMonthlySavingsPotential;
    private BigDecimal estimatedSixMonthSavingsPotential;
    private boolean budgetExceedRisk;
    private List<String> factualObservations;
    private List<SavingsRecommendationDto> recommendations;
    private String disclaimer;

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class SavingsRecommendationDto {
        private String category;
        private String observation;
        private BigDecimal potentialMonthlySavings;
        private boolean discretionary;
    }
}
