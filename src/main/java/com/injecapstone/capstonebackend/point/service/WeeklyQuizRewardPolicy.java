package com.injecapstone.capstonebackend.point.service;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;

final class WeeklyQuizRewardPolicy {

    static final int ATTEMPTS_PER_MILESTONE = 15;
    static final int MAX_MILESTONES = 2;
    static final int POINTS_PER_MILESTONE = 3;

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private WeeklyQuizRewardPolicy() {
    }

    static LocalDate startOfWeek(Instant now) {
        return LocalDate.ofInstant(now, SEOUL)
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    static Instant startOfDay(LocalDate day) {
        return day.atStartOfDay(SEOUL).toInstant();
    }

    static int reachedMilestones(long attemptCount) {
        return (int) Math.min(attemptCount / ATTEMPTS_PER_MILESTONE, MAX_MILESTONES);
    }
}
