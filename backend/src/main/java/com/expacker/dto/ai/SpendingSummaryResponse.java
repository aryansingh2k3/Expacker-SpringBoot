package com.expacker.dto.ai;

import lombok.*;

import java.math.BigDecimal;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SpendingSummaryResponse {
    private BigDecimal totalAllTime;
    private BigDecimal todayTotal;
    private BigDecimal last7DaysTotal;
    private BigDecimal currentMonthTotal;
    private BigDecimal previousMonthTotal;
    private double monthOverMonthChangePct;
    private BigDecimal dailyAverageThisMonth;
    private String topCategoryThisMonth;
    private BigDecimal remainingBudget;
    private Map<String, BigDecimal> categoryBreakdownThisMonth;
    private int transactionCount;
}
