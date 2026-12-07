package com.injecapstone.capstonebackend.ticket.controller;

import com.injecapstone.capstonebackend.ticket.service.TicketSubmissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/users/me/tickets")
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class TicketSubmissionController {

    private final TicketSubmissionService tickets;

    @GetMapping
    public List<TicketSubmissionService.TicketStatusResponse> getRecentSubmissions(
            @AuthenticationPrincipal Long userId
    ) {
        return tickets.recentSubmissions(userId);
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