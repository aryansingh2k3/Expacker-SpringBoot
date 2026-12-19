package com.expacker.service;

import com.expacker.dto.ai.AiInsightsResponse;
import com.expacker.dto.ai.AiInsightsResponse.*;
import com.expacker.dto.ai.SavingsAnalysisResponse;
import com.expacker.dto.ai.SavingsAnalysisResponse.SavingsRecommendationDto;
import com.expacker.dto.ai.SpendingForecastResponse;
import com.expacker.dto.ai.SpendingForecastResponse.CategoryForecastDto;
import com.expacker.dto.ai.SpendingSummaryResponse;
import com.expacker.entity.Budget;
import com.expacker.entity.Expense;
import com.expacker.entity.User;
import com.expacker.repository.BudgetRepository;
import com.expacker.repository.ExpenseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ExpenseAnalyticsService {

    private static final Set<String> ESSENTIAL_CATEGORIES = Set.of(
            "bills", "utilities", "rent", "housing", "medical", "health", "healthcare", "education", "groceries", "insurance"
    );

    private final ExpenseRepository expenseRepository;
    private final BudgetRepository budgetRepository;
    private final AuthService authService;

    @Transactional(readOnly = true)
    public AiInsightsResponse getInsights() {
        User currentUser = authService.getAuthenticatedUser();
        return computeInsights(currentUser, LocalDate.now());
    }

    @Transactional(readOnly = true)
    public SpendingSummaryResponse getSpendingSummary() {
        User currentUser = authService.getAuthenticatedUser();
        AiInsightsResponse insights = computeInsights(currentUser, LocalDate.now());
        Map<String, BigDecimal> currentMonthCategoryBreakdown = new LinkedHashMap<>();
        for (CategoryAnalysisDto cat : insights.getCategoryAnalysis()) {
            if (cat.getCurrentMonthAmount().compareTo(BigDecimal.ZERO) > 0) {
                currentMonthCategoryBreakdown.put(cat.getCategory(), cat.getCurrentMonthAmount());
            }
        }

        BigDecimal allTimeTotal = insights.getCategoryTotals().values().stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return SpendingSummaryResponse.builder()
                .totalAllTime(allTimeTotal)
                .todayTotal(insights.getDaily().getTotalToday())
                .last7DaysTotal(insights.getWeekly().getLast7DaysTotal())
                .currentMonthTotal(insights.getMonthly().getCurrentMonthTotal())
                .previousMonthTotal(insights.getMonthlyComparison().getPreviousMonthTotal())
                .monthOverMonthChangePct(insights.getMonthlyComparison().getPercentageChange())
                .dailyAverageThisMonth(insights.getMonthly().getAverageDailySpending())
                .topCategoryThisMonth(insights.getMonthly().getHighestCategory())
                .remainingBudget(insights.getMonthly().getRemainingBudget())
                .categoryBreakdownThisMonth(currentMonthCategoryBreakdown)
                .transactionCount(insights.getTotalExpenseCount())
                .build();
    }

    @Transactional(readOnly = true)
    public SavingsAnalysisResponse getSavingsAnalysis() {
        User currentUser = authService.getAuthenticatedUser();
        return computeSavingsAnalysis(currentUser, LocalDate.now());
    }

    @Transactional(readOnly = true)
    public SpendingForecastResponse getSpendingForecast() {
        User currentUser = authService.getAuthenticatedUser();
        return computeSpendingForecast(currentUser, LocalDate.now());
    }

    public AiInsightsResponse computeInsights(User user, LocalDate today) {
        List<Expense> expenses = expenseRepository.findAllByUserOrderByExpenseDateDesc(user);
        YearMonth currentYm = YearMonth.from(today);
        YearMonth previousYm = currentYm.minusMonths(1);
        LocalDate weekStart = today.minusDays(6);

        BigDecimal totalToday = BigDecimal.ZERO;
        Map<String, BigDecimal> todayByCategory = new LinkedHashMap<>();
        Map<LocalDate, BigDecimal> dailyTotalsAll = new TreeMap<>();
        Map<String, BigDecimal> categoryAllTime = new LinkedHashMap<>();
        Map<String, BigDecimal> categoryCurrentMonth = new LinkedHashMap<>();
        Map<String, BigDecimal> categoryPreviousMonth = new LinkedHashMap<>();
        Map<String, Integer> categoryCounts = new LinkedHashMap<>();

        BigDecimal currentMonthTotal = BigDecimal.ZERO;
        BigDecimal previousMonthTotal = BigDecimal.ZERO;
        BigDecimal last7DaysTotal = BigDecimal.ZERO;

        Expense highestMonthlyExpense = null;
        BigDecimal weekdayTotal = BigDecimal.ZERO;
        BigDecimal weekendTotal = BigDecimal.ZERO;
        Set<LocalDate> weekdayDates = new HashSet<>();
        Set<LocalDate> weekendDates = new HashSet<>();

        for (Expense exp : expenses) {
            BigDecimal amount = exp.getAmount() != null ? exp.getAmount() : BigDecimal.ZERO;
            String category = normalizeCategory(exp.getCategory());
            LocalDate date = exp.getExpenseDate();
            if (date == null) {
                continue;
            }

            dailyTotalsAll.merge(date, amount, BigDecimal::add);
            categoryAllTime.merge(category, amount, BigDecimal::add);
            categoryCounts.merge(category, 1, Integer::sum);

            if (date.equals(today)) {
                totalToday = totalToday.add(amount);
                todayByCategory.merge(category, amount, BigDecimal::add);
            }

            if (!date.isBefore(weekStart) && !date.isAfter(today)) {
                last7DaysTotal = last7DaysTotal.add(amount);
            }

            YearMonth expYm = YearMonth.from(date);
            if (expYm.equals(currentYm)) {
                currentMonthTotal = currentMonthTotal.add(amount);
                categoryCurrentMonth.merge(category, amount, BigDecimal::add);
                if (highestMonthlyExpense == null || amount.compareTo(highestMonthlyExpense.getAmount()) > 0) {
                    highestMonthlyExpense = exp;
                }
            } else if (expYm.equals(previousYm)) {
                previousMonthTotal = previousMonthTotal.add(amount);
                categoryPreviousMonth.merge(category, amount, BigDecimal::add);
            }

            DayOfWeek dow = date.getDayOfWeek();
            if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) {
                weekendTotal = weekendTotal.add(amount);
                weekendDates.add(date);
            } else {
                weekdayTotal = weekdayTotal.add(amount);
                weekdayDates.add(date);
            }
        }

        // Daily highest & overall average
        LocalDate highestDayAll = null;
        BigDecimal highestDayAmountAll = BigDecimal.ZERO;
        for (Map.Entry<LocalDate, BigDecimal> entry : dailyTotalsAll.entrySet()) {
            if (entry.getValue().compareTo(highestDayAmountAll) > 0) {
                highestDayAmountAll = entry.getValue();
                highestDayAll = entry.getKey();
            }
        }

        BigDecimal allTimeTotal = dailyTotalsAll.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal dailyAverageOverall = BigDecimal.ZERO;
        if (!dailyTotalsAll.isEmpty()) {
            LocalDate firstDate = dailyTotalsAll.keySet().iterator().next();
            long spanDays = Math.max(1, ChronoUnit.DAYS.between(firstDate, today) + 1);
            dailyAverageOverall = allTimeTotal.divide(BigDecimal.valueOf(spanDays), 2, RoundingMode.HALF_UP);
        }

        DailyAnalytics dailyAnalytics = DailyAnalytics.builder()
                .totalToday(scale2(totalToday))
                .todayByCategory(sortMapDesc(todayByCategory))
                .highestSpendingDay(highestDayAll)
                .highestSpendingDayAmount(scale2(highestDayAmountAll))
                .dailyAverageOverall(dailyAverageOverall)
                .build();

        // Weekly comparison (last 7 days)
        List<DaySpendingDto> weeklyComparison = new ArrayList<>();
        LocalDate highestWeekDay = null;
        BigDecimal highestWeekAmount = BigDecimal.ZERO;
        for (int i = 6; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            BigDecimal dayAmt = scale2(dailyTotalsAll.getOrDefault(d, BigDecimal.ZERO));
            weeklyComparison.add(DaySpendingDto.builder()
                    .date(d)
                    .dayLabel(d.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH))
                    .amount(dayAmt)
                    .build());
            if (dayAmt.compareTo(highestWeekAmount) > 0) {
                highestWeekAmount = dayAmt;
                highestWeekDay = d;
            }
        }

        WeeklyAnalytics weeklyAnalytics = WeeklyAnalytics.builder()
                .last7DaysTotal(scale2(last7DaysTotal))
                .dailyComparison(weeklyComparison)
                .highestSpendingDay(highestWeekDay)
                .highestSpendingDayAmount(scale2(highestWeekAmount))
                .build();

        // Monthly analytics & budget
        Optional<Budget> budgetOpt = budgetRepository.findByUserAndMonthAndYear(user, today.getMonthValue(), today.getYear());
        BigDecimal monthlyBudgetLimit = budgetOpt.map(Budget::getMonthlyLimit).orElse(BigDecimal.ZERO);
        BigDecimal remainingBudget = monthlyBudgetLimit.compareTo(BigDecimal.ZERO) > 0
                ? monthlyBudgetLimit.subtract(currentMonthTotal)
                : BigDecimal.ZERO;
        double budgetPctUsed = monthlyBudgetLimit.compareTo(BigDecimal.ZERO) > 0
                ? currentMonthTotal.multiply(BigDecimal.valueOf(100))
                        .divide(monthlyBudgetLimit, 2, RoundingMode.HALF_UP)
                        .doubleValue()
                : 0.0;
        boolean budgetExceeded = monthlyBudgetLimit.compareTo(BigDecimal.ZERO) > 0
                && currentMonthTotal.compareTo(monthlyBudgetLimit) > 0;

        int daysElapsed = Math.max(1, today.getDayOfMonth());
        BigDecimal currentMonthDailyAvg = currentMonthTotal.divide(BigDecimal.valueOf(daysElapsed), 2, RoundingMode.HALF_UP);

        String highestMonthCategory = null;
        BigDecimal highestMonthCategoryAmt = BigDecimal.ZERO;
        for (Map.Entry<String, BigDecimal> entry : categoryCurrentMonth.entrySet()) {
            if (entry.getValue().compareTo(highestMonthCategoryAmt) > 0) {
                highestMonthCategoryAmt = entry.getValue();
                highestMonthCategory = entry.getKey();
            }
        }

        // Fall back to all-time highest transaction if current month has none
        Expense highestOverall = highestMonthlyExpense;
        if (highestOverall == null && !expenses.isEmpty()) {
            highestOverall = expenses.stream()
                    .max(Comparator.comparing(e -> e.getAmount() != null ? e.getAmount() : BigDecimal.ZERO))
                    .orElse(null);
        }

        HighestTransactionDto highestTxDto = highestOverall == null ? null : HighestTransactionDto.builder()
                .id(highestOverall.getId())
                .title(highestOverall.getTitle())
                .category(normalizeCategory(highestOverall.getCategory()))
                .amount(scale2(highestOverall.getAmount()))
                .expenseDate(highestOverall.getExpenseDate())
                .build();

        MonthlyAnalytics monthlyAnalytics = MonthlyAnalytics.builder()
                .currentMonthTotal(scale2(currentMonthTotal))
                .averageDailySpending(currentMonthDailyAvg)
                .highestCategory(highestMonthCategory)
                .highestCategoryAmount(scale2(highestMonthCategoryAmt))
                .highestTransaction(highestTxDto)
                .monthlyBudgetLimit(scale2(monthlyBudgetLimit))
                .remainingBudget(scale2(remainingBudget))
                .budgetPercentageUsed(budgetPctUsed)
                .budgetExceeded(budgetExceeded)
                .build();

        // Dynamic Category Analysis & Monthly Comparison
        Set<String> allCategories = new LinkedHashSet<>();
        allCategories.addAll(categoryCurrentMonth.keySet());
        allCategories.addAll(categoryPreviousMonth.keySet());
        allCategories.addAll(categoryAllTime.keySet());

        List<CategoryAnalysisDto> categoryAnalysisList = new ArrayList<>();
        List<CategoryChangeDto> categoryChanges = new ArrayList<>();

        for (String cat : allCategories) {
            BigDecimal curAmt = scale2(categoryCurrentMonth.getOrDefault(cat, BigDecimal.ZERO));
            BigDecimal prevAmt = scale2(categoryPreviousMonth.getOrDefault(cat, BigDecimal.ZERO));
            BigDecimal allAmt = scale2(categoryAllTime.getOrDefault(cat, BigDecimal.ZERO));
            double sharePct = currentMonthTotal.compareTo(BigDecimal.ZERO) > 0
                    ? curAmt.multiply(BigDecimal.valueOf(100)).divide(currentMonthTotal, 2, RoundingMode.HALF_UP).doubleValue()
                    : (allTimeTotal.compareTo(BigDecimal.ZERO) > 0
                    ? allAmt.multiply(BigDecimal.valueOf(100)).divide(allTimeTotal, 2, RoundingMode.HALF_UP).doubleValue()
                    : 0.0);
            double momPct = calculatePercentageChange(prevAmt, curAmt);

            categoryAnalysisList.add(CategoryAnalysisDto.builder()
                    .category(cat)
                    .currentMonthAmount(curAmt)
                    .previousMonthAmount(prevAmt)
                    .totalAllTimeAmount(allAmt)
                    .sharePercentage(sharePct)
                    .monthChangePercentage(momPct)
                    .transactionCount(categoryCounts.getOrDefault(cat, 0))
                    .build());

            if (curAmt.compareTo(BigDecimal.ZERO) > 0 || prevAmt.compareTo(BigDecimal.ZERO) > 0) {
                categoryChanges.add(CategoryChangeDto.builder()
                        .category(cat)
                        .currentAmount(curAmt)
                        .previousAmount(prevAmt)
                        .difference(scale2(curAmt.subtract(prevAmt)))
                        .percentageChange(momPct)
                        .build());
            }
        }

        categoryAnalysisList.sort((a, b) -> b.getCurrentMonthAmount().compareTo(a.getCurrentMonthAmount()));
        categoryChanges.sort((a, b) -> b.getDifference().abs().compareTo(a.getDifference().abs()));

        MonthlyComparisonDto monthlyComparison = MonthlyComparisonDto.builder()
                .currentMonthLabel(currentYm.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + currentYm.getYear())
                .previousMonthLabel(previousYm.getMonth().getDisplayName(TextStyle.SHORT, Locale.ENGLISH) + " " + previousYm.getYear())
                .currentMonthTotal(scale2(currentMonthTotal))
                .previousMonthTotal(scale2(previousMonthTotal))
                .difference(scale2(currentMonthTotal.subtract(previousMonthTotal)))
                .percentageChange(calculatePercentageChange(previousMonthTotal, currentMonthTotal))
                .biggestCategoryChanges(categoryChanges.stream().limit(5).toList())
                .build();

        // Spending behaviour: weekday vs weekend, unusual spikes, recurring candidates
        BigDecimal weekdayDailyAvg = weekdayDates.isEmpty() ? BigDecimal.ZERO
                : weekdayTotal.divide(BigDecimal.valueOf(weekdayDates.size()), 2, RoundingMode.HALF_UP);
        BigDecimal weekendDailyAvg = weekendDates.isEmpty() ? BigDecimal.ZERO
                : weekendTotal.divide(BigDecimal.valueOf(weekendDates.size()), 2, RoundingMode.HALF_UP);

        List<UnusualSpendingDto> unusualExpenses = detectUnusualExpenses(expenses);
        List<RecurringExpenseDto> recurringCandidates = detectRecurringExpenses(expenses);

        SpendingBehaviourDto behaviourDto = SpendingBehaviourDto.builder()
                .weekdayTotal(scale2(weekdayTotal))
                .weekendTotal(scale2(weekendTotal))
                .weekdayDailyAverage(weekdayDailyAvg)
                .weekendDailyAverage(weekendDailyAvg)
                .unusualExpenses(unusualExpenses)
                .recurringCandidates(recurringCandidates)
                .build();

        return AiInsightsResponse.builder()
                .daily(dailyAnalytics)
                .weekly(weeklyAnalytics)
                .monthly(monthlyAnalytics)
                .categoryTotals(sortMapDesc(categoryAllTime))
                .categoryAnalysis(categoryAnalysisList)
                .monthlyComparison(monthlyComparison)
                .spendingBehaviour(behaviourDto)
                .totalExpenseCount(expenses.size())
                .build();
    }

    public SavingsAnalysisResponse computeSavingsAnalysis(User user, LocalDate today) {
        AiInsightsResponse insights = computeInsights(user, today);
        MonthlyAnalytics monthly = insights.getMonthly();
        MonthlyComparisonDto comparison = insights.getMonthlyComparison();

        List<String> factualObservations = new ArrayList<>();
        List<SavingsRecommendationDto> recommendations = new ArrayList<>();
        BigDecimal totalPotentialMonthlySavings = BigDecimal.ZERO;

        if (insights.getTotalExpenseCount() == 0) {
            factualObservations.add("No expenses have been recorded yet for your account.");
            return SavingsAnalysisResponse.builder()
                    .currentMonthSpend(BigDecimal.ZERO)
                    .previousMonthSpend(BigDecimal.ZERO)
                    .averageDailySpend(BigDecimal.ZERO)
                    .monthlyBudgetLimit(monthly.getMonthlyBudgetLimit())
                    .estimatedMonthlySavingsPotential(BigDecimal.ZERO)
                    .estimatedSixMonthSavingsPotential(BigDecimal.ZERO)
                    .budgetExceedRisk(false)
                    .factualObservations(factualObservations)
                    .recommendations(recommendations)
                    .disclaimer("Add a few expenses so Expacker AI can compute personalized savings opportunities from your real history.")
                    .build();
        }

        factualObservations.add(String.format(
                "This month you have spent ₹%s across recorded transactions (daily average: ₹%s/day).",
                monthly.getCurrentMonthTotal(), monthly.getAverageDailySpending()
        ));

        if (comparison.getPreviousMonthTotal().compareTo(BigDecimal.ZERO) > 0) {
            String direction = comparison.getDifference().compareTo(BigDecimal.ZERO) >= 0 ? "higher" : "lower";
            factualObservations.add(String.format(
                    "Monthly spending is %s by ₹%s (%.1f%%) compared to %s (₹%s).",
                    direction, comparison.getDifference().abs(), Math.abs(comparison.getPercentageChange()),
                    comparison.getPreviousMonthLabel(), comparison.getPreviousMonthTotal()
            ));
        }

        if (monthly.getHighestCategory() != null) {
            factualObservations.add(String.format(
                    "Your highest spending category this month is %s at ₹%s.",
                    monthly.getHighestCategory(), monthly.getHighestCategoryAmount()
            ));
        }

        SpendingForecastResponse forecast = computeSpendingForecast(user, today);
        boolean budgetExceedRisk = monthly.getMonthlyBudgetLimit().compareTo(BigDecimal.ZERO) > 0
                && (monthly.isBudgetExceeded()
                || (forecast.isSufficientData() && forecast.getExpectedMonthlyExpenses().compareTo(monthly.getMonthlyBudgetLimit()) > 0));

        if (budgetExceedRisk) {
            factualObservations.add(String.format(
                    "At your current pace (~₹%s projected), spending may exceed your ₹%s monthly budget.",
                    forecast.getExpectedMonthlyExpenses(), monthly.getMonthlyBudgetLimit()
            ));
        }

        for (CategoryAnalysisDto cat : insights.getCategoryAnalysis()) {
            if (cat.getCurrentMonthAmount().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            boolean isEssential = isEssentialCategory(cat.getCategory());
            if (!isEssential && cat.getCurrentMonthAmount().compareTo(BigDecimal.valueOf(200)) >= 0) {
                BigDecimal trimRate = cat.getMonthChangePercentage() > 15.0
                        ? BigDecimal.valueOf(0.20)
                        : BigDecimal.valueOf(0.15);
                BigDecimal potential = cat.getCurrentMonthAmount()
                        .multiply(trimRate)
                        .setScale(0, RoundingMode.HALF_UP);
                if (potential.compareTo(BigDecimal.ZERO) > 0) {
                    totalPotentialMonthlySavings = totalPotentialMonthlySavings.add(potential);
                    String obs = cat.getPreviousMonthAmount().compareTo(BigDecimal.ZERO) > 0 && cat.getMonthChangePercentage() > 10
                            ? String.format("%s spending rose %.1f%% vs last month (₹%s vs ₹%s). Trimming discretionary %s purchases by ~15-20%% could save about ₹%s/month.",
                            cat.getCategory(), cat.getMonthChangePercentage(), cat.getCurrentMonthAmount(), cat.getPreviousMonthAmount(), cat.getCategory(), potential)
                            : String.format("You spent ₹%s on %s this month. Setting a modest cap (~15%% lower) could save around ₹%s/month.",
                            cat.getCurrentMonthAmount(), cat.getCategory(), potential);

                    recommendations.add(SavingsRecommendationDto.builder()
                            .category(cat.getCategory())
                            .observation(obs)
                            .potentialMonthlySavings(potential)
                            .discretionary(true)
                            .build());
                }
            } else if (isEssential && cat.getMonthChangePercentage() > 20.0 && cat.getPreviousMonthAmount().compareTo(BigDecimal.ZERO) > 0) {
                recommendations.add(SavingsRecommendationDto.builder()
                        .category(cat.getCategory())
                        .observation(String.format(
                                "%s increased by %.1f%% (₹%s vs ₹%s last month). Since this appears to be an essential category, review whether any one-off charges or rate increases occurred rather than cutting necessities.",
                                cat.getCategory(), cat.getMonthChangePercentage(), cat.getCurrentMonthAmount(), cat.getPreviousMonthAmount()
                        ))
                        .potentialMonthlySavings(BigDecimal.ZERO)
                        .discretionary(false)
                        .build());
            }
        }

        BigDecimal sixMonthEstimate = totalPotentialMonthlySavings.multiply(BigDecimal.valueOf(6));

        return SavingsAnalysisResponse.builder()
                .currentMonthSpend(monthly.getCurrentMonthTotal())
                .previousMonthSpend(comparison.getPreviousMonthTotal())
                .averageDailySpend(monthly.getAverageDailySpending())
                .monthlyBudgetLimit(monthly.getMonthlyBudgetLimit())
                .estimatedMonthlySavingsPotential(scale2(totalPotentialMonthlySavings))
                .estimatedSixMonthSavingsPotential(scale2(sixMonthEstimate))
                .budgetExceedRisk(budgetExceedRisk)
                .factualObservations(factualObservations)
                .recommendations(recommendations)
                .disclaimer("Historical totals are factual database records. Potential monthly and 6-month savings figures are estimates assuming consistent discretionary adjustments.")
                .build();
    }

    public SpendingForecastResponse computeSpendingForecast(User user, LocalDate today) {
        List<Expense> expenses = expenseRepository.findAllByUserOrderByExpenseDateDesc(user);
        YearMonth currentYm = YearMonth.from(today);
        int daysElapsed = Math.max(1, today.getDayOfMonth());
        int daysInMonth = currentYm.lengthOfMonth();

        Optional<Budget> budgetOpt = budgetRepository.findByUserAndMonthAndYear(user, today.getMonthValue(), today.getYear());
        BigDecimal monthlyBudgetLimit = budgetOpt.map(Budget::getMonthlyLimit).orElse(BigDecimal.ZERO);

        if (expenses.isEmpty()) {
            return SpendingForecastResponse.builder()
                    .isEstimate(true)
                    .sufficientData(false)
                    .method("Insufficient Data")
                    .spentSoFarThisMonth(BigDecimal.ZERO)
                    .daysElapsed(daysElapsed)
                    .daysInMonth(daysInMonth)
                    .historicalDailyAverage(BigDecimal.ZERO)
                    .currentMonthDailyAverage(BigDecimal.ZERO)
                    .expectedMonthlyExpenses(BigDecimal.ZERO)
                    .estimatedRemainingMonthSpending(BigDecimal.ZERO)
                    .monthlyBudgetLimit(scale2(monthlyBudgetLimit))
                    .potentialSavingsOrOverrun(scale2(monthlyBudgetLimit))
                    .expectedCategorySpending(List.of())
                    .explanation("Not enough historical expense records exist yet to produce a reliable statistical spending forecast.")
                    .disclaimer("Predictions require at least 3 recorded transactions across multiple days.")
                    .build();
        }

        Set<LocalDate> distinctDays = new HashSet<>();
        BigDecimal currentMonthSpent = BigDecimal.ZERO;
        BigDecimal totalAll = BigDecimal.ZERO;
        LocalDate earliestDate = today;
        Map<String, BigDecimal> currentMonthByCategory = new LinkedHashMap<>();

        for (Expense exp : expenses) {
            if (exp.getExpenseDate() == null || exp.getAmount() == null) continue;
            distinctDays.add(exp.getExpenseDate());
            totalAll = totalAll.add(exp.getAmount());
            if (exp.getExpenseDate().isBefore(earliestDate)) {
                earliestDate = exp.getExpenseDate();
            }
            if (YearMonth.from(exp.getExpenseDate()).equals(currentYm)) {
                currentMonthSpent = currentMonthSpent.add(exp.getAmount());
                currentMonthByCategory.merge(normalizeCategory(exp.getCategory()), exp.getAmount(), BigDecimal::add);
            }
        }

        long totalSpanDays = Math.max(1, ChronoUnit.DAYS.between(earliestDate, today) + 1);
        BigDecimal historicalDailyAvg = totalAll.divide(BigDecimal.valueOf(totalSpanDays), 2, RoundingMode.HALF_UP);
        BigDecimal currentMonthDailyAvg = currentMonthSpent.divide(BigDecimal.valueOf(daysElapsed), 2, RoundingMode.HALF_UP);

        if (expenses.size() < 3 || distinctDays.size() < 2) {
            return SpendingForecastResponse.builder()
                    .isEstimate(true)
                    .sufficientData(false)
                    .method("Insufficient Historical Spread")
                    .spentSoFarThisMonth(scale2(currentMonthSpent))
                    .daysElapsed(daysElapsed)
                    .daysInMonth(daysInMonth)
                    .historicalDailyAverage(historicalDailyAvg)
                    .currentMonthDailyAverage(currentMonthDailyAvg)
                    .expectedMonthlyExpenses(scale2(currentMonthSpent))
                    .estimatedRemainingMonthSpending(BigDecimal.ZERO)
                    .monthlyBudgetLimit(scale2(monthlyBudgetLimit))
                    .potentialSavingsOrOverrun(monthlyBudgetLimit.compareTo(BigDecimal.ZERO) > 0
                            ? scale2(monthlyBudgetLimit.subtract(currentMonthSpent))
                            : BigDecimal.ZERO)
                    .expectedCategorySpending(List.of())
                    .explanation(String.format(
                            "You currently have %d expense(s) across %d day(s). Record at least 3 expenses across 2 or more days for a reliable monthly spending projection.",
                            expenses.size(), distinctDays.size()
                    ))
                    .disclaimer("This is an insufficient-data notice, not a spending forecast.")
                    .build();
        }

        int remainingDays = Math.max(0, daysInMonth - daysElapsed);
        // Weighted blend: 60% current month pace (when >= 3 days elapsed, else 35%) + 40%/65% historical daily average
        double currentWeight = daysElapsed >= 5 ? 0.60 : 0.35;
        double historicalWeight = 1.0 - currentWeight;

        BigDecimal blendedDailyRate = currentMonthDailyAvg.multiply(BigDecimal.valueOf(currentWeight))
                .add(historicalDailyAvg.multiply(BigDecimal.valueOf(historicalWeight)))
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal estimatedRemaining = blendedDailyRate.multiply(BigDecimal.valueOf(remainingDays)).setScale(2, RoundingMode.HALF_UP);
        BigDecimal expectedMonthly = currentMonthSpent.add(estimatedRemaining).setScale(2, RoundingMode.HALF_UP);

        BigDecimal potentialSavingsOrOverrun = monthlyBudgetLimit.compareTo(BigDecimal.ZERO) > 0
                ? scale2(monthlyBudgetLimit.subtract(expectedMonthly))
                : BigDecimal.ZERO;

        List<CategoryForecastDto> categoryForecasts = new ArrayList<>();
        BigDecimal projectionMultiplier = currentMonthSpent.compareTo(BigDecimal.ZERO) > 0
                ? expectedMonthly.divide(currentMonthSpent, 4, RoundingMode.HALF_UP)
                : BigDecimal.ONE;

        for (Map.Entry<String, BigDecimal> entry : sortMapDesc(currentMonthByCategory).entrySet()) {
            BigDecimal estTotal = entry.getValue().multiply(projectionMultiplier).setScale(2, RoundingMode.HALF_UP);
            categoryForecasts.add(CategoryForecastDto.builder()
                    .category(entry.getKey())
                    .spentSoFar(scale2(entry.getValue()))
                    .estimatedMonthEndTotal(estTotal)
                    .build());
        }

        return SpendingForecastResponse.builder()
                .isEstimate(true)
                .sufficientData(true)
                .method("Weighted Historical & Current-Month Daily Average")
                .spentSoFarThisMonth(scale2(currentMonthSpent))
                .daysElapsed(daysElapsed)
                .daysInMonth(daysInMonth)
                .historicalDailyAverage(historicalDailyAvg)
                .currentMonthDailyAverage(currentMonthDailyAvg)
                .expectedMonthlyExpenses(expectedMonthly)
                .estimatedRemainingMonthSpending(estimatedRemaining)
                .monthlyBudgetLimit(scale2(monthlyBudgetLimit))
                .potentialSavingsOrOverrun(potentialSavingsOrOverrun)
                .expectedCategorySpending(categoryForecasts)
                .explanation(String.format(
                        "Estimated using %.0f%% current-month pace (₹%s/day over %d days) + %.0f%% overall historical pace (₹%s/day) applied to the remaining %d day(s) of the month.",
                        currentWeight * 100, currentMonthDailyAvg, daysElapsed, historicalWeight * 100, historicalDailyAvg, remainingDays
                ))
                .disclaimer("Statistical estimate based on historical averages — not a guaranteed outcome.")
                .build();
    }

    private List<UnusualSpendingDto> detectUnusualExpenses(List<Expense> expenses) {
        if (expenses.size() < 4) {
            return List.of();
        }
        double mean = expenses.stream()
                .mapToDouble(e -> e.getAmount().doubleValue())
                .average()
                .orElse(0.0);
        if (mean <= 0) {
            return List.of();
        }
        double threshold = mean * 2.0;

        return expenses.stream()
                .filter(e -> e.getAmount() != null && e.getAmount().doubleValue() > threshold)
                .limit(5)
                .map(e -> UnusualSpendingDto.builder()
                        .title(e.getTitle())
                        .category(normalizeCategory(e.getCategory()))
                        .amount(scale2(e.getAmount()))
                        .expenseDate(e.getExpenseDate())
                        .reason(String.format("More than 2x your average transaction (₹%.2f)", mean))
                        .build())
                .toList();
    }

    private List<RecurringExpenseDto> detectRecurringExpenses(List<Expense> expenses) {
        if (expenses.size() < 3) {
            return List.of();
        }
        Map<String, List<Expense>> grouped = expenses.stream()
                .filter(e -> e.getTitle() != null && !e.getTitle().isBlank())
                .collect(Collectors.groupingBy(e -> e.getTitle().trim().toLowerCase() + "|" + normalizeCategory(e.getCategory()).toLowerCase()));

        List<RecurringExpenseDto> recurring = new ArrayList<>();
        for (List<Expense> group : grouped.values()) {
            if (group.size() >= 2) {
                BigDecimal avg = group.stream()
                        .map(Expense::getAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add)
                        .divide(BigDecimal.valueOf(group.size()), 2, RoundingMode.HALF_UP);
                Expense sample = group.get(0);
                recurring.add(RecurringExpenseDto.builder()
                        .title(sample.getTitle())
                        .category(normalizeCategory(sample.getCategory()))
                        .averageAmount(avg)
                        .occurrences(group.size())
                        .build());
            }
        }
        recurring.sort((a, b) -> Integer.compare(b.getOccurrences(), a.getOccurrences()));
        return recurring.stream().limit(5).toList();
    }

    private boolean isEssentialCategory(String category) {
        if (category == null) return false;
        String lower = category.trim().toLowerCase();
        return ESSENTIAL_CATEGORIES.stream().anyMatch(lower::contains);
    }

    private String normalizeCategory(String category) {
        return (category == null || category.isBlank()) ? "Other" : category.trim();
    }

    private double calculatePercentageChange(BigDecimal previous, BigDecimal current) {
        if (previous == null || previous.compareTo(BigDecimal.ZERO) == 0) {
            return (current != null && current.compareTo(BigDecimal.ZERO) > 0) ? 100.0 : 0.0;
        }
        return current.subtract(previous)
                .multiply(BigDecimal.valueOf(100))
                .divide(previous, 2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    private BigDecimal scale2(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : value.setScale(2, RoundingMode.HALF_UP);
    }

    private Map<String, BigDecimal> sortMapDesc(Map<String, BigDecimal> input) {
        return input.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        e -> scale2(e.getValue()),
                        (a, b) -> a,
                        LinkedHashMap::new
                ));
    }
}
