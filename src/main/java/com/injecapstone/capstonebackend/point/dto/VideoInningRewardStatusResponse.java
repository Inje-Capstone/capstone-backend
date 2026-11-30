package com.injecapstone.capstonebackend.point.dto;

import java.time.Instant;

public record VideoInningRewardStatusResponse(
        int dailyLimit,
        long earnedToday,
        long remainingToday,
        Instant resetsAt
) {
}
