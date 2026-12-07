package com.injecapstone.capstonebackend.ticket.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "ticket_image_deletions")
public class TicketImageDeletion {

    @Id
    @Column(length = 80)
    private String imageKey;

    @Column(nullable = false)
    private LocalDateTime nextAttemptAtUtc;

    public TicketImageDeletion(String imageKey, LocalDateTime nextAttemptAtUtc) {
        this.imageKey = imageKey;
        this.nextAttemptAtUtc = nextAttemptAtUtc;
    }
}