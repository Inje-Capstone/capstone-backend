package com.injecapstone.capstonebackend.user.dto;

import com.injecapstone.capstonebackend.auth.dto.NewPassword;
import jakarta.validation.constraints.NotBlank;

public record PasswordChangeRequest(
        @NotBlank String currentPassword,
        @NewPassword String newPassword
) {
    @Override
    public String toString() {
        return "PasswordChangeRequest[redacted]";
    }
}
