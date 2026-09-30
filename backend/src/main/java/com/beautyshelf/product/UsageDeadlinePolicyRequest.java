package com.beautyshelf.product;

import jakarta.validation.constraints.NotNull;

public record UsageDeadlinePolicyRequest(@NotNull UsageDeadlinePolicy policy) {
}
