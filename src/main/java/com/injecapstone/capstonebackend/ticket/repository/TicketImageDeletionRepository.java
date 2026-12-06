package com.injecapstone.capstonebackend.ticket.repository;

import com.injecapstone.capstonebackend.ticket.domain.TicketImageDeletion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

public interface TicketImageDeletionRepository extends JpaRepository<TicketImageDeletion, String> {
    @Modifying
    @Transactional
    @Query("update TicketImageDeletion d set d.nextAttemptAtUtc = :nextAttempt where d.imageKey = :key")
    void defer(@Param("key") String key, @Param("nextAttempt") LocalDateTime nextAttempt);

    List<TicketImageDeletion> findTop10ByNextAttemptAtUtcLessThanEqualOrderByNextAttemptAtUtcAsc(
            LocalDateTime now
    );
}