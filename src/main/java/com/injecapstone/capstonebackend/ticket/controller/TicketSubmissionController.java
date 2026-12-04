package com.injecapstone.capstonebackend.ticket.controller;

import com.injecapstone.capstonebackend.ticket.service.TicketSubmissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
@SecurityRequirement(name = "bearerAuth")
public class TicketSubmissionController {

    private final TicketSubmissionService tickets;

    @PostMapping(
            value = "/api/users/me/tickets",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public TicketSubmissionService.SubmissionResponse submit(
            @AuthenticationPrincipal Long userId,
            @RequestPart("image") MultipartFile image
    ) {
        return tickets.submit(userId, image);
    }
}