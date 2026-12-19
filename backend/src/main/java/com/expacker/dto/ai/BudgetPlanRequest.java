package com.expacker.dto.ai;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BudgetPlanRequest {

    @NotNull(message = "Available amount is required")
    @Positive(message = "Available amount must be greater than zero")
    private BigDecimal availableAmount;

    @NotNull(message = "Number of days is required")
    @Min(value = 1, message = "Duration must be at least 1 day")
    @Max(value = 365, message = "Duration cannot exceed 365 days")
    private Integer days;

    private Boolean fixedObligationsIncluded;
}
