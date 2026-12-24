package com.iam.dir.user.dto;

import com.iam.dir.user.model.UserProfile;
import java.util.UUID;

/** Response of GET /internal/v1/users/{id}. */
public record UserProfileResponse(UUID userId, UUID tenantId, String email, String displayName, boolean active,
		Tenant tenant) {

	public record Tenant(String name, String status) {
	}

	public static UserProfileResponse from(UserProfile profile) {
		return new UserProfileResponse(profile.userId(), profile.tenantId(), profile.email(), profile.displayName(),
				profile.active(), new Tenant(profile.tenantName(), profile.tenantStatus()));
	}

}
