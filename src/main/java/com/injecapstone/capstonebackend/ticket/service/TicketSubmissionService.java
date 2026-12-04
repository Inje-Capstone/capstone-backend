package com.injecapstone.capstonebackend.ticket.service;

import com.injecapstone.capstonebackend.global.error.BusinessException;
import com.injecapstone.capstonebackend.global.error.ErrorCode;
import com.injecapstone.capstonebackend.ticket.domain.TicketStatus;
import com.injecapstone.capstonebackend.ticket.domain.TicketSubmission;
import com.injecapstone.capstonebackend.ticket.repository.TicketSubmissionRepository;
import com.injecapstone.capstonebackend.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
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
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TicketSubmissionService {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    private final TicketSubmissionRepository submissions;
    private final UserRepository users;
    private final TicketImageStorage storage;

    @Transactional
    public SubmissionResponse submit(Long userId, MultipartFile file) {
        Instant now = Instant.now();
        TicketImage image = TicketImage.read(file);

        var user = users.findByIdForUpdate(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        var existing = submissions.findByUser_IdAndImageHash(userId, image.hash());
        if (existing.isPresent()) {
            return response(existing.get());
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
        return response(submission);
    }

    private static SubmissionResponse response(TicketSubmission submission) {
        return new SubmissionResponse(
                submission.getId(),
                submission.getWeekStart(),
                submission.getStatus()
        );
    }

    public record SubmissionResponse(Long id, LocalDate weekStart, TicketStatus status) {
    }
}