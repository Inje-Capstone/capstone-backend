package com.injecapstone.capstonebackend.ticket.service;

import com.injecapstone.capstonebackend.ticket.domain.TicketImageDeletion;
import com.injecapstone.capstonebackend.ticket.repository.TicketImageDeletionRepository;
import com.injecapstone.capstonebackend.ticket.repository.TicketSubmissionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Slf4j
@Service
@RequiredArgsConstructor
public class TicketImageCleanup {

    private final TicketSubmissionRepository submissions;
    private final TicketImageDeletionRepository deletions;
    private final TicketImageStorage storage;

    @Transactional(propagation = Propagation.MANDATORY)
    public void removeAccountSubmissions(Long userId) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        var deletionRequests = submissions.findImageKeys(userId).stream()
                .map(key -> new TicketImageDeletion(key, now))
                .toList();

        deletions.saveAll(deletionRequests);
        submissions.deleteForUser(userId);
    }

    @Scheduled(fixedDelay = 60_000)
    public void deleteQueuedImages() {
        if (!storage.isAvailable()) {
            return;
        }

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        var due = deletions.findTop10ByNextAttemptAtUtcLessThanEqualOrderByNextAttemptAtUtcAsc(now);

        for (var deletion : due) {
            String key = deletion.getImageKey();
            try {
                storage.delete(key);
                deletions.deleteById(key);
            } catch (RuntimeException exception) {
                log.warn("티켓 이미지 삭제 실패: key={}", key, exception);
                deletions.defer(key, LocalDateTime.now(ZoneOffset.UTC).plusMinutes(5));
            }
        }
    }
}