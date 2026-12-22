package com.injecapstone.capstonebackend.point.service;

import com.injecapstone.capstonebackend.global.error.BusinessException;
import com.injecapstone.capstonebackend.global.error.ErrorCode;
import com.injecapstone.capstonebackend.point.domain.PointTransaction;
import com.injecapstone.capstonebackend.point.dto.PointHistoryDirection;
import com.injecapstone.capstonebackend.point.dto.PointHistoryResponse;
import com.injecapstone.capstonebackend.point.dto.VideoInningRewardStatusResponse;
import com.injecapstone.capstonebackend.point.repository.PointTransactionRepository;
import com.injecapstone.capstonebackend.user.domain.User;
import com.injecapstone.capstonebackend.user.repository.UserRepository;
import com.injecapstone.capstonebackend.point.dto.VideoClickRewardStatusResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class PointService {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final String VIDEO_CLICK_PREFIX = "video-click:";
    private static final String VIDEO_INNING_PREFIX = "video-inning:";
    private static final String WEEKLY_QUIZ_PREFIX = "quiz-weekly:";
    private static final int DAILY_VIDEO_INNING_LIMIT = 9;
    private static final int MAX_HISTORY_PAGE_SIZE = 100;
    private static final String WEEKLY_TICKET_PREFIX = "ticket-weekly:";
    private static final int WEEKLY_TICKET_REWARD_POINTS = 40;

    private final PointTransactionRepository pointTransactionRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public long getBalance(Long userId) {
        Long balance = pointTransactionRepository.sumAmountByUserId(userId);
        return balance == null ? 0L : balance;
    }

    @Transactional(readOnly = true)
    public PointHistoryResponse getHistory(Long userId, int page, int size) {
        return getHistory(userId, page, size, null);
    }

    @Transactional(readOnly = true)
    public PointHistoryResponse getHistory(Long userId, int page, int size, PointHistoryDirection direction) {
        if (page < 0 || size < 1 || size > MAX_HISTORY_PAGE_SIZE
                || (long) page * size > Integer.MAX_VALUE) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }

        Boolean earned = direction == null ? null : direction == PointHistoryDirection.EARNED;
        var history = pointTransactionRepository.findHistory(userId, earned, PageRequest.of(page, size));
        var items = history.getContent().stream()
                .map(entry -> new PointHistoryResponse.Item(
                        entry.getAmount(),
                        historyType(entry.getEventKey()),
                        entry.getRecordedAtUtc().toInstant(ZoneOffset.UTC)
                ))
                .toList();
        return new PointHistoryResponse(items, page, size, history.hasNext());
    }

    @Transactional(readOnly = true)
    public VideoClickRewardStatusResponse getVideoClickRewardStatus(Long userId, Instant now) {
        LocalDate rewardDate = LocalDate.ofInstant(now, SEOUL);
        boolean claimedToday = pointTransactionRepository.existsByUser_IdAndEventKey(
                userId, videoClickEventKey(rewardDate)
        );
        return new VideoClickRewardStatusResponse(claimedToday, startOfSeoulDay(rewardDate.plusDays(1)));
    }
    @Transactional(readOnly = true)
    public VideoInningRewardStatusResponse getVideoInningRewardStatus(Long userId, Instant now) {
        LocalDate rewardDate = LocalDate.ofInstant(now, SEOUL);
        long earnedToday = countVideoInningAwards(userId, rewardDate);
        return new VideoInningRewardStatusResponse(
                DAILY_VIDEO_INNING_LIMIT,
                earnedToday,
                Math.max(0L, DAILY_VIDEO_INNING_LIMIT - earnedToday),
                startOfSeoulDay(rewardDate.plusDays(1))
        );
    }

    private static PointHistoryResponse.Type historyType(String eventKey) {
        if (eventKey.startsWith(VIDEO_CLICK_PREFIX)) {
            return PointHistoryResponse.Type.VIDEO_CLICK;
        }
        if (eventKey.startsWith(VIDEO_INNING_PREFIX)) {
            return PointHistoryResponse.Type.VIDEO_INNING;
        }
        if (eventKey.startsWith(WEEKLY_QUIZ_PREFIX)) {
            return PointHistoryResponse.Type.WEEKLY_QUIZ;
        }
        if (eventKey.startsWith(WEEKLY_TICKET_PREFIX)) {
            return PointHistoryResponse.Type.WEEKLY_TICKET;
        }
        if (eventKey.startsWith(PointTransaction.SHOP_PURCHASE_PREFIX)) {
            return PointHistoryResponse.Type.SHOP_PURCHASE;
        }
        return PointHistoryResponse.Type.OTHER;
    }

    @Transactional
    public boolean awardVideoClick(Long userId, Instant clickedAt) {
        LocalDate rewardDate = LocalDate.ofInstant(clickedAt, SEOUL);
        String eventKey = videoClickEventKey(rewardDate);

        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        if (pointTransactionRepository.existsByUser_IdAndEventKey(userId, eventKey)) {
            return false;
        }

        pointTransactionRepository.save(new PointTransaction(user, 1, eventKey, clickedAt));
        return true;
    }

    private static String videoClickEventKey(LocalDate rewardDate) {
        return VIDEO_CLICK_PREFIX + rewardDate;
    }
    @Transactional
    public boolean awardVideoInning(Long userId, String gameId, int inning, Instant awardedAt) {
        return awardVideoInnings(userId, gameId, List.of(inning), awardedAt) == 1;
    }

    @Transactional
    public int awardVideoInnings(Long userId, String gameId, List<Integer> innings, Instant awardedAt) {
        if (gameId == null || !gameId.matches("[A-Za-z0-9_-]{1,64}")
                || innings.stream().anyMatch(inning -> inning == null || inning < 1)) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        if (innings.isEmpty()) {
            return 0;
        }

        Instant recordedAt = awardedAt.truncatedTo(ChronoUnit.MICROS);
        LocalDate rewardDate = LocalDate.ofInstant(recordedAt, SEOUL);
        String encodedGameId = HexFormat.of().formatHex(gameId.getBytes(StandardCharsets.UTF_8));
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        long remaining = DAILY_VIDEO_INNING_LIMIT - countVideoInningAwards(userId, rewardDate);
        int awardedPoints = 0;
        for (int inning : innings.stream().distinct().sorted().toList()) {
            if (awardedPoints >= remaining) {
                break;
            }

            String eventKey = VIDEO_INNING_PREFIX + encodedGameId + ":" + inning;
            if (!pointTransactionRepository.existsByUser_IdAndEventKey(userId, eventKey)) {
                pointTransactionRepository.save(new PointTransaction(user, 1, eventKey, recordedAt));
                awardedPoints++;
            }
        }
        return awardedPoints;
    }

    private long countVideoInningAwards(Long userId, LocalDate rewardDate) {
        LocalDateTime startUtc = LocalDateTime.ofInstant(startOfSeoulDay(rewardDate), ZoneOffset.UTC);
        LocalDateTime endUtc = LocalDateTime.ofInstant(startOfSeoulDay(rewardDate.plusDays(1)), ZoneOffset.UTC);
        return pointTransactionRepository.countAwardsBetween(userId, VIDEO_INNING_PREFIX, startUtc, endUtc);
    }

    private static Instant startOfSeoulDay(LocalDate date) {
        return date.atStartOfDay(SEOUL).toInstant();
    }

    @Transactional
    public int awardWeeklyTicketReward(Long userId, LocalDate weekStart, Instant awardedAt) {
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        String eventKey = WEEKLY_TICKET_PREFIX + weekStart;
        if (pointTransactionRepository.existsByUser_IdAndEventKey(userId, eventKey)) {
            return 0;
        }

        pointTransactionRepository.save(
                new PointTransaction(user, WEEKLY_TICKET_REWARD_POINTS, eventKey, awardedAt)
        );
        return WEEKLY_TICKET_REWARD_POINTS;
    }

    @Transactional
    public int awardWeeklyQuizReward(
            Long userId, LocalDate weekStart, long submissionCount, Instant awardedAt
    ) {
        LocalDate today = LocalDate.ofInstant(awardedAt, SEOUL);
        if (weekStart.getDayOfWeek() != DayOfWeek.MONDAY
                || weekStart.plusWeeks(1).isAfter(today)
                || submissionCount < 0) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }

        int milestones = WeeklyQuizRewardPolicy.reachedMilestones(submissionCount);
        if (milestones == 0) {
            return 0;
        }

        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        int awardedPoints = 0;
        for (int milestone = 1; milestone <= milestones; milestone++) {
            String eventKey = WEEKLY_QUIZ_PREFIX + weekStart + ":" + milestone;
            if (!pointTransactionRepository.existsByUser_IdAndEventKey(userId, eventKey)) {
                pointTransactionRepository.save(new PointTransaction(
                        user, WeeklyQuizRewardPolicy.POINTS_PER_MILESTONE, eventKey, awardedAt
                ));
                awardedPoints += WeeklyQuizRewardPolicy.POINTS_PER_MILESTONE;
            }
        }
        return awardedPoints;
    }
}