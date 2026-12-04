package com.injecapstone.capstonebackend.ticket.domain;

import com.injecapstone.capstonebackend.user.domain.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "ticket_submissions", uniqueConstraints = {
        @UniqueConstraint(name = "uk_ticket_user_image", columnNames = {"user_id", "image_hash"}),
        @UniqueConstraint(name = "uk_ticket_verified_code", columnNames = "verified_code_hash")
})
public class TicketSubmission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_ticket_submissions_user"))
    private User user;

    @Column(nullable = false, updatable = false)
    private LocalDate weekStart;

    @Column(nullable = false, updatable = false, length = 80)
    private String imageKey;

    @Column(nullable = false, updatable = false, length = 16)
    private String imageType;

    @Column(nullable = false, updatable = false, length = 64)
    private String imageHash;

    @Column(length = 64)
    private String verifiedCodeHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TicketStatus status;

    @Column(nullable = false, updatable = false)
    private LocalDateTime submittedAtUtc;

    private LocalDateTime reviewedAtUtc;

    public TicketSubmission(User user, LocalDate weekStart, String imageKey,
                            String imageType, String imageHash, LocalDateTime submittedAtUtc) {
        this.user = user;
        this.weekStart = weekStart;
        this.imageKey = imageKey;
        this.imageType = imageType;
        this.imageHash = imageHash;
        this.submittedAtUtc = submittedAtUtc;
        this.status = TicketStatus.PENDING;
    }
}