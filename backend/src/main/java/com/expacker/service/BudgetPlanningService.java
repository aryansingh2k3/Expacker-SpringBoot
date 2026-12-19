package com.expacker.service;

import com.expacker.dto.ai.AiInsightsResponse;
import com.expacker.dto.ai.AiInsightsResponse.CategoryAnalysisDto;
import com.expacker.dto.ai.BudgetPlanRequest;
import com.expacker.dto.ai.BudgetPlanResponse;
import com.expacker.dto.ai.BudgetPlanResponse.CategoryAllocationDto;
import com.expacker.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
public class BudgetPlanningService {

    private static final Map<String, Double> DEFAULT_CATEGORY_WEIGHTS = new LinkedHashMap<>();

    static {
        DEFAULT_CATEGORY_WEIGHTS.put("Food", 0.35);
        DEFAULT_CATEGORY_WEIGHTS.put("Transport", 0.18);
        DEFAULT_CATEGORY_WEIGHTS.put("Bills", 0.20);
        DEFAULT_CATEGORY_WEIGHTS.put("Shopping", 0.14);
        DEFAULT_CATEGORY_WEIGHTS.put("Other", 0.13);
    }

    private final ExpenseAnalyticsService analyticsService;
    private final AuthService authService;

    @Transactional(readOnly = true)
    public BudgetPlanResponse createBudgetPlan(BudgetPlanRequest request) {
        User currentUser = authService.getAuthenticatedUser();
        return computeBudgetPlan(currentUser, request);
    }

