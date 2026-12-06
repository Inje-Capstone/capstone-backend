package com.injecapstone.capstonebackend.ticket.repository;

import com.injecapstone.capstonebackend.ticket.domain.TicketStatus;
import com.injecapstone.capstonebackend.ticket.domain.TicketSubmission;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.time.LocalDate;
import java.util.Optional;

public interface TicketSubmissionRepository extends JpaRepository<TicketSubmission, Long> {

    @Query("select t.imageKey from TicketSubmission t where t.user.id = :userId")
    List<String> findImageKeys(@Param("userId") Long userId);

    @Modifying
    @Query("delete from TicketSubmission t where t.user.id = :userId")
    void deleteForUser(@Param("userId") Long userId);

    Optional<TicketSubmission> findByUser_IdAndImageHash(Long userId, String imageHash);

    Optional<TicketSubmission> findByIdAndUser_Id(Long id, Long userId);

    long countByUser_IdAndWeekStartAndStatus(Long userId, LocalDate weekStart, TicketStatus status);
    long countByUser_IdAndWeekStart(Long userId, LocalDate weekStart);

    Slice<TicketSubmission> findByUser_IdOrderByIdDesc(Long userId, Pageable pageable);

    Slice<TicketSubmission> findByStatusOrderByIdAsc(TicketStatus status, Pageable pageable);
}