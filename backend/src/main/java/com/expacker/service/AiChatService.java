package com.expacker.service;

import com.expacker.dto.ai.*;
import com.expacker.dto.ai.AiInsightsResponse.*;
import com.expacker.dto.ai.BudgetPlanResponse.CategoryAllocationDto;
import com.expacker.dto.ai.SavingsAnalysisResponse.SavingsRecommendationDto;
import com.expacker.entity.AiChatMessage;
import com.expacker.entity.AiConversation;
import com.expacker.entity.User;
import com.expacker.exception.ResourceNotFoundException;
import com.expacker.repository.AiChatMessageRepository;
import com.expacker.repository.AiConversationRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
@Slf4j
public class AiChatService {

    private static final Pattern AMOUNT_PATTERN = Pattern.compile("(?:₹|rs\\.?|inr)?\\s*(\\d+(?:,\\d+)*(?:\\.\\d{1,2})?)", Pattern.CASE_INSENSITIVE);
    private static final Pattern DAYS_PATTERN = Pattern.compile("(\\d{1,3})\\s*(?:days?|d|दिन|din)\\b", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern DEVANAGARI_PATTERN = Pattern.compile("[\\u0900-\\u097F]");

    private static final String SYSTEM_INSTRUCTION = """
            You are Expacker AI – Your Smart Money Assistant inside the Expacker Personal Finance app.
            Rules:
            1. NEVER invent, guess, or modify financial numbers. Use ONLY the verified figures inside VERIFIED_FINANCIAL_CONTEXT.
            2. Clearly distinguish historical facts from statistical estimates or recommendations.
            3. All monetary figures are in Indian Rupees (₹).
            4. Never assume an available amount is 100% disposable income; if planning a budget and fixed obligations aren't confirmed, explicitly ask whether fixed bills/rent/EMIs are already covered.
            5. Do not label essential categories (such as Bills, Utilities, Rent, Groceries, Medical) as wasteful spending.
            6. If historical data is insufficient for predictions, clearly say so instead of guessing.
            7. Keep responses concise, structured with clear bullet points, friendly, and practical.
            8. Reply in the same language and script as the user (English, Hindi in Devanagari, or Hinglish).
            """;

    private final AiConversationRepository conversationRepository;
    private final AiChatMessageRepository messageRepository;
    private final ExpenseAnalyticsService analyticsService;
    private final BudgetPlanningService budgetPlanningService;
    private final GeminiService geminiService;
    private final AiRateLimiterService rateLimiterService;
    private final AuthService authService;
    private final ObjectMapper objectMapper;

    @Transactional
    public AiChatResponse chat(AiChatRequest request) {
        User currentUser = authService.getAuthenticatedUser();
        rateLimiterService.checkRateLimit(currentUser.getId());

        String userMessage = request.getMessage().trim();
        AiConversation conversation = resolveOrCreateConversation(currentUser, request.getConversationId(), userMessage);

        // Fetch bounded context before persisting the new user message
        List<AiChatMessage> recentDesc = messageRepository.findTop12ByConversationOrderByCreatedAtDescIdDesc(conversation);
        List<AiChatMessage> recentAsc = new ArrayList<>(recentDesc);
        Collections.reverse(recentAsc);

        List<Map<String, String>> historyTurns = recentAsc.stream()
                .map(m -> Map.of("role", m.getRole(), "message", m.getMessage()))
                .toList();

        // Persist user message
        messageRepository.save(AiChatMessage.builder()
                .conversation(conversation)
                .role("USER")
                .message(userMessage)
                .build());

        // Compute real analytics grounded strictly in currentUser's DB records (no PII/descriptions)
        LocalDate today = LocalDate.now();
        AiInsightsResponse insightsData = analyticsService.computeInsights(currentUser, today);
        SavingsAnalysisResponse savingsData = analyticsService.computeSavingsAnalysis(currentUser, today);
        SpendingForecastResponse forecastData = analyticsService.computeSpendingForecast(currentUser, today);
        BudgetPlanResponse optionalBudgetPlan = detectAndComputeBudgetPlan(currentUser, userMessage);

        String contextJson = buildSanitizedContextJson(insightsData, savingsData, forecastData, optionalBudgetPlan);
        String promptWithContext = "USER_QUESTION:\n" + userMessage + "\n\nVERIFIED_FINANCIAL_CONTEXT:\n" + contextJson;

        Optional<String> geminiReply = geminiService.generateAssistantReply(SYSTEM_INSTRUCTION, historyTurns, promptWithContext);
        boolean fallbackUsed = geminiReply.isEmpty();

        String finalReply = geminiReply.orElseGet(() ->
                buildDeterministicFallbackReply(userMessage, insightsData, savingsData, forecastData, optionalBudgetPlan)
        );

        List<String> keyInsights = buildKeyInsights(insightsData, savingsData, forecastData, optionalBudgetPlan);
        List<String> suggestions = buildFollowUpSuggestions(userMessage, optionalBudgetPlan != null);
        Map<String, Object> visualData = buildVisualData(userMessage, insightsData, savingsData, forecastData, optionalBudgetPlan);

        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("insights", keyInsights);
        metadata.put("suggestions", suggestions);
        metadata.put("visualData", visualData);
        metadata.put("fallbackUsed", fallbackUsed);

        messageRepository.save(AiChatMessage.builder()
                .conversation(conversation)
                .role("ASSISTANT")
                .message(finalReply)
                .metadataJson(serializeMetadata(metadata))
                .build());

        conversation.setUpdatedAt(LocalDateTime.now());
        conversationRepository.save(conversation);

        return AiChatResponse.builder()
                .conversationId(conversation.getId())
                .title(conversation.getTitle())
                .reply(finalReply)
                .insights(keyInsights)
                .suggestions(suggestions)
                .visualData(visualData)
                .fallbackUsed(fallbackUsed)
                .timestamp(LocalDateTime.now())
                .build();
    }

    @Transactional(readOnly = true)
    public List<AiConversationSummaryDto> getConversations() {
        User currentUser = authService.getAuthenticatedUser();
        return conversationRepository.findAllByUserOrderByUpdatedAtDesc(currentUser).stream()
                .map(conv -> AiConversationSummaryDto.builder()
                        .id(conv.getId())
                        .title(conv.getTitle())
                        .messageCount(messageRepository.countByConversation(conv))
                        .createdAt(conv.getCreatedAt())
                        .updatedAt(conv.getUpdatedAt())
                        .build())
                .toList();
    }

    @Transactional(readOnly = true)
    public AiConversationDetailDto getConversation(String conversationId) {
        User currentUser = authService.getAuthenticatedUser();
        AiConversation conversation = conversationRepository.findByIdAndUser(conversationId, currentUser)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found"));

        List<AiChatMessageDto> messages = messageRepository
                .findAllByConversationOrderByCreatedAtAscIdAsc(conversation)
                .stream()
                .map(msg -> AiChatMessageDto.builder()
                        .id(msg.getId())
                        .role(msg.getRole())
                        .message(msg.getMessage())
                        .metadata(deserializeMetadata(msg.getMetadataJson()))
                        .createdAt(msg.getCreatedAt())
                        .build())
                .toList();

        return AiConversationDetailDto.builder()
                .id(conversation.getId())
                .title(conversation.getTitle())
                .createdAt(conversation.getCreatedAt())
                .updatedAt(conversation.getUpdatedAt())
                .messages(messages)
                .build();
    }

    @Transactional
    public void deleteConversation(String conversationId) {
        User currentUser = authService.getAuthenticatedUser();
        AiConversation conversation = conversationRepository.findByIdAndUser(conversationId, currentUser)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation not found"));
        messageRepository.deleteAllByConversation(conversation);
        conversationRepository.delete(conversation);
    }

    private AiConversation resolveOrCreateConversation(User user, String conversationId, String firstMessage) {
        if (conversationId != null && !conversationId.isBlank()) {
            return conversationRepository.findByIdAndUser(conversationId.trim(), user)
                    .orElseThrow(() -> new ResourceNotFoundException("Conversation not found"));
        }
        String cleanTitle = firstMessage.replaceAll("\\s+", " ").trim();
        if (cleanTitle.length() > 75) {
            cleanTitle = cleanTitle.substring(0, 72) + "...";
        }
        return conversationRepository.save(AiConversation.builder()
                .user(user)
                .title(cleanTitle.isEmpty() ? "New Finance Chat" : cleanTitle)
                .build());
    }

    private BudgetPlanResponse detectAndComputeBudgetPlan(User user, String userMessage) {
        String lower = userMessage.toLowerCase();
        boolean looksLikeBudgetPlan = lower.contains("manage") || lower.contains("budget")
                || lower.contains("plan") || lower.contains("days") || lower.contains("stretch")
                || lower.contains("बजट") || lower.contains("मैनेज") || lower.contains("दिन")
                || lower.contains("din") || lower.contains("kharch");
        if (!looksLikeBudgetPlan) {
            return null;
        }

        Matcher daysMatcher = DAYS_PATTERN.matcher(userMessage);
        int days = 30;
        if (daysMatcher.find()) {
            try {
                days = Integer.parseInt(daysMatcher.group(1));
            } catch (NumberFormatException ignored) {
                days = 30;
            }
        }
        days = Math.max(1, Math.min(days, 365));

        // Extract largest plausible monetary amount (excluding the day count)
        Matcher amtMatcher = AMOUNT_PATTERN.matcher(userMessage);
        BigDecimal detectedAmount = null;
        while (amtMatcher.find()) {
            String rawNum = amtMatcher.group(1).replace(",", "");
            try {
                BigDecimal val = new BigDecimal(rawNum);
                if (val.compareTo(BigDecimal.valueOf(50)) >= 0 && val.intValue() != days) {
                    if (detectedAmount == null || val.compareTo(detectedAmount) > 0) {
                        detectedAmount = val;
                    }
                }
            } catch (NumberFormatException ignored) {
            }
        }

        if (detectedAmount == null) {
            return null;
        }

        BudgetPlanRequest planRequest = BudgetPlanRequest.builder()
                .availableAmount(detectedAmount)
                .days(days)
                .build();
        return budgetPlanningService.computeBudgetPlan(user, planRequest);
    }

    private String buildSanitizedContextJson(
            AiInsightsResponse insights,
            SavingsAnalysisResponse savings,
            SpendingForecastResponse forecast,
            BudgetPlanResponse budgetPlan
    ) {
        try {
            // Only share aggregated analytics & non-sensitive summaries (omit descriptions & user PII)
            Map<String, Object> ctx = new LinkedHashMap<>();
            ctx.put("totalExpenseCount", insights.getTotalExpenseCount());
            ctx.put("daily", insights.getDaily());
            ctx.put("weekly", insights.getWeekly());

            Map<String, Object> monthlySummary = new LinkedHashMap<>();
            MonthlyAnalytics m = insights.getMonthly();
            monthlySummary.put("currentMonthTotal", m.getCurrentMonthTotal());
            monthlySummary.put("averageDailySpending", m.getAverageDailySpending());
            monthlySummary.put("highestCategory", m.getHighestCategory());
            monthlySummary.put("highestCategoryAmount", m.getHighestCategoryAmount());
            if (m.getHighestTransaction() != null) {
                monthlySummary.put("highestTransactionCategory", m.getHighestTransaction().getCategory());
                monthlySummary.put("highestTransactionAmount", m.getHighestTransaction().getAmount());
                monthlySummary.put("highestTransactionDate", m.getHighestTransaction().getExpenseDate());
            }
            monthlySummary.put("monthlyBudgetLimit", m.getMonthlyBudgetLimit());
            monthlySummary.put("remainingBudget", m.getRemainingBudget());
            monthlySummary.put("budgetPercentageUsed", m.getBudgetPercentageUsed());
            monthlySummary.put("budgetExceeded", m.isBudgetExceeded());
            ctx.put("monthly", monthlySummary);

            ctx.put("categoryAnalysis", insights.getCategoryAnalysis());
            ctx.put("monthlyComparison", insights.getMonthlyComparison());
            ctx.put("weekdayVsWeekend", Map.of(
                    "weekdayTotal", insights.getSpendingBehaviour().getWeekdayTotal(),
                    "weekendTotal", insights.getSpendingBehaviour().getWeekendTotal(),
                    "weekdayDailyAverage", insights.getSpendingBehaviour().getWeekdayDailyAverage(),
                    "weekendDailyAverage", insights.getSpendingBehaviour().getWeekendDailyAverage()
            ));
            ctx.put("savingsAnalysis", savings);
            ctx.put("spendingForecast", forecast);
            if (budgetPlan != null) {
                ctx.put("generatedBudgetPlan", budgetPlan);
            }
            return objectMapper.writeValueAsString(ctx);
        } catch (Exception e) {
            return "{}";
        }
    }

    private String buildDeterministicFallbackReply(
            String query,
            AiInsightsResponse insights,
            SavingsAnalysisResponse savings,
            SpendingForecastResponse forecast,
            BudgetPlanResponse budgetPlan
    ) {
        boolean isHindi = DEVANAGARI_PATTERN.matcher(query).find();
        String lower = query.toLowerCase();

        if (budgetPlan != null) {
            StringBuilder sb = new StringBuilder();
            if (isHindi) {
                sb.append(String.format("यहाँ आपके रियल डेटा पर आधारित **%d दिनों का ₹%s बजट प्लान** है:\n\n",
                        budgetPlan.getDays(), budgetPlan.getAvailableAmount()));
                sb.append(String.format("- **बचत बफर (Savings Buffer):** ₹%s\n", budgetPlan.getSavingsBuffer()));
                sb.append(String.format("- **खर्च करने योग्य बजट:** ₹%s\n", budgetPlan.getSpendableBudget()));
                sb.append(String.format("- **दैनिक खर्च सीमा:** ₹%s/दिन\n\n", budgetPlan.getDailySpendingLimit()));
                sb.append("**श्रेणी के अनुसार विभाजन:**\n");
                for (CategoryAllocationDto alloc : budgetPlan.getAllocations()) {
                    sb.append(String.format("- **%s:** ₹%s (%.1f%%)\n",
                            alloc.getCategory(), alloc.getAllocatedAmount(), alloc.getPercentage()));
                }
                sb.append("\n**जरूरी सवाल:** क्या किराया, बिल या EMI जैसे तय खर्च इसमें पहले से शामिल हैं या इसी राशि में से देने हैं?");
            } else {
                sb.append(String.format("Here is your data-backed **%d-day budget plan for ₹%s**:\n\n",
                        budgetPlan.getDays(), budgetPlan.getAvailableAmount()));
                sb.append(String.format("- **Savings Buffer:** ₹%s\n", budgetPlan.getSavingsBuffer()));
                sb.append(String.format("- **Spendable Budget:** ₹%s\n", budgetPlan.getSpendableBudget()));
                sb.append(String.format("- **Daily Spending Limit:** ₹%s/day\n\n", budgetPlan.getDailySpendingLimit()));
                sb.append("**Category Allocations:**\n");
                for (CategoryAllocationDto alloc : budgetPlan.getAllocations()) {
                    sb.append(String.format("- **%s:** ₹%s (%.1f%%)\n",
                            alloc.getCategory(), alloc.getAllocatedAmount(), alloc.getPercentage()));
                }
                sb.append("\n").append(budgetPlan.getExplanation());
                if (budgetPlan.getClarifyingQuestion() != null) {
                    sb.append("\n\n**Important question:** ").append(budgetPlan.getClarifyingQuestion());
                }
            }
            return sb.toString();
        }

        if (insights.getTotalExpenseCount() == 0) {
            return isHindi
                    ? "अभी तक आपका कोई खर्च रिकॉर्ड नहीं है! कृपया **Add Expense** से कुछ खर्च जोड़ें या पूछें: *\"मेरे पास ₹10000 हैं, 30 दिन का बजट बनाओ।\"*"
                    : "You haven't recorded any expenses yet! Add a few transactions on the **Add Expense** page or ask me something like *\"I have ₹10000. Help me manage it for 30 days.\"* and I'll build a personalized budget plan for you.";
        }

        if (lower.contains("highest") || lower.contains("biggest") || lower.contains("top")
                || lower.contains("सबसे ज्यादा") || lower.contains("अधिक") || lower.contains("zyada")) {
            HighestTransactionDto topTx = insights.getMonthly().getHighestTransaction();
            StringBuilder sb = new StringBuilder(isHindi
                    ? "आपके डेटाबेस से सबसे बड़े खर्च का विवरण:\n\n"
                    : "Here are your highest expense facts from your database:\n\n");
            if (topTx != null) {
                sb.append(String.format("- **%s:** %s — **₹%s** (%s on %s)\n",
                        isHindi ? "सबसे बड़ा खर्च" : "Highest Expense",
                        topTx.getTitle(), topTx.getAmount(), topTx.getCategory(), topTx.getExpenseDate()));
            }
            if (insights.getMonthly().getHighestCategory() != null) {
                sb.append(String.format("- **%s:** %s (**₹%s**)\n",
                        isHindi ? "इस महीने की टॉप कैटेगरी" : "Highest Category This Month",
                        insights.getMonthly().getHighestCategory(), insights.getMonthly().getHighestCategoryAmount()));
            }
            if (insights.getDaily().getHighestSpendingDay() != null) {
                sb.append(String.format("- **%s:** %s (**₹%s**)",
                        isHindi ? "सबसे ज्यादा खर्च वाला दिन" : "Highest Spending Day",
                        insights.getDaily().getHighestSpendingDay(), insights.getDaily().getHighestSpendingDayAmount()));
            }
            return sb.toString();
        }

        if (lower.contains("daily") || lower.contains("today") || lower.contains("week")
                || lower.contains("7 days") || lower.contains("last 7") || lower.contains("last seven")
                || lower.contains("आज") || lower.contains("दैनिक") || lower.contains("रोज") || lower.contains("सप्ताह") || lower.contains("aaj")) {
            DailyAnalytics d = insights.getDaily();
            WeeklyAnalytics w = insights.getWeekly();
            StringBuilder sb = new StringBuilder(isHindi
                    ? "**आज और पिछले 7 दिनों के खर्च का सारांश:**\n\n"
                    : "Here is your **Daily & 7-Day Spending Summary** from your recorded expenses:\n\n");
            sb.append(String.format("- **%s:** ₹%s\n", isHindi ? "आज का खर्च" : "Spent Today", d.getTotalToday()));
            sb.append(String.format("- **%s:** ₹%s\n", isHindi ? "पिछले 7 दिनों का कुल खर्च" : "Last 7 Days Total", w.getLast7DaysTotal()));
            sb.append(String.format("- **%s:** ₹%s/%s\n",
                    isHindi ? "दैनिक औसत" : "Overall Daily Average", d.getDailyAverageOverall(), isHindi ? "दिन" : "day"));
            if (w.getHighestSpendingDay() != null && w.getHighestSpendingDayAmount().compareTo(BigDecimal.ZERO) > 0) {
                sb.append(String.format("- **%s:** %s (₹%s)\n",
                        isHindi ? "पिछले 7 दिनों में सबसे ज्यादा खर्च" : "Highest Day (Last 7 Days)",
                        w.getHighestSpendingDay(), w.getHighestSpendingDayAmount()));
            }
            if (!d.getTodayByCategory().isEmpty()) {
                sb.append(isHindi ? "\n**आज की कैटेगरी:**\n" : "\n**Today's Breakdown:**\n");
                d.getTodayByCategory().forEach((cat, amt) -> sb.append(String.format("- %s: ₹%s\n", cat, amt)));
            }
            return sb.toString().trim();
        }

        if (lower.contains("compare") || lower.contains("last month") || lower.contains("previous")
                || lower.contains("तुलना") || lower.contains("पिछले") || lower.contains("pichle")) {
            MonthlyComparisonDto mc = insights.getMonthlyComparison();
            StringBuilder sb = new StringBuilder(String.format("**%s (%s vs %s):**\n\n",
                    isHindi ? "मासिक तुलना" : "Month-over-Month Comparison",
                    mc.getCurrentMonthLabel(), mc.getPreviousMonthLabel()));
            sb.append(String.format("- **%s:** ₹%s\n", isHindi ? "इस महीने" : "Current Month", mc.getCurrentMonthTotal()));
            sb.append(String.format("- **%s:** ₹%s\n", isHindi ? "पिछला महीना" : "Previous Month", mc.getPreviousMonthTotal()));
            String dir = mc.getDifference().compareTo(BigDecimal.ZERO) >= 0
                    ? (isHindi ? "बढ़ोतरी" : "increase")
                    : (isHindi ? "कमी" : "decrease");
            sb.append(String.format("- **%s:** ₹%s %s (%.1f%%)\n",
                    isHindi ? "अंतर" : "Change", mc.getDifference().abs(), dir, Math.abs(mc.getPercentageChange())));
            if (!mc.getBiggestCategoryChanges().isEmpty()) {
                sb.append(isHindi ? "\n**प्रमुख कैटेगरी बदलाव:**\n" : "\n**Biggest Category Shifts:**\n");
                for (CategoryChangeDto c : mc.getBiggestCategoryChanges()) {
                    sb.append(String.format("- **%s:** ₹%s vs ₹%s (%+.1f%%)\n",
                            c.getCategory(), c.getCurrentAmount(), c.getPreviousAmount(), c.getPercentageChange()));
                }
            }
            return sb.toString().trim();
        }

        if (lower.contains("predict") || lower.contains("forecast") || lower.contains("future") || lower.contains("expect")
                || lower.contains("अनुमान") || lower.contains("भविष्य") || lower.contains("bhavishya")) {
            StringBuilder sb = new StringBuilder(isHindi
                    ? "**मासिक खर्च का अनुमान (सांख्यिकीय आकलन):**\n\n"
                    : "**Monthly Spending Forecast (Statistical Estimate):**\n\n");
            if (!forecast.isSufficientData()) {
                sb.append(isHindi
                        ? "सटीक अनुमान लगाने के लिए अभी पर्याप्त ऐतिहासिक खर्च डेटा नहीं है (कम से कम 2 अलग-अलग दिनों में 3 खर्च आवश्यक हैं)।"
                        : forecast.getExplanation());
            } else {
                sb.append(String.format("- **%s (%d/%d %s):** ₹%s\n",
                        isHindi ? "अब तक का खर्च" : "Spent So Far",
                        forecast.getDaysElapsed(), forecast.getDaysInMonth(), isHindi ? "दिन" : "days",
                        forecast.getSpentSoFarThisMonth()));
                sb.append(String.format("- **%s:** ₹%s\n",
                        isHindi ? "अनुमानित कुल मासिक खर्च" : "Estimated Month-End Total",
                        forecast.getExpectedMonthlyExpenses()));
                sb.append(String.format("- **%s:** ₹%s\n",
                        isHindi ? "महीने के बाकी दिनों का अनुमानित खर्च" : "Estimated Remaining Spend",
                        forecast.getEstimatedRemainingMonthSpending()));
                if (forecast.getMonthlyBudgetLimit().compareTo(BigDecimal.ZERO) > 0) {
                    String status = forecast.getPotentialSavingsOrOverrun().compareTo(BigDecimal.ZERO) >= 0
                            ? (isHindi ? "बजट से ₹" + forecast.getPotentialSavingsOrOverrun() + " कम" : "projected under budget by ₹" + forecast.getPotentialSavingsOrOverrun())
                            : (isHindi ? "बजट से ₹" + forecast.getPotentialSavingsOrOverrun().abs() + " अधिक" : "projected over budget by ₹" + forecast.getPotentialSavingsOrOverrun().abs());
                    sb.append(String.format("- **vs Monthly Budget (₹%s):** %s\n", forecast.getMonthlyBudgetLimit(), status));
                }
                if (!isHindi) {
                    sb.append("\n").append(forecast.getExplanation());
                }
            }
            sb.append("\n\n*Note: ").append(isHindi ? "यह पिछले औसत पर आधारित अनुमान है, गारंटी नहीं।" : forecast.getDisclaimer()).append("*");
            return sb.toString();
        }

        if (lower.contains("save") || lower.contains("saving") || lower.contains("waste") || lower.contains("reduce")
                || lower.contains("बचत") || lower.contains("बचा") || lower.contains("bachat") || lower.contains("फालतू")) {
            StringBuilder sb = new StringBuilder(isHindi
                    ? "**व्यक्तिगत बचत विश्लेषण:**\n\n"
                    : "**Personalized Savings Analysis:**\n\n");
            if (isHindi) {
                sb.append(String.format("- इस महीने का कुल खर्च: **₹%s** (दैनिक औसत: ₹%s)\n",
                        savings.getCurrentMonthSpend(), savings.getAverageDailySpend()));
                if (savings.getEstimatedMonthlySavingsPotential().compareTo(BigDecimal.ZERO) > 0) {
                    sb.append(String.format("- गैर-जरूरी खर्चों में थोड़ी कटौती से संभावित मासिक बचत: **~₹%s/माह** (6 महीने में ~₹%s)\n",
                            savings.getEstimatedMonthlySavingsPotential(), savings.getEstimatedSixMonthSavingsPotential()));
                }
                for (SavingsRecommendationDto rec : savings.getRecommendations()) {
                    sb.append("- ").append(rec.getObservation()).append("\n");
                }
                sb.append("\n*नोट: वास्तविक खर्च डेटा पर आधारित; बचत के आंकड़े अनुमानित हैं।*");
            } else {
                for (String obs : savings.getFactualObservations()) {
                    sb.append("- ").append(obs).append("\n");
                }
                if (!savings.getRecommendations().isEmpty()) {
                    sb.append("\n**Estimated Opportunities:**\n");
                    for (SavingsRecommendationDto rec : savings.getRecommendations()) {
                        sb.append("- ").append(rec.getObservation()).append("\n");
                    }
                    sb.append(String.format("\n**Estimated Total Savings Potential:** ~₹%s/month (~₹%s over 6 months).\n",
                            savings.getEstimatedMonthlySavingsPotential(), savings.getEstimatedSixMonthSavingsPotential()));
                }
                sb.append("\n*").append(savings.getDisclaimer()).append("*");
            }
            return sb.toString();
        }

        // General overview
        MonthlyAnalytics m = insights.getMonthly();
        StringBuilder sb = new StringBuilder(isHindi
                ? "यहाँ आपके वित्त का ताज़ा सारांश है:\n\n"
                : "Here is a live snapshot of your finances:\n\n");
        sb.append(String.format("- **%s:** ₹%s (%s ₹%s/%s)\n",
                isHindi ? "इस महीने का खर्च" : "This Month Spent",
                m.getCurrentMonthTotal(), isHindi ? "औसत" : "avg", m.getAverageDailySpending(), isHindi ? "दिन" : "day"));
        if (m.getMonthlyBudgetLimit().compareTo(BigDecimal.ZERO) > 0) {
            sb.append(String.format("- **%s:** ₹%s (%s: ₹%s)\n",
                    isHindi ? "मासिक बजट" : "Monthly Budget",
                    m.getMonthlyBudgetLimit(), isHindi ? "शेष" : "Remaining", m.getRemainingBudget()));
        }
        if (m.getHighestCategory() != null) {
            sb.append(String.format("- **%s:** %s (₹%s)\n",
                    isHindi ? "टॉप कैटेगरी" : "Top Category", m.getHighestCategory(), m.getHighestCategoryAmount()));
        }
        if (savings.getEstimatedMonthlySavingsPotential().compareTo(BigDecimal.ZERO) > 0) {
            sb.append(String.format("- **%s:** ~₹%s/%s\n",
                    isHindi ? "संभावित बचत" : "Estimated Savings Potential",
                    savings.getEstimatedMonthlySavingsPotential(), isHindi ? "माह" : "month"));
        }
        sb.append(isHindi
                ? "\nआप पूछ सकते हैं: *\"मेरे पास ₹10000 हैं, 30 दिन के लिए बजट बनाओ\"* या *\"मैं पैसे कैसे बचा सकता हूँ?\"*"
                : "\nAsk me things like *\"I have ₹10000, help me manage it for 30 days\"* or *\"Where can I reduce spending?\"* for a tailored plan!");
        return sb.toString();
    }

    private List<String> buildKeyInsights(
            AiInsightsResponse insights,
            SavingsAnalysisResponse savings,
            SpendingForecastResponse forecast,
            BudgetPlanResponse budgetPlan
    ) {
        List<String> list = new ArrayList<>();
        if (budgetPlan != null) {
            list.add("Daily limit: ₹" + budgetPlan.getDailySpendingLimit() + "/day");
            list.add("Savings buffer: ₹" + budgetPlan.getSavingsBuffer());
        } else if (insights.getTotalExpenseCount() > 0) {
            list.add("This month: ₹" + insights.getMonthly().getCurrentMonthTotal());
            if (insights.getMonthly().getHighestCategory() != null) {
                list.add("Top category: " + insights.getMonthly().getHighestCategory());
            }
            if (forecast.isSufficientData()) {
                list.add("Est. month-end: ₹" + forecast.getExpectedMonthlyExpenses());
            }
            if (savings.getEstimatedMonthlySavingsPotential().compareTo(BigDecimal.ZERO) > 0) {
                list.add("Est. savings potential: ₹" + savings.getEstimatedMonthlySavingsPotential() + "/mo");
            }
        }
        return list;
    }

    private List<String> buildFollowUpSuggestions(String query, boolean hasBudgetPlan) {
        if (hasBudgetPlan) {
            return List.of(
                    "Yes, fixed bills are already paid",
                    "Include ₹3000 fixed bills in this budget",
                    "How can I save more next month?"
            );
        }
        String lower = query.toLowerCase();
        if (lower.contains("save")) {
            return List.of(
                    "Compare this month with last month.",
                    "Predict my monthly spending.",
                    "I have ₹10000. Help me manage it for 30 days."
            );
        }
        return List.of(
                "How can I save more money?",
                "Predict my monthly spending.",
                "I have ₹10000. Help me manage it for 30 days."
        );
    }

    private Map<String, Object> buildVisualData(
            String query,
            AiInsightsResponse insights,
            SavingsAnalysisResponse savings,
            SpendingForecastResponse forecast,
            BudgetPlanResponse budgetPlan
    ) {
        Map<String, Object> visual = new LinkedHashMap<>();
        String lower = query.toLowerCase();

        if (budgetPlan != null) {
            visual.put("type", "budget_plan");
            visual.put("availableAmount", budgetPlan.getAvailableAmount());
            visual.put("days", budgetPlan.getDays());
            visual.put("savingsBuffer", budgetPlan.getSavingsBuffer());
            visual.put("spendableBudget", budgetPlan.getSpendableBudget());
            visual.put("dailySpendingLimit", budgetPlan.getDailySpendingLimit());
            visual.put("allocations", budgetPlan.getAllocations());
            return visual;
        }

        if (lower.contains("daily") || lower.contains("today") || lower.contains("week")
                || lower.contains("7 days") || lower.contains("last 7") || lower.contains("last seven")
                || lower.contains("आज") || lower.contains("दैनिक") || lower.contains("सप्ताह") || lower.contains("aaj")) {
            visual.put("type", "weekly_daily");
            visual.put("todayTotal", insights.getDaily().getTotalToday());
            visual.put("last7DaysTotal", insights.getWeekly().getLast7DaysTotal());
            visual.put("dailyComparison", insights.getWeekly().getDailyComparison());
            return visual;
        }

        if (lower.contains("compare") || lower.contains("last month") || lower.contains("previous")
                || lower.contains("तुलना") || lower.contains("पिछले") || lower.contains("pichle")) {
            visual.put("type", "monthly_comparison");
            visual.put("comparison", insights.getMonthlyComparison());
            return visual;
        }

        if (lower.contains("predict") || lower.contains("forecast") || lower.contains("future")
                || lower.contains("अनुमान") || lower.contains("भविष्य") || lower.contains("bhavishya")) {
            visual.put("type", "forecast");
            visual.put("forecast", forecast);
            return visual;
        }

        if (lower.contains("save") || lower.contains("saving") || lower.contains("waste")
                || lower.contains("बचत") || lower.contains("बचा") || lower.contains("bachat")) {
            visual.put("type", "savings");
            visual.put("currentMonthSpend", savings.getCurrentMonthSpend());
            visual.put("estimatedMonthlySavingsPotential", savings.getEstimatedMonthlySavingsPotential());
            visual.put("estimatedSixMonthSavingsPotential", savings.getEstimatedSixMonthSavingsPotential());
            visual.put("recommendations", savings.getRecommendations());
            return visual;
        }

        // Default visual: category breakdown + budget progress
        if (!insights.getCategoryAnalysis().isEmpty() || insights.getMonthly().getMonthlyBudgetLimit().compareTo(BigDecimal.ZERO) > 0) {
            visual.put("type", "overview");
            visual.put("currentMonthTotal", insights.getMonthly().getCurrentMonthTotal());
            visual.put("monthlyBudgetLimit", insights.getMonthly().getMonthlyBudgetLimit());
            visual.put("budgetPercentageUsed", insights.getMonthly().getBudgetPercentageUsed());
            visual.put("categories", insights.getCategoryAnalysis().stream().limit(5).toList());
            return visual;
        }

        return Collections.emptyMap();
    }

    private String serializeMetadata(Map<String, Object> metadata) {
        try {
            return objectMapper.writeValueAsString(metadata);
        } catch (Exception e) {
            return "{}";
        }
    }

    private Map<String, Object> deserializeMetadata(String json) {
        if (json == null || json.isBlank()) {
            return Collections.emptyMap();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return Collections.emptyMap();
        }
    }
}
