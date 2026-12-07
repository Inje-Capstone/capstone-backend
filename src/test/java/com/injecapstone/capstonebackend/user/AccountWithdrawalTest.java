package com.injecapstone.capstonebackend.user;

import com.injecapstone.capstonebackend.auth.passwordreset.domain.PasswordResetToken;
import com.injecapstone.capstonebackend.auth.social.domain.OAuthLoginCode;
import com.injecapstone.capstonebackend.auth.social.domain.SocialAccount;
import com.injecapstone.capstonebackend.auth.social.domain.SocialProvider;
import com.injecapstone.capstonebackend.global.jwt.JwtTokenProvider;
import com.injecapstone.capstonebackend.point.domain.PointTransaction;
import com.injecapstone.capstonebackend.quiz.domain.QuizAttempt;
import com.injecapstone.capstonebackend.quiz.domain.ViewedTerm;
import com.injecapstone.capstonebackend.shop.domain.OwnedShopItem;
import com.injecapstone.capstonebackend.shop.domain.ShopCatalog;
import com.injecapstone.capstonebackend.user.domain.User;
import com.injecapstone.capstonebackend.user.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:account-withdrawal;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "jwt.secret=account-withdrawal-integration-test-signing-key",
        "spring.security.oauth2.client.registration.google.client-id=test",
        "spring.security.oauth2.client.registration.google.client-secret=test",
        "spring.security.oauth2.client.registration.kakao.client-id=test",
        "spring.security.oauth2.client.registration.kakao.client-secret=test",
        "app.password-reset.enabled=false"
})
@AutoConfigureMockMvc
class AccountWithdrawalTest {

    @Autowired private MockMvc mvc;
    @Autowired private UserRepository users;
    @Autowired private JwtTokenProvider tokens;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entityManager;
    @Autowired private TransactionTemplate transactions;

    @Test
    void deletesOnlyTheAuthenticatedAccountAndRejectsItsPreviousToken() throws Exception {
        User withdrawing = users.saveAndFlush(User.createSocial("withdraw@example.test", "withdraw"));
        User remaining = users.saveAndFlush(User.create("remaining@example.test", "hashed-password", "remaining"));
        createRelatedData(withdrawing, "withdraw");
        createRelatedData(remaining, "remaining");

        String withdrawingToken = "Bearer " + tokens.createAccessToken(withdrawing);
        String remainingToken = "Bearer " + tokens.createAccessToken(remaining);
        mvc.perform(delete("/api/users/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/me").header("Authorization", withdrawingToken))
                .andExpect(status().isOk());
        mvc.perform(delete("/api/users/me").header("Authorization", withdrawingToken))
                .andExpect(status().isNoContent());

        assertThat(users.existsById(withdrawing.getId())).isFalse();
        for (String table : List.of("social_accounts", "oauth_login_codes", "password_reset_tokens",
                "quiz_attempts", "viewed_terms", "point_transactions", "shop_owned_items")) {
            assertThat(countForUser(table, withdrawing.getId())).as(table).isZero();
            assertThat(countForUser(table, remaining.getId())).as(table).isEqualTo(1);
        }
        mvc.perform(get("/api/users/me/points").header("Authorization", withdrawingToken))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/users/me").header("Authorization", withdrawingToken))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/me").header("Authorization", remainingToken))
                .andExpect(status().isOk());
    }

    private void createRelatedData(User user, String key) {
        transactions.executeWithoutResult(status -> {
            User owner = entityManager.getReference(User.class, user.getId());
            Instant now = Instant.now();
            entityManager.persist(SocialAccount.create(owner, SocialProvider.GOOGLE, key));
            entityManager.persist(OAuthLoginCode.create(key, owner, false, LocalDateTime.now().plusMinutes(5)));
            entityManager.persist(new PasswordResetToken(user.getId(), key, now, now.plusSeconds(300)));
            entityManager.persist(QuizAttempt.create(owner, 1, 1, true));
            entityManager.persist(
                    ViewedTerm.create(owner, "balk", "G1", LocalDate.now(QuizAttempt.DISPLAY_ZONE))
            );
            entityManager.persist(new PointTransaction(owner, 1, "video-click:test", now));
            entityManager.persist(new OwnedShopItem(owner, ShopCatalog.items().getFirst()));
        });
    }

    private long countForUser(String table, Long userId) {
        return jdbc.queryForObject("select count(*) from " + table + " where user_id = ?", Long.class, userId);
    }
}