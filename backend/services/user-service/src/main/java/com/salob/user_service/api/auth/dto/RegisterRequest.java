package com.salob.user_service.api.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
		@NotBlank(message = "Email is required") @Email(message = "Email must be valid") String email,
		@NotBlank(message = "Username is required") @Size(min = 3, max = 32, message = "Username must be 3-32 characters") String username,
		@NotBlank(message = "Password is required") @Size(min = 6, max = 128, message = "Password must be 6-128 characters") String password) {
}
