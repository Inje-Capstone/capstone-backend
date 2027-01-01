package com.injecapstone.capstonebackend.ticket.service;

import com.injecapstone.capstonebackend.global.error.BusinessException;
import com.injecapstone.capstonebackend.global.error.ErrorCode;
import com.injecapstone.capstonebackend.global.error.ErrorResponse;
import com.injecapstone.capstonebackend.global.jwt.JwtTokenProvider;
import com.injecapstone.capstonebackend.point.dto.PointHistoryResponse;
import com.injecapstone.capstonebackend.point.service.PointService;
import com.injecapstone.capstonebackend.ticket.domain.TicketStatus;
import com.injecapstone.capstonebackend.ticket.repository.TicketImageDeletionRepository;
import com.injecapstone.capstonebackend.ticket.repository.TicketSubmissionRepository;
import com.injecapstone.capstonebackend.user.domain.User;
import com.injecapstone.capstonebackend.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import com.injecapstone.capstonebackend.ticket.domain.TicketSubmission;
import java.time.LocalDate;
import java.util.stream.IntStream;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.client.RestClient;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "management.server.port=0",
        "spring.servlet.multipart.max-file-size=1KB",
        "spring.datasource.url=jdbc:h2:mem:ticket-upload;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "jwt.secret=ticket-upload-integration-test-signing-key",
        "spring.security.oauth2.client.registration.google.client-id=test",
        "spring.security.oauth2.client.registration.google.client-secret=test",
        "spring.security.oauth2.client.registration.kakao.client-id=test",
        "spring.security.oauth2.client.registration.kakao.client-secret=test",
        "app.password-reset.enabled=false"
})
@AutoConfigureMockMvc
class TicketSubmissionTest {

    private static final String URL = "/api/users/me/tickets";

    @LocalServerPort private int port;
    @Autowired private MockMvc mvc;
    @Autowired private UserRepository users;
    @Autowired private JwtTokenProvider tokens;
    @Autowired private TicketSubmissionRepository submissions;
    @Autowired private TicketImageDeletionRepository deletions;
    @Autowired private TicketImageCleanup cleanup;
    @Autowired private TicketSubmissionService ticketService;
    @Autowired private PointService points;
    @MockitoBean private TicketImageStorage storage;

    @Test
    void storesTheTicketAndReusesTheSubmissionForTheSameImage() throws Exception {
        User user = createUser("ticket-upload");
        MockMultipartFile image = png();

        upload(user, image)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"));

        var saved = submissions.findByUser_IdOrderByIdDesc(user.getId(), PageRequest.of(0, 10))
                .getContent().getFirst();

        upload(user, image)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(saved.getId().intValue()));

