package com.expacker.controller;

import com.expacker.dto.ai.*;
import com.expacker.service.AiChatService;
import com.expacker.service.BudgetPlanningService;
import com.expacker.service.ExpenseAnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
@Tag(name = "Expacker AI Controller", description = "AI Financial Assistant, Analytics, Budget Planner, Savings Coach, and Forecast APIs")
public class AiController {

    private final AiChatService aiChatService;
    private final ExpenseAnalyticsService analyticsService;
    private final BudgetPlanningService budgetPlanningService;

    @PostMapping("/chat")
    @Operation(summary = "Chat with Expacker AI", description = "Processes user finance question with grounded database analytics and optional Gemini AI response")
    public ResponseEntity<AiChatResponse> chat(@Valid @RequestBody AiChatRequest request) {
        return ResponseEntity.ok(aiChatService.chat(request));
    }

    @GetMapping("/conversations")
    @Operation(summary = "List AI conversations", description = "Retrieves all AI conversations owned by the authenticated user")
    public ResponseEntity<List<AiConversationSummaryDto>> getConversations() {
        return ResponseEntity.ok(aiChatService.getConversations());
    }

    @GetMapping("/conversations/{id}")
    @Operation(summary = "Get AI conversation details", description = "Retrieves messages for a specific conversation owned by the authenticated user")
    public ResponseEntity<AiConversationDetailDto> getConversation(@PathVariable String id) {
        return ResponseEntity.ok(aiChatService.getConversation(id));
    }

    @DeleteMapping("/conversations/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Delete AI conversation", description = "Deletes an AI conversation and its messages owned by the authenticated user")
    public ResponseEntity<Void> deleteConversation(@PathVariable String id) {
        aiChatService.deleteConversation(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/insights")
    @Operation(summary = "Get comprehensive expense insights", description = "Computes daily, weekly, monthly, category, comparison, and behaviour analytics")
    public ResponseEntity<AiInsightsResponse> getInsights() {
        return ResponseEntity.ok(analyticsService.getInsights());
    }

    @GetMapping("/spending-summary")
    @Operation(summary = "Get spending summary", description = "Retrieves concise spending summary metrics for the authenticated user")
    public ResponseEntity<SpendingSummaryResponse> getSpendingSummary() {
        return ResponseEntity.ok(analyticsService.getSpendingSummary());
    }

    @PostMapping("/budget-plan")
    @Operation(summary = "Generate smart budget plan", description = "Creates a personalized category and daily spending budget plan for a target amount and duration")
    public ResponseEntity<BudgetPlanResponse> createBudgetPlan(@Valid @RequestBody BudgetPlanRequest request) {
        return ResponseEntity.ok(budgetPlanningService.createBudgetPlan(request));
    }

    @GetMapping("/savings-analysis")
    @Operation(summary = "Get AI savings analysis", description = "Calculates factual observations and estimated monthly/6-month savings opportunities")
    public ResponseEntity<SavingsAnalysisResponse> getSavingsAnalysis() {
        return ResponseEntity.ok(analyticsService.getSavingsAnalysis());
    }

    @GetMapping("/spending-forecast")
    @Operation(summary = "Get future spending forecast", description = "Estimates month-end spending using historical statistical averages")
    public ResponseEntity<SpendingForecastResponse> getSpendingForecast() {
        return ResponseEntity.ok(analyticsService.getSpendingForecast());
    }
}
