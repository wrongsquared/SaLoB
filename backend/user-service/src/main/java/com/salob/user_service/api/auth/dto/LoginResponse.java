package com.salob.user_service.api.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record LoginResponse(@Schema(requiredMode = Schema.RequiredMode.REQUIRED) String jwt) {
}
