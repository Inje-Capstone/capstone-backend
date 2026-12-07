package com.injecapstone.capstonebackend.user.service;

import com.injecapstone.capstonebackend.global.error.BusinessException;
import com.injecapstone.capstonebackend.global.error.ErrorCode;
import com.injecapstone.capstonebackend.ticket.service.TicketImageCleanup;
import com.injecapstone.capstonebackend.user.domain.User;
import com.injecapstone.capstonebackend.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AccountWithdrawalService {

    private final UserRepository userRepository;
    private final EntityManager entityManager;
    private final TicketImageCleanup ticketImageCleanup;

    @Transactional
    public void withdraw(Long userId) {
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        delete("delete from OAuthLoginCode e where e.user.id = :userId", userId);
        delete("delete from SocialAccount e where e.user.id = :userId", userId);
        delete("delete from PasswordResetToken e where e.userId = :userId", userId);
        delete("delete from QuizAttempt e where e.user.id = :userId", userId);
        delete("delete from ViewedTerm e where e.user.id = :userId", userId);
        delete("delete from PointTransaction e where e.user.id = :userId", userId);
        delete("delete from OwnedShopItem e where e.user.id = :userId", userId);
        ticketImageCleanup.removeAccountSubmissions(userId);
        userRepository.delete(user);
    }

    private void delete(String query, Long userId) {
        entityManager.createQuery(query)
                .setParameter("userId", userId)
                .executeUpdate();
    }
}