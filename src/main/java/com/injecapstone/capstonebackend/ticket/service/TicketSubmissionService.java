package com.injecapstone.capstonebackend.ticket.service;

import com.injecapstone.capstonebackend.global.error.BusinessException;
import com.injecapstone.capstonebackend.global.error.ErrorCode;
import com.injecapstone.capstonebackend.point.service.PointService;
import com.injecapstone.capstonebackend.ticket.domain.TicketStatus;
import com.injecapstone.capstonebackend.ticket.domain.TicketSubmission;
import com.injecapstone.capstonebackend.ticket.repository.TicketSubmissionRepository;
import com.injecapstone.capstonebackend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TicketSubmissionService {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final int DEMO_UPLOAD_THRESHOLD = 2;
    private static final int MAX_SUBMISSION_PAGE_SIZE = 100;

    private final TicketSubmissionRepository submissions;
    private final UserRepository users;
    private final TicketImageStorage storage;
    private final PointService points;

    @Value("${app.tickets.demo-reward-user-id}")
    private long demoRewardUserId;

    @Transactional(readOnly = true)
    public List<TicketStatusResponse> recentSubmissions(Long userId, int page, int size) {
        if (page < 0 || size < 1 || size > MAX_SUBMISSION_PAGE_SIZE
                || (long) page * size > Integer.MAX_VALUE) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }

        return submissions.findByUser_IdOrderByIdDesc(userId, PageRequest.of(page, size))
                .map(TicketStatusResponse::from)
                .getContent();
    }

    @Transactional(readOnly = true)
    public TicketStatusResponse getSubmission(Long userId, Long submissionId) {
        return submissions.findByIdAndUser_Id(submissionId, userId)
                .map(TicketStatusResponse::from)
                .orElseThrow(() -> new BusinessException(ErrorCode.TICKET_NOT_FOUND));
    }

    @Transactional
    public SubmissionResponse submit(Long userId, MultipartFile file) {
        Instant now = Instant.now();
        TicketImage image = TicketImage.read(file);

        var user = users.findByIdForUpdate(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        var existing = submissions.findByUser_IdAndImageHash(userId, image.hash());
        if (existing.isPresent()) {
            return response(existing.get(), 0);
        }

        LocalDate weekStart = LocalDate.ofInstant(now, SEOUL)
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        String key = "tickets/" + UUID.randomUUID();

        var submission = submissions.saveAndFlush(new TicketSubmission(
                user, weekStart, key, image.mediaType(), image.hash(),
                LocalDateTime.ofInstant(now, ZoneOffset.UTC)
        ));

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    storage.deleteAfterRollback(key);
                }
            }
        });

        storage.put(key, image.mediaType(), image.bytes());

        int awardedPoints = 0;
        if (demoRewardUserId > 0 && demoRewardUserId == userId
                && submissions.countByUser_IdAndWeekStart(userId, weekStart) >= DEMO_UPLOAD_THRESHOLD) {
            awardedPoints = points.awardWeeklyTicketReward(userId, weekStart, now);
        }

        return response(submission, awardedPoints);
    }

    private static SubmissionResponse response(TicketSubmission submission, int awardedPoints) {
        return new SubmissionResponse(
                submission.getId(),
                submission.getWeekStart(),
                submission.getStatus(),
                awardedPoints
        );
    }

    public record TicketStatusResponse(Long id, LocalDate weekStart, TicketStatus status, Instant submittedAt) {
        private static TicketStatusResponse from(TicketSubmission submission) {
            return new TicketStatusResponse(
                    submission.getId(),
                    submission.getWeekStart(),
                    submission.getStatus(),
                    submission.getSubmittedAtUtc().toInstant(ZoneOffset.UTC)
            );
        }
    }

    public record SubmissionResponse(
            Long id, LocalDate weekStart, TicketStatus status, int awardedPoints
    ) {
    }
}