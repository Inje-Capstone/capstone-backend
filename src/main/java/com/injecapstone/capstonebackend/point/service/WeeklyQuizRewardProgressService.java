package com.injecapstone.capstonebackend.point.service;

import com.injecapstone.capstonebackend.point.dto.WeeklyQuizRewardProgressResponse;
import com.injecapstone.capstonebackend.quiz.repository.QuizAttemptRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Service
@RequiredArgsConstructor
public class WeeklyQuizRewardProgressService {

    private final QuizAttemptRepository quizAttemptRepository;

    @Transactional(readOnly = true)
    public WeeklyQuizRewardProgressResponse getProgress(Long userId, Instant now, ZoneId submissionZone) {
        LocalDate weekStart = WeeklyQuizRewardPolicy.startOfWeek(now);
        Instant weekEndsAt = WeeklyQuizRewardPolicy.startOfDay(weekStart.plusWeeks(1));
        long attemptCount = quizAttemptRepository.countMyAttemptsInPeriod(
                userId,
                LocalDateTime.ofInstant(WeeklyQuizRewardPolicy.startOfDay(weekStart), submissionZone),
                LocalDateTime.ofInstant(weekEndsAt, submissionZone)
        );
        int milestones = WeeklyQuizRewardPolicy.reachedMilestones(attemptCount);
        Integer nextTargetAttempts = milestones < WeeklyQuizRewardPolicy.MAX_MILESTONES
                ? (milestones + 1) * WeeklyQuizRewardPolicy.ATTEMPTS_PER_MILESTONE
                : null;
        return new WeeklyQuizRewardProgressResponse(
                weekStart, weekEndsAt, attemptCount,
                milestones * WeeklyQuizRewardPolicy.POINTS_PER_MILESTONE, nextTargetAttempts
        );
    }
}
