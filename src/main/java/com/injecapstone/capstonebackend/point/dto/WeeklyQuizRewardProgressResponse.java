package com.injecapstone.capstonebackend.point.dto;

import java.time.Instant;
import java.time.LocalDate;

public record WeeklyQuizRewardProgressResponse(
        LocalDate weekStart,
        Instant weekEndsAt,
        long attemptCount,
        int estimatedPoints,
        Integer nextTargetAttempts
) {
}
