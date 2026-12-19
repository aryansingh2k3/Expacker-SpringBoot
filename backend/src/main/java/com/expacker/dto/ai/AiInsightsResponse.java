package com.expacker.dto.ai;

import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiInsightsResponse {
    private DailyAnalytics daily;
    private WeeklyAnalytics weekly;
    private MonthlyAnalytics monthly;
    private Map<String, BigDecimal> categoryTotals;
    private List<CategoryAnalysisDto> categoryAnalysis;
    private MonthlyComparisonDto monthlyComparison;
    private SpendingBehaviourDto spendingBehaviour;
    private int totalExpenseCount;

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class DailyAnalytics {
        private BigDecimal totalToday;
        private Map<String, BigDecimal> todayByCategory;
        private LocalDate highestSpendingDay;
        private BigDecimal highestSpendingDayAmount;
        private BigDecimal dailyAverageOverall;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class WeeklyAnalytics {
        private BigDecimal last7DaysTotal;
        private List<DaySpendingDto> dailyComparison;
        private LocalDate highestSpendingDay;
        private BigDecimal highestSpendingDayAmount;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class DaySpendingDto {
        private LocalDate date;
        private String dayLabel;
        private BigDecimal amount;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class MonthlyAnalytics {
        private BigDecimal currentMonthTotal;
        private BigDecimal averageDailySpending;
        private String highestCategory;
        private BigDecimal highestCategoryAmount;
        private HighestTransactionDto highestTransaction;
        private BigDecimal monthlyBudgetLimit;
        private BigDecimal remainingBudget;
        private double budgetPercentageUsed;
        private boolean budgetExceeded;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class HighestTransactionDto {
        private Long id;
        private String title;
        private String category;
        private BigDecimal amount;
        private LocalDate expenseDate;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class CategoryAnalysisDto {
        private String category;
        private BigDecimal currentMonthAmount;
        private BigDecimal previousMonthAmount;
        private BigDecimal totalAllTimeAmount;
        private double sharePercentage;
        private double monthChangePercentage;
        private int transactionCount;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class MonthlyComparisonDto {
        private String currentMonthLabel;
        private String previousMonthLabel;
        private BigDecimal currentMonthTotal;
        private BigDecimal previousMonthTotal;
        private BigDecimal difference;
        private double percentageChange;
        private List<CategoryChangeDto> biggestCategoryChanges;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class CategoryChangeDto {
        private String category;
        private BigDecimal currentAmount;
        private BigDecimal previousAmount;
        private BigDecimal difference;
        private double percentageChange;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class SpendingBehaviourDto {
        private BigDecimal weekdayTotal;
        private BigDecimal weekendTotal;
        private BigDecimal weekdayDailyAverage;
        private BigDecimal weekendDailyAverage;
        private List<UnusualSpendingDto> unusualExpenses;
        private List<RecurringExpenseDto> recurringCandidates;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class UnusualSpendingDto {
        private String title;
        private String category;
        private BigDecimal amount;
        private LocalDate expenseDate;
        private String reason;
    }

    @Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
    public static class RecurringExpenseDto {
        private String title;
        private String category;
        private BigDecimal averageAmount;
        private int occurrences;
    }
}
