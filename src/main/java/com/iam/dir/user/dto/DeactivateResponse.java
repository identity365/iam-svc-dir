package com.iam.dir.user.dto;

import java.util.UUID;

/** Response of POST /internal/v1/users/{id}/deactivate. */
public record DeactivateResponse(UUID userId, boolean active) {
}