    public BudgetPlanResponse computeBudgetPlan(User user, BudgetPlanRequest request) {
        BigDecimal availableAmount = request.getAvailableAmount().setScale(2, RoundingMode.HALF_UP);
        int days = request.getDays();
        boolean fixedIncluded = Boolean.TRUE.equals(request.getFixedObligationsIncluded());

        AiInsightsResponse insights = analyticsService.computeInsights(user, LocalDate.now());
        BigDecimal historicalDailyAvg = insights.getDaily().getDailyAverageOverall();

        // Reserve savings buffer (20% baseline, or 15% if user confirmed fixed obligations also come out of this pool)
        double bufferRate = fixedIncluded ? 0.15 : 0.20;
        BigDecimal savingsBuffer = availableAmount
                .multiply(BigDecimal.valueOf(bufferRate))
                .setScale(2, RoundingMode.DOWN)
                .min(availableAmount);
        BigDecimal spendableBudget = availableAmount.subtract(savingsBuffer).setScale(2, RoundingMode.HALF_UP);
        BigDecimal dailyLimit = spendableBudget.divide(BigDecimal.valueOf(days), 2, RoundingMode.DOWN);

        Map<String, BigDecimal> categoryTotals = insights.getCategoryTotals();
        boolean hasHistory = categoryTotals != null && !categoryTotals.isEmpty()
                && categoryTotals.values().stream().anyMatch(v -> v.compareTo(BigDecimal.ZERO) > 0);

        List<CategoryAllocationDto> allocations = new ArrayList<>();

        if (hasHistory) {
            BigDecimal totalHistory = categoryTotals.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            List<Map.Entry<String, BigDecimal>> entries = new ArrayList<>(categoryTotals.entrySet());
            BigDecimal allocatedSoFar = BigDecimal.ZERO;

            for (int i = 0; i < entries.size(); i++) {
                Map.Entry<String, BigDecimal> entry = entries.get(i);
                BigDecimal shareRatio = entry.getValue().divide(totalHistory, 6, RoundingMode.HALF_UP);
                BigDecimal remainingSpendable = spendableBudget.subtract(allocatedSoFar).max(BigDecimal.ZERO);
                BigDecimal allocated;
                if (i == entries.size() - 1) {
                    allocated = remainingSpendable.setScale(2, RoundingMode.HALF_UP);
                } else {
                    allocated = spendableBudget.multiply(shareRatio)
                            .setScale(2, RoundingMode.DOWN)
                            .min(remainingSpendable);
                    allocatedSoFar = allocatedSoFar.add(allocated);
                }
                double pctOfAvailable = availableAmount.compareTo(BigDecimal.ZERO) > 0
                        ? allocated.multiply(BigDecimal.valueOf(100)).divide(availableAmount, 2, RoundingMode.HALF_UP).doubleValue()
                        : 0.0;
                BigDecimal histPct = shareRatio.multiply(BigDecimal.valueOf(100)).setScale(2, RoundingMode.HALF_UP);

                allocations.add(CategoryAllocationDto.builder()
                        .category(entry.getKey())
                        .allocatedAmount(allocated)
                        .percentage(pctOfAvailable)
                        .historicalSharePct(histPct)
                        .build());
            }
        } else {
            List<Map.Entry<String, Double>> entries = new ArrayList<>(DEFAULT_CATEGORY_WEIGHTS.entrySet());
            BigDecimal allocatedSoFar = BigDecimal.ZERO;
            for (int i = 0; i < entries.size(); i++) {
                Map.Entry<String, Double> entry = entries.get(i);
                BigDecimal remainingSpendable = spendableBudget.subtract(allocatedSoFar).max(BigDecimal.ZERO);
                BigDecimal allocated;
                if (i == entries.size() - 1) {
                    allocated = remainingSpendable.setScale(2, RoundingMode.HALF_UP);
                } else {
                    allocated = spendableBudget.multiply(BigDecimal.valueOf(entry.getValue()))
                            .setScale(2, RoundingMode.DOWN)
                            .min(remainingSpendable);
                    allocatedSoFar = allocatedSoFar.add(allocated);
                }
                double pctOfAvailable = availableAmount.compareTo(BigDecimal.ZERO) > 0
                        ? allocated.multiply(BigDecimal.valueOf(100)).divide(availableAmount, 2, RoundingMode.HALF_UP).doubleValue()
                        : 0.0;
                allocations.add(CategoryAllocationDto.builder()
                        .category(entry.getKey())
                        .allocatedAmount(allocated)
                        .percentage(pctOfAvailable)
                        .historicalSharePct(BigDecimal.ZERO)
                        .build());
            }
        }

        StringBuilder explanation = new StringBuilder();
        explanation.append(String.format(
                "Out of ₹%s for %d days, ₹%s (%.0f%%) is set aside as a savings buffer, leaving ₹%s spendable (₹%s/day).",
                availableAmount, days, savingsBuffer, bufferRate * 100, spendableBudget, dailyLimit
        ));
        if (hasHistory) {
            explanation.append(String.format(
                    " Category allocations mirror your actual historical spending weights (historical daily average: ₹%s/day).",
                    historicalDailyAvg
            ));
            if (historicalDailyAvg.compareTo(dailyLimit) > 0) {
                explanation.append(String.format(
                        " Note: Your historical daily average (₹%s/day) is higher than this plan's ₹%s/day target, so trimming discretionary categories will be important.",
                        historicalDailyAvg, dailyLimit
                ));
            }
        } else {
            explanation.append(" Because no historical expenses were found yet, a balanced starter allocation was used.");
        }

        String clarifyingQuestion = request.getFixedObligationsIncluded() == null
                ? "Before locking this plan in: are fixed monthly obligations (rent, utilities, EMIs, or recurring bills) already paid, or do they also need to come out of this ₹" + availableAmount + "?"
                : null;

        return BudgetPlanResponse.builder()
                .availableAmount(availableAmount)
                .days(days)
                .savingsBuffer(savingsBuffer)
                .spendableBudget(spendableBudget)
                .dailySpendingLimit(dailyLimit)
                .historicalDailyAverage(scale2(historicalDailyAvg))
                .basedOnHistoricalData(hasHistory)
                .allocations(allocations)
                .explanation(explanation.toString())
                .clarifyingQuestion(clarifyingQuestion)
                .build();
    }

    private BigDecimal scale2(BigDecimal val) {
        return val == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : val.setScale(2, RoundingMode.HALF_UP);
    }
}
