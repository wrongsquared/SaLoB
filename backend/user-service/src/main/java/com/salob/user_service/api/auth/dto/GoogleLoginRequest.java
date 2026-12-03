package com.salob.user_service.api.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record GoogleLoginRequest(@NotBlank(message = "Google ID token is required") String idToken) {
}
