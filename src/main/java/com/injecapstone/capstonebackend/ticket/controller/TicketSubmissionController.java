package com.injecapstone.capstonebackend.ticket.controller;

import com.injecapstone.capstonebackend.ticket.service.TicketSubmissionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/users/me/tickets")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class TicketSubmissionController {

    private final TicketSubmissionService tickets;

    @GetMapping
    @Operation(
            summary = "내 티켓 제출 내역 조회",
            description = "본인의 제출 내역을 최신순으로 조회합니다. page는 0부터 시작하며 size는 1~100건(기본 20건)입니다."
    )
    public List<TicketSubmissionService.TicketStatusResponse> getRecentSubmissions(
            @AuthenticationPrincipal Long userId,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size
    ) {
        return tickets.recentSubmissions(userId, page, size);
    }

    @GetMapping("/{submissionId}")
    public TicketSubmissionService.TicketStatusResponse getSubmission(
            @AuthenticationPrincipal Long userId,
            @PathVariable Long submissionId
    ) {
        return tickets.getSubmission(userId, submissionId);
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public TicketSubmissionService.SubmissionResponse submit(
            @AuthenticationPrincipal Long userId,
            @RequestPart("image") MultipartFile image
    ) {
        return tickets.submit(userId, image);
    }
}