package com.expacker;

import com.expacker.dto.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "jwt.secret=VGVzdEpXVFNlY3JldEtleUZvckV4cGFja2VySW50ZWdyYXRpb25UZXN0czIwMjY="
})
public class AuthAndOwnershipTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private String randomEmail() {
        return "user_" + UUID.randomUUID().toString().substring(0, 8) + "@test.com";
    }

    private String registerAndGetToken(String name, String email, String password) throws Exception {
        RegisterRequest registerReq = RegisterRequest.builder()
                .name(name)
                .email(email)
                .password(password)
                .build();

        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(email.toLowerCase()))
                .andReturn();

        AuthResponse auth = objectMapper.readValue(result.getResponse().getContentAsString(), AuthResponse.class);
        return auth.getToken();
    }

    @Test
    @DisplayName("Unauthenticated request to protected endpoint returns 401")
    void testUnauthenticatedAccessReturns401() throws Exception {
        mockMvc.perform(get("/api/expenses"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"));
    }

    @Test
    @DisplayName("Registration succeeds and rejects duplicate email")
    void testRegistrationAndDuplicateRejection() throws Exception {
        String email = randomEmail();

        RegisterRequest req = RegisterRequest.builder()
                .name("Alice Wonderland")
                .email(email)
                .password("secretPassword123")
                .build();

        // 1. First registration succeeds
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.name").value("Alice Wonderland"))
                .andExpect(jsonPath("$.user.email").value(email.toLowerCase()));

        // 2. Duplicate registration fails with 400 Bad Request
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("already registered")));
    }

    @Test
    @DisplayName("Login with valid credentials returns JWT and user details")
    void testLoginValidCredentials() throws Exception {
        String email = randomEmail();
        registerAndGetToken("Bob Builder", email, "builderPass123");

        LoginRequest loginReq = LoginRequest.builder()
                .email(email)
                .password("builderPass123")
                .build();

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.email").value(email.toLowerCase()))
                .andExpect(jsonPath("$.user.name").value("Bob Builder"));
    }

    @Test
    @DisplayName("Login with invalid password returns 401")
    void testLoginInvalidPassword() throws Exception {
        String email = randomEmail();
        registerAndGetToken("Charlie Brown", email, "charliePass1");

        LoginRequest loginReq = LoginRequest.builder()
                .email(email)
                .password("wrongPassword")
                .build();

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Unauthorized"));
    }

    @Test
    @DisplayName("Multi-User Data Isolation: User A cannot read, update, or delete User B's expenses")
    void testMultiUserExpenseIsolation() throws Exception {
        String tokenA = registerAndGetToken("User A", randomEmail(), "passwordA123");
        String tokenB = registerAndGetToken("User B", randomEmail(), "passwordB123");

        // User A creates Expense A
        ExpenseRequest expReqA = ExpenseRequest.builder()
                .title("User A Dinner")
                .amount(BigDecimal.valueOf(250.00))
                .category("Food")
                .description("Dinner with team")
                .expenseDate(LocalDate.now())
                .build();

        MvcResult createAResult = mockMvc.perform(post("/api/expenses")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(expReqA)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("User A Dinner"))
                .andReturn();

        ExpenseResponse expA = objectMapper.readValue(createAResult.getResponse().getContentAsString(), ExpenseResponse.class);

        // User B creates Expense B
        ExpenseRequest expReqB = ExpenseRequest.builder()
                .title("User B Laptop Stand")
                .amount(BigDecimal.valueOf(1200.00))
                .category("Shopping")
                .description("Office ergonomics")
                .expenseDate(LocalDate.now())
                .build();

        MvcResult createBResult = mockMvc.perform(post("/api/expenses")
                        .header("Authorization", "Bearer " + tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(expReqB)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("User B Laptop Stand"))
                .andReturn();

        ExpenseResponse expB = objectMapper.readValue(createBResult.getResponse().getContentAsString(), ExpenseResponse.class);

        // Verify User A only sees their own expenses
        mockMvc.perform(get("/api/expenses")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$[?(@.id == " + expA.getId() + ")]").exists())
                .andExpect(jsonPath("$[?(@.id == " + expB.getId() + ")]").doesNotExist());

        // Verify User B only sees their own expenses
        mockMvc.perform(get("/api/expenses")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(1))))
                .andExpect(jsonPath("$[?(@.id == " + expB.getId() + ")]").exists())
                .andExpect(jsonPath("$[?(@.id == " + expA.getId() + ")]").doesNotExist());

        // IDOR Attack: User A attempts to GET User B's expense directly by ID -> must return 404
        mockMvc.perform(get("/api/expenses/" + expB.getId())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound());

        // IDOR Attack: User A attempts to PUT User B's expense -> must return 404
        ExpenseRequest updateAttempt = ExpenseRequest.builder()
                .title("Malicious Title Update")
                .amount(BigDecimal.valueOf(1.00))
                .category("Food")
                .expenseDate(LocalDate.now())
                .build();

        mockMvc.perform(put("/api/expenses/" + expB.getId())
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateAttempt)))
                .andExpect(status().isNotFound());

        // IDOR Attack: User A attempts to DELETE User B's expense -> must return 404
        mockMvc.perform(delete("/api/expenses/" + expB.getId())
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isNotFound());

        // Verify Expense B still exists intact for User B
        mockMvc.perform(get("/api/expenses/" + expB.getId())
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("User B Laptop Stand"));
    }

    @Test
    @DisplayName("Multi-User Budget Isolation: User A budget does not affect User B budget or analytics")
    void testMultiUserBudgetIsolation() throws Exception {
        String tokenA = registerAndGetToken("Budget User A", randomEmail(), "passBudgetA");
        String tokenB = registerAndGetToken("Budget User B", randomEmail(), "passBudgetB");

        // User A configures budget limit of 15000
        BudgetRequest budgetA = BudgetRequest.builder()
                .monthlyLimit(BigDecimal.valueOf(15000.00))
                .build();

        mockMvc.perform(post("/api/budget")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(budgetA)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.monthlyLimit").value(15000.00));

        // User A adds an expense of 3000
        ExpenseRequest expA = ExpenseRequest.builder()
                .title("Groceries")
                .amount(BigDecimal.valueOf(3000.00))
                .category("Food")
                .expenseDate(LocalDate.now())
                .build();

        mockMvc.perform(post("/api/expenses")
                        .header("Authorization", "Bearer " + tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(expA)))
                .andExpect(status().isCreated());

        // Verify User A budget status reflects their spending
        mockMvc.perform(get("/api/budget")
                        .header("Authorization", "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monthlyLimit").value(15000.00))
                .andExpect(jsonPath("$.currentMonthExpense").value(3000.00))
                .andExpect(jsonPath("$.remainingBudget").value(12000.00));

        // Verify User B budget status is completely independent (0 limit, 0 expenses)
        mockMvc.perform(get("/api/budget")
                        .header("Authorization", "Bearer " + tokenB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monthlyLimit").value(0))
                .andExpect(jsonPath("$.currentMonthExpense").value(0))
                .andExpect(jsonPath("$.remainingBudget").value(0));
    }

    @Test
    @DisplayName("/api/auth/me requires authentication and returns current user for valid JWT")
    void testAuthMeEndpoint() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        String email = randomEmail();
        String token = registerAndGetToken("Me User", email, "passMeUser1");

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email.toLowerCase()))
                .andExpect(jsonPath("$.name").value("Me User"));
    }

    @Test
    @DisplayName("CORS preflight OPTIONS succeeds for production Vercel origin")
    void testCorsPreflightForProductionOrigin() throws Exception {
        mockMvc.perform(options("/api/auth/login")
                        .header("Origin", "https://expacker-spring-boot.vercel.app")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "Content-Type,Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://expacker-spring-boot.vercel.app"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }
}
