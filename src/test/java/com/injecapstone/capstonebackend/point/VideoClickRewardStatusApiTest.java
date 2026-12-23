package com.injecapstone.capstonebackend.point;

import com.injecapstone.capstonebackend.global.jwt.JwtTokenProvider;
import com.injecapstone.capstonebackend.point.dto.VideoClickRewardStatusResponse;
import com.injecapstone.capstonebackend.point.service.PointService;
import com.injecapstone.capstonebackend.user.domain.User;
import com.injecapstone.capstonebackend.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:video-click-status;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "jwt.secret=video-click-status-integration-test-signing-key",
        "spring.security.oauth2.client.registration.google.client-id=test",
        "spring.security.oauth2.client.registration.google.client-secret=test",
        "spring.security.oauth2.client.registration.kakao.client-id=test",
        "spring.security.oauth2.client.registration.kakao.client-secret=test",
        "app.password-reset.enabled=false"
})
@AutoConfigureMockMvc
class VideoClickRewardStatusApiTest {

    private static final String URL = "/api/users/me/points/video-click/status";
    private static final Instant RESETS_AT = Instant.parse("2026-11-24T15:00:00Z");

    @Autowired private MockMvc mvc;
    @Autowired private UserRepository users;
    @Autowired private JwtTokenProvider tokens;
    @MockitoBean private PointService points;

    @Test
    void requiresAuthentication() throws Exception {
        mvc.perform(get(URL))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(points);
    }

    @Test
    void returnsTheStatusForTheAuthenticatedAccount() throws Exception {
        User claimed = users.saveAndFlush(User.create(
                "claimed@example.test", "test-password-hash", "claimed"
        ));
        User unclaimed = users.saveAndFlush(User.create(
                "unclaimed@example.test", "test-password-hash", "unclaimed"
        ));

        when(points.getVideoClickRewardStatus(eq(claimed.getId()), any(Instant.class)))
                .thenReturn(new VideoClickRewardStatusResponse(true, RESETS_AT));
        when(points.getVideoClickRewardStatus(eq(unclaimed.getId()), any(Instant.class)))
                .thenReturn(new VideoClickRewardStatusResponse(false, RESETS_AT));

        mvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.createAccessToken(claimed)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.claimedToday").value(true))
                .andExpect(jsonPath("$.resetsAt").value(RESETS_AT.toString()));

        mvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, "Bearer " + tokens.createAccessToken(unclaimed)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.claimedToday").value(false))
                .andExpect(jsonPath("$.resetsAt").value(RESETS_AT.toString()));
    }
}