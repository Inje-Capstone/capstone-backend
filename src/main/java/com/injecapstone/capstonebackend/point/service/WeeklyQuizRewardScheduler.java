package com.injecapstone.capstonebackend.point.service;

import com.injecapstone.capstonebackend.quiz.repository.QuizAttemptRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Slf4j
@Component
@RequiredArgsConstructor
public class WeeklyQuizRewardScheduler {

    private final QuizAttemptRepository quizAttemptRepository;
    private final PointService pointService;

    @Scheduled(cron = "0 5 0,6,12,18 * * MON", zone = "Asia/Seoul")
    public void settlePreviousWeek() {
        settlePreviousWeek(Instant.now(), ZoneId.systemDefault());
    }

    void settlePreviousWeek(Instant now, ZoneId submissionZone) {
        LocalDate currentMonday = WeeklyQuizRewardPolicy.startOfWeek(now);
        LocalDate previousMonday = currentMonday.minusWeeks(1);

        LocalDateTime startAt = LocalDateTime.ofInstant(
                WeeklyQuizRewardPolicy.startOfDay(previousMonday), submissionZone
        );
        LocalDateTime endAt = LocalDateTime.ofInstant(
                WeeklyQuizRewardPolicy.startOfDay(currentMonday), submissionZone
        );

        for (var candidate : quizAttemptRepository.findWeeklyRewardCandidates(
                startAt, endAt, WeeklyQuizRewardPolicy.ATTEMPTS_PER_MILESTONE
        )) {
            try {
                pointService.awardWeeklyQuizReward(
                        candidate.getUserId(), previousMonday, candidate.getAttemptCount(), now
                );
            } catch (RuntimeException exception) {
                log.error("주간 퀴즈 보상 정산 실패: userId={}, weekStart={}",
                        candidate.getUserId(), previousMonday, exception);
            }
        }
    }
}
