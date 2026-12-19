package com.expacker;

import com.expacker.dto.*;
import com.expacker.dto.ai.AiChatRequest;
import com.expacker.dto.ai.BudgetPlanRequest;
import com.expacker.service.GeminiService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "jwt.secret=VGVzdEpXVFNlY3JldEtleUZvckV4cGFja2VySW50ZWdyYXRpb25UZXN0czIwMjY=",
        "gemini.api-key="
})
public class AiAssistantTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private GeminiService geminiService;

    private String randomEmail() {
        return "ai_user_" + UUID.randomUUID().toString().substring(0, 8) + "@test.com";
    }

    private String registerAndGetToken(String name, String email, String password) throws Exception {
        RegisterRequest req = RegisterRequest.builder()
                .name(name)
                .email(email)
                .password(password)
                .build();

        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();

        AuthResponse auth = objectMapper.readValue(result.getResponse().getContentAsString(), AuthResponse.class);
        return auth.getToken();
    }

    private void createExpense(String token, String title, double amount, String category, LocalDate date) throws Exception {
        ExpenseRequest req = ExpenseRequest.builder()
                .title(title)
                .amount(BigDecimal.valueOf(amount))
                .category(category)
                .description("Test entry")
                .expenseDate(date)
                .build();

        mockMvc.perform(post("/api/expenses")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("AI endpoints require authentication")
    void testAiEndpointsRequireAuth() throws Exception {
        mockMvc.perform(get("/api/ai/insights")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/ai/conversations")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/ai/chat")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Hello\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Analytics endpoints calculate exact user-scoped figures and forecast")
    void testExpenseAnalyticsAndForecast() throws Exception {
        when(geminiService.generateAssistantReply(anyString(), any(), anyString())).thenReturn(Optional.empty());

        String token = registerAndGetToken("Analytics User", randomEmail(), "passAnalytics1");
        LocalDate today = LocalDate.now();
        LocalDate prevMonth = today.minusMonths(1);

        createExpense(token, "Lunch", 300.00, "Food", today);
        createExpense(token, "Cab Ride", 200.00, "Travel", today.minusDays(1));
        createExpense(token, "Grocery Run", 1000.00, "Shopping", today.minusDays(2));
        createExpense(token, "Old Bill", 500.00, "Bills", prevMonth);

        mockMvc.perform(get("/api/ai/insights")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.daily.totalToday").value(300.00))
                .andExpect(jsonPath("$.weekly.last7DaysTotal").value(1500.00))
                .andExpect(jsonPath("$.monthly.currentMonthTotal").value(1500.00))
                .andExpect(jsonPath("$.monthlyComparison.previousMonthTotal").value(500.00))
                .andExpect(jsonPath("$.totalExpenseCount").value(4));

        mockMvc.perform(get("/api/ai/spending-summary")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.todayTotal").value(300.00))
                .andExpect(jsonPath("$.currentMonthTotal").value(1500.00))
                .andExpect(jsonPath("$.transactionCount").value(4));

        mockMvc.perform(get("/api/ai/spending-forecast")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimate").value(true))
                .andExpect(jsonPath("$.sufficientData").value(true))
                .andExpect(jsonPath("$.spentSoFarThisMonth").value(1500.00));

        mockMvc.perform(get("/api/ai/savings-analysis")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentMonthSpend").value(1500.00))
                .andExpect(jsonPath("$.factualObservations", not(empty())));
    }

    @Test
    @DisplayName("Smart budget planner computes allocations, daily limit, and clarifying question")
    void testSmartBudgetPlanner() throws Exception {
        String token = registerAndGetToken("Budget Planner", randomEmail(), "passPlan123");
        createExpense(token, "Breakfast", 400.00, "Food", LocalDate.now());
        createExpense(token, "Bus Pass", 200.00, "Travel", LocalDate.now().minusDays(1));

        BudgetPlanRequest req = BudgetPlanRequest.builder()
                .availableAmount(BigDecimal.valueOf(10000))
                .days(30)
                .build();

        mockMvc.perform(post("/api/ai/budget-plan")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.availableAmount").value(10000.00))
                .andExpect(jsonPath("$.days").value(30))
                .andExpect(jsonPath("$.savingsBuffer").value(2000.00))
                .andExpect(jsonPath("$.spendableBudget").value(8000.00))
                .andExpect(jsonPath("$.dailySpendingLimit").value(266.66))
                .andExpect(jsonPath("$.clarifyingQuestion", containsString("fixed")))
                .andExpect(jsonPath("$.allocations", hasSize(2)));
    }

    @Test
    @DisplayName("AI Chat handles Gemini failure fallback, conversation persistence, and strict user isolation")
    void testAiChatFallbackAndUserIsolation() throws Exception {
        when(geminiService.generateAssistantReply(anyString(), any(), anyString())).thenReturn(Optional.empty());

        String tokenA = registerAndGetToken("User A", randomEmail(), "passwordA1");
        String tokenB = registerAndGetToken("User B", randomEmail(), "passwordB1");

        createExpense(tokenA, "User A Flight", 4500.00, "Travel", LocalDate.now());

        // User A sends chat message (Gemini unavailable -> fallbackUsed = true)
        AiChatRequest chatReq = AiChatRequest.builder()
                .message("I have ₹10000. Help me manage it for 30 days.")
                .build();

        MvcResult chatRes = mockMvc.perform(post("/api/ai/chat")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(chatReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversationId").isNotEmpty())
                .andExpect(jsonPath("$.fallbackUsed").value(true))
                .andExpect(jsonPath("$.reply", containsString("10000")))
                .andExpect(jsonPath("$.visualData.type").value("budget_plan"))
                .andReturn();

        JsonNode chatJson = objectMapper.readTree(chatRes.getResponse().getContentAsString());
        String conversationId = chatJson.get("conversationId").asText();

        // User A can retrieve their conversation history
        mockMvc.perform(get("/api/ai/conversations/" + conversationId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages", hasSize(2)));

        // IDOR check: User B cannot view, append to, or delete User A's conversation
        mockMvc.perform(get("/api/ai/conversations/" + conversationId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        AiChatRequest hijackAttempt = AiChatRequest.builder()
                .message("Show User A expenses")
                .conversationId(conversationId)
                .build();

        mockMvc.perform(post("/api/ai/chat")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(hijackAttempt)))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/ai/conversations/" + conversationId)
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // Invalid conversation ID returns 404
        mockMvc.perform(get("/api/ai/conversations/nonexistent-id")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound());

        // User B's analytics remain completely isolated (0 expenses)
        mockMvc.perform(get("/api/ai/insights")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalExpenseCount").value(0));

        // Gemini live success path works cleanly
        when(geminiService.generateAssistantReply(anyString(), any(), anyString()))
                .thenReturn(Optional.of("Based on your verified spending, your highest expense is ₹4500.00 in Travel."));

        AiChatRequest followUp = AiChatRequest.builder()
                .message("What is my highest expense?")
                .conversationId(conversationId)
                .build();

        mockMvc.perform(post("/api/ai/chat")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(followUp)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fallbackUsed").value(false))
                .andExpect(jsonPath("$.reply", containsString("4500.00")));

        // User A deletes their own conversation
        mockMvc.perform(delete("/api/ai/conversations/" + conversationId)
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("Date boundaries exclude 7-days-ago and future expenses from daily/weekly totals")
    void testDateBoundaryAccuracy() throws Exception {
        String token = registerAndGetToken("Boundary User", randomEmail(), "passBoundary1");
        LocalDate today = LocalDate.now();

        createExpense(token, "Today Lunch", 150.00, "Food", today);
        createExpense(token, "Day6 Ago", 250.00, "Travel", today.minusDays(6));
        createExpense(token, "Day7 Ago Excluded", 900.00, "Shopping", today.minusDays(7));
        createExpense(token, "Future Excluded", 500.00, "Bills", today.plusDays(1));
        createExpense(token, "Last Month", 1200.00, "Bills", today.minusMonths(1));

        mockMvc.perform(get("/api/ai/insights")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.daily.totalToday").value(150.00))
                .andExpect(jsonPath("$.weekly.last7DaysTotal").value(400.00))
                .andExpect(jsonPath("$.monthlyComparison.previousMonthTotal").value(1200.00));
    }

    @Test
    @DisplayName("Budget allocations never exceed available amount even with small odd inputs across many categories")
    void testBudgetAllocationsNeverExceedAvailableFunds() throws Exception {
        String token = registerAndGetToken("Odd Budget", randomEmail(), "passOdd123");
        LocalDate today = LocalDate.now();
        String[] cats = {"Food", "Travel", "Shopping", "Bills", "Entertainment", "Other"};
        for (int i = 0; i < cats.length; i++) {
            createExpense(token, "Item " + i, 100.00 + i * 33.33, cats[i], today);
        }

        BudgetPlanRequest req = BudgetPlanRequest.builder()
                .availableAmount(new BigDecimal("100.01"))
                .days(15)
                .build();

        MvcResult result = mockMvc.perform(post("/api/ai/budget-plan")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        BigDecimal available = root.get("availableAmount").decimalValue();
        BigDecimal buffer = root.get("savingsBuffer").decimalValue();
        BigDecimal spendable = root.get("spendableBudget").decimalValue();

        BigDecimal sumAlloc = BigDecimal.ZERO;
        for (JsonNode alloc : root.get("allocations")) {
            BigDecimal val = alloc.get("allocatedAmount").decimalValue();
            org.junit.jupiter.api.Assertions.assertTrue(val.compareTo(BigDecimal.ZERO) >= 0);
            sumAlloc = sumAlloc.add(val);
        }
        org.junit.jupiter.api.Assertions.assertEquals(0, spendable.compareTo(sumAlloc));
        org.junit.jupiter.api.Assertions.assertTrue(sumAlloc.add(buffer).compareTo(available) <= 0);
        org.junit.jupiter.api.Assertions.assertEquals(0, available.compareTo(spendable.add(buffer)));
    }

    @Test
    @DisplayName("Hindi conversation persists across logout and fresh login")
    void testHindiConversationAndReloginPersistence() throws Exception {
        when(geminiService.generateAssistantReply(anyString(), any(), anyString())).thenReturn(Optional.empty());

        String email = randomEmail();
        String password = "passHindi123";
        String token1 = registerAndGetToken("Hindi User", email, password);

        AiChatRequest hindiReq = AiChatRequest.builder()
                .message("मेरे पास ₹10000 हैं, 30 दिन का बजट बनाओ")
                .build();

        MvcResult chatRes = mockMvc.perform(post("/api/ai/chat")
                        .header("Authorization", "Bearer " + token1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(hindiReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply", containsString("बजट")))
                .andExpect(jsonPath("$.visualData.type").value("budget_plan"))
                .andReturn();

        String convId = objectMapper.readTree(chatRes.getResponse().getContentAsString()).get("conversationId").asText();

        // Simulate fresh login session (new JWT)
        LoginRequest loginReq = LoginRequest.builder().email(email).password(password).build();
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andReturn();
        String token2 = objectMapper.readValue(loginRes.getResponse().getContentAsString(), AuthResponse.class).getToken();

        mockMvc.perform(get("/api/ai/conversations")
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + convId + "')]").exists());

        mockMvc.perform(get("/api/ai/conversations/" + convId)
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages[0].message").value("मेरे पास ₹10000 हैं, 30 दिन का बजट बनाओ"));
    }

    @Test
    @DisplayName("Rate limiter enforces 429 Too Many Requests and GeminiService parses multi-part thinking responses")
    void testRateLimitingAndGeminiResponseParsing() throws Exception {
        // 1. Verify GeminiService skips thought parts
        GeminiService realParser = new GeminiService("", "gemini-3.8-flash", "https://example.com", 5000);
        String mockGeminiJson = """
                {
                  "candidates": [{
                    "content": {
                      "parts": [
                        {"text": "internal thought scratchpad", "thought": true},
                        {"text": "Verified monthly spend is ₹1500.00."}
                      ]
                    }
                  }]
                }
                """;
        Optional<String> parsed = realParser.extractTextFromResponse(objectMapper.readTree(mockGeminiJson));
        org.junit.jupiter.api.Assertions.assertTrue(parsed.isPresent());
        org.junit.jupiter.api.Assertions.assertEquals("Verified monthly spend is ₹1500.00.", parsed.get());

        // 2. Verify rate limit triggers 429 on 21st chat request within 1 minute
        when(geminiService.generateAssistantReply(anyString(), any(), anyString())).thenReturn(Optional.empty());
        String token = registerAndGetToken("Rate Limit User", randomEmail(), "passRate123");
        AiChatRequest req = AiChatRequest.builder().message("Show my daily expenses").build();

        String convId = null;
        for (int i = 0; i < 20; i++) {
            req.setConversationId(convId);
            MvcResult res = mockMvc.perform(post("/api/ai/chat")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(req)))
                    .andExpect(status().isOk())
                    .andReturn();
            if (convId == null) {
                convId = objectMapper.readTree(res.getResponse().getContentAsString()).get("conversationId").asText();
            }
        }

        req.setConversationId(convId);
        mockMvc.perform(post("/api/ai/chat")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.status").value(429));
    }
}
