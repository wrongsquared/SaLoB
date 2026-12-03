package com.salob.ai_service.api.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ChatMessageDto(
		@NotBlank @Pattern(regexp = "^(user|assistant)$", flags = Pattern.Flag.CASE_INSENSITIVE) String role,

		@NotBlank @Size(min = 1, max = 4_000) String content) {
}
