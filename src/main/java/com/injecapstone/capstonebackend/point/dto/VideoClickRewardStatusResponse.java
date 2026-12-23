package com.injecapstone.capstonebackend.point.dto;

import java.time.Instant;

public record VideoClickRewardStatusResponse(boolean claimedToday, Instant resetsAt) {
}