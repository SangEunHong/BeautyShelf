package com.beautyshelf.notification;

import com.beautyshelf.product.UsageDeadlinePolicy;
import jakarta.validation.constraints.NotNull;

public record UsageDeadlineDecisionRequest(@NotNull UsageDeadlinePolicy policy) {
}
