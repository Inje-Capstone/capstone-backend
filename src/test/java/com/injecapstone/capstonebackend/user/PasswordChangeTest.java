package com.injecapstone.capstonebackend.user;

import com.injecapstone.capstonebackend.auth.passwordreset.controller.PasswordResetRequestController.ResetPasswordRequest;
import com.injecapstone.capstonebackend.auth.passwordreset.domain.PasswordResetToken;
import com.injecapstone.capstonebackend.auth.passwordreset.repository.PasswordResetTokenRepository;
import com.injecapstone.capstonebackend.global.jwt.JwtTokenProvider;
import com.injecapstone.capstonebackend.user.domain.User;
import com.injecapstone.capstonebackend.user.repository.UserRepository;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:password-change;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "jwt.secret=password-change-integration-test-signing-key",
        "spring.security.oauth2.client.registration.google.client-id=test",
        "spring.security.oauth2.client.registration.google.client-secret=test",
        "spring.security.oauth2.client.registration.kakao.client-id=test",
        "spring.security.oauth2.client.registration.kakao.client-secret=test",
        "app.password-reset.enabled=false"
})
@AutoConfigureMockMvc
class PasswordChangeTest {

    @Autowired private MockMvc mvc;
    @Autowired private UserRepository users;
    @Autowired private PasswordResetTokenRepository resetTokens;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JwtTokenProvider tokens;
    @Autowired private Validator validator;

    @Test
    void verifiesCurrentPasswordAndInvalidatesExistingResetToken() throws Exception {
        User user = users.saveAndFlush(User.create(
                "password-change@example.test", encoder.encode("OldPass1"), "password-owner"
        ));
        Instant now = Instant.now();
        resetTokens.saveAndFlush(new PasswordResetToken(user.getId(), "reset-hash", now, now.plusSeconds(300)));
        String token = "Bearer " + tokens.createAccessToken(user);

        mvc.perform(patch("/api/users/me/password").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"OldPass1","newPassword":"NewPass2"}
                                """))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/users/me/password").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"incorrect","newPassword":"NewPass2"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INCORRECT_CURRENT_PASSWORD"));
        mvc.perform(patch("/api/users/me/password").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"OldPass1","newPassword":"NoDigits"}
                                """))
                .andExpect(status().isBadRequest());
        assertThat(resetTokens.existsById(user.getId())).isTrue();

        mvc.perform(patch("/api/users/me/password").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"currentPassword":"OldPass1","newPassword":"NewPass2"}
                                """))
                .andExpect(status().isNoContent());
        String hash = users.findById(user.getId()).orElseThrow().getPassword();
        assertThat(encoder.matches("NewPass2", hash)).isTrue();
        assertThat(encoder.matches("OldPass1", hash)).isFalse();
        assertThat(resetTokens.existsById(user.getId())).isFalse();
    }

    @Test
    void passwordResetUsesTheSameNewPasswordRule() {
        String token = "a".repeat(43);
        assertThat(validator.validate(new ResetPasswordRequest(token, "NewPass2"))).isEmpty();
        assertThat(validator.validate(new ResetPasswordRequest(token, "NoDigits")))
                .anyMatch(violation -> violation.getPropertyPath().toString().equals("newPassword"));
    }

    @Test
    void signupAlsoRejectsPasswordsWithoutDigits() throws Exception {
        mvc.perform(post("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"signup-rule@example.test","nickname":"signup-rule","password":"NoDigits"}
                                """))
                .andExpect(status().isBadRequest());
        assertThat(users.existsByEmail("signup-rule@example.test")).isFalse();
    }
}
