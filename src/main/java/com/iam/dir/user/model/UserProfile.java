package com.iam.dir.user.model;

import java.util.UUID;

/** Row read by UserRepository.findProfile: a user joined with their tenant. */
public record UserProfile(UUID userId, UUID tenantId, String email, String displayName, boolean active,
		String tenantName, String tenantStatus) {
}
