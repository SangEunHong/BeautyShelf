package com.beautyshelf.withdrawal;

import java.time.LocalDateTime;

public record RejoinCooldownResponse(LocalDateTime availableAt) { }