        assertThat(saved.getStatus()).isEqualTo(TicketStatus.PENDING);
        assertThat(submissions.findByUser_IdOrderByIdDesc(user.getId(), PageRequest.of(0, 10))
                .getContent()).hasSize(1);
        verify(storage).put(eq(saved.getImageKey()), eq("image/png"), any(byte[].class));
    }

    @Test
    void onlyTheOwnerCanReadASubmission() throws Exception {
        User owner = createUser("ticket-read-owner");
        User other = createUser("ticket-read-other");
        upload(owner, png()).andExpect(status().isOk());
        Long ticketId = submissions.findByUser_IdOrderByIdDesc(owner.getId(), PageRequest.of(0, 1))
                .getContent().getFirst().getId();
        String ownerToken = "Bearer " + tokens.createAccessToken(owner);
        String otherToken = "Bearer " + tokens.createAccessToken(other);

        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
        mvc.perform(get(URL).header("Authorization", ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(ticketId.intValue()));
        mvc.perform(get(URL + "/{id}", ticketId).header("Authorization", ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.imageKey").doesNotExist());
        mvc.perform(get(URL).header("Authorization", otherToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        mvc.perform(get(URL + "/{id}", ticketId).header("Authorization", otherToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void includesTheSubmissionTimeInUtcInTheListAndDetail() throws Exception {
        User user = createUser("ticket-submitted-at");
        TicketSubmission ticket = submissions.saveAndFlush(new TicketSubmission(
                user, LocalDate.of(2026, 12, 28), "tickets/submitted-at", "image/png",
                "submitted-at-hash", LocalDateTime.parse("2026-12-30T08:15:30")
        ));
        String token = "Bearer " + tokens.createAccessToken(user);

        mvc.perform(get(URL).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].submittedAt").value("2026-12-30T08:15:30Z"));
        mvc.perform(get(URL + "/{id}", ticket.getId()).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.submittedAt").value("2026-12-30T08:15:30Z"));
    }

    @Test
    void readsTheOwnersTicketSubmissionsOnePageAtATime() throws Exception {
        User owner = createUser("ticket-page-owner");
        User other = createUser("ticket-page-other");
        LocalDate weekStart = LocalDate.of(2026, 12, 28);
        LocalDateTime submittedAt = weekStart.atStartOfDay();
        var saved = submissions.saveAllAndFlush(IntStream.rangeClosed(1, 21)
                .mapToObj(index -> new TicketSubmission(
                        owner, weekStart, "tickets/paged-" + index, "image/png", "hash-" + index, submittedAt
                ))
                .toList());
        submissions.saveAndFlush(new TicketSubmission(
                other, weekStart, "tickets/paged-other", "image/png", "hash-other", submittedAt
        ));
        String token = "Bearer " + tokens.createAccessToken(owner);

        mvc.perform(get(URL).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(20))
                .andExpect(jsonPath("$[0].id").value(saved.getLast().getId().intValue()));
        mvc.perform(get(URL).param("page", "1").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(saved.getFirst().getId().intValue()));
        mvc.perform(get(URL).param("page", "2").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        mvc.perform(get(URL).param("page", "1").param("size", "2").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(saved.get(18).getId().intValue()))
                .andExpect(jsonPath("$[1].id").value(saved.get(17).getId().intValue()));
    }

    @Test
    void rejectsTicketPagesWithInvalidParameters() throws Exception {
        User user = createUser("ticket-invalid-page");
        String token = "Bearer " + tokens.createAccessToken(user);

        for (String page : new String[]{"-1", String.valueOf(Integer.MAX_VALUE)}) {
            mvc.perform(get(URL).param("page", page).header("Authorization", token))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_INPUT.name()));
        }
        for (String size : new String[]{"0", "101"}) {
            mvc.perform(get(URL).param("size", size).header("Authorization", token))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_INPUT.name()));
        }
    }

    @Test
    void rejectsUnauthenticatedRequestsAndInvalidImages() throws Exception {
        mvc.perform(multipart(URL).file(png())).andExpect(status().isUnauthorized());

        User user = createUser("ticket-invalid");
        var fake = new MockMultipartFile(
                "image", "fake.png", "image/png", new byte[]{1, 2, 3}
        );

        upload(user, fake)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TICKET_IMAGE_INVALID"));
        verify(storage, never()).put(anyString(), anyString(), any(byte[].class));
    }

    @Test
    void rejectsMultipartRequestsWithoutTheImagePart() throws Exception {
        User user = createUser("ticket-missing-image");

        mvc.perform(multipart(URL).header("Authorization", "Bearer " + tokens.createAccessToken(user)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.INVALID_INPUT.name()))
                .andExpect(jsonPath("$.message").value(ErrorCode.INVALID_INPUT.getMessage()));

        verify(storage, never()).put(anyString(), anyString(), any(byte[].class));
    }

    @Test
    void returnsTheTicketErrorWhenTheServerRejectsAnOversizedImage() {
        User user = createUser("ticket-oversized-image");
        MultipartBodyBuilder body = new MultipartBodyBuilder();
        body.part("image", new byte[1025], MediaType.IMAGE_PNG)
                .filename("large.png");

        ErrorResponse error = RestClient.create("http://127.0.0.1:" + port).post()
                .uri(URL)
                .headers(headers -> headers.setBearerAuth(tokens.createAccessToken(user)))
                .contentType(MediaType.MULTIPART_FORM_DATA)
                .body(body.build())
                .exchange((request, response) -> {
                    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONTENT_TOO_LARGE);
                    return response.bodyTo(ErrorResponse.class);
                });

        ErrorCode expected = ErrorCode.TICKET_IMAGE_TOO_LARGE;
        assertThat(error).isEqualTo(new ErrorResponse(expected.name(), expected.getMessage()));
        verify(storage, never()).put(anyString(), anyString(), any(byte[].class));
    }

    @Test
    void rollsBackTheSubmissionWhenStorageFails() throws Exception {
        User user = createUser("ticket-storage-failure");
        doThrow(new BusinessException(ErrorCode.TICKET_STORAGE_UNAVAILABLE))
                .when(storage).put(anyString(), anyString(), any(byte[].class));

        upload(user, png())
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("TICKET_STORAGE_UNAVAILABLE"));

        assertThat(submissions.findByUser_IdOrderByIdDesc(user.getId(), PageRequest.of(0, 10))
                .getContent()).isEmpty();
        verify(storage).deleteAfterRollback(anyString());
    }

    @Test
    void queuesTicketImageOnWithdrawalAndRetriesFailedDeletion() throws Exception {
        User user = createUser("ticket-withdrawal");
        upload(user, png()).andExpect(status().isOk());

        var ticket = submissions.findByUser_IdOrderByIdDesc(user.getId(), PageRequest.of(0, 1))
                .getContent().getFirst();
        String imageKey = ticket.getImageKey();

        mvc.perform(delete("/api/users/me")
                        .header("Authorization", "Bearer " + tokens.createAccessToken(user)))
                .andExpect(status().isNoContent());

        assertThat(users.existsById(user.getId())).isFalse();
        assertThat(submissions.findById(ticket.getId())).isEmpty();
        assertThat(deletions.findById(imageKey)).isPresent();

        // 테스트에서 직접 호출한 삭제 작업만 실행해요.
        Thread testThread = Thread.currentThread();
        when(storage.isAvailable()).thenAnswer(call -> Thread.currentThread() == testThread);
        doThrow(new IllegalStateException("Temporary S3 failure"))
                .doNothing()
                .when(storage).delete(imageKey);

        cleanup.deleteQueuedImages();

        var queued = deletions.findById(imageKey).orElseThrow();
        assertThat(queued.getNextAttemptAtUtc()).isAfter(LocalDateTime.now(ZoneOffset.UTC));

        cleanup.deleteQueuedImages();
        verify(storage).delete(imageKey);

        deletions.defer(imageKey, LocalDateTime.now(ZoneOffset.UTC).minusSeconds(1));
        cleanup.deleteQueuedImages();

        verify(storage, times(2)).delete(imageKey);
        assertThat(deletions.findById(imageKey)).isEmpty();
    }

    @Test
    void awardsOnlyTheConfiguredDemoAccountOnceForTwoDistinctUploads() throws Exception {
        User demo = createUser("ticket-demo-account");
        User regular = createUser("ticket-regular-account");
        ReflectionTestUtils.setField(ticketService, "demoRewardUserId", demo.getId().longValue());

        try {
            upload(demo, png(1)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("PENDING"))
                    .andExpect(jsonPath("$.awardedPoints").value(0));
            upload(demo, png(1)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.awardedPoints").value(0));
            upload(demo, png(2)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.awardedPoints").value(40));
            upload(demo, png(3)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.awardedPoints").value(0));

            upload(regular, png(4)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.awardedPoints").value(0));
            upload(regular, png(5)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.awardedPoints").value(0));

            assertThat(points.getBalance(demo.getId())).isEqualTo(40);
            assertThat(points.getBalance(regular.getId())).isZero();
            assertThat(points.getHistory(demo.getId(), 0, 10).items()).singleElement()
                    .satisfies(item -> assertThat(item.type()).isEqualTo(PointHistoryResponse.Type.WEEKLY_TICKET));
        } finally {
            ReflectionTestUtils.setField(ticketService, "demoRewardUserId", 0L);
        }
    }

    @Test
    void failedSecondUploadDoesNotTriggerDemoReward() throws Exception {
        User demo = createUser("ticket-demo-storage-failure");
        ReflectionTestUtils.setField(ticketService, "demoRewardUserId", demo.getId().longValue());

        try {
            upload(demo, png(6)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.awardedPoints").value(0));
            doThrow(new BusinessException(ErrorCode.TICKET_STORAGE_UNAVAILABLE))
                    .when(storage).put(anyString(), anyString(), any(byte[].class));

            upload(demo, png(7)).andExpect(status().isServiceUnavailable());

            assertThat(points.getBalance(demo.getId())).isZero();
            assertThat(submissions.findByUser_IdOrderByIdDesc(demo.getId(), PageRequest.of(0, 10))
                    .getContent()).hasSize(1);
        } finally {
            ReflectionTestUtils.setField(ticketService, "demoRewardUserId", 0L);
        }
    }

    private ResultActions upload(User user, MockMultipartFile image) throws Exception {
        return mvc.perform(multipart(URL).file(image)
                .header("Authorization", "Bearer " + tokens.createAccessToken(user)));
    }

    private User createUser(String nickname) {
        return users.saveAndFlush(User.create(
                nickname + "@example.test", "hashed-password", nickname
        ));
    }

    private static MockMultipartFile png() throws Exception {
        return png(0);
    }

    private static MockMultipartFile png(int pixel) throws Exception {
        var output = new ByteArrayOutputStream();
        var image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, pixel);
        ImageIO.write(image, "png", output);
        return new MockMultipartFile("image", "ticket.png", "image/png", output.toByteArray());
    }
}