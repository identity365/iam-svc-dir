package com.iam.dir.user.dto;

import com.iam.dir.user.model.UserLookup;
import java.util.UUID;

/** Response of GET /internal/v1/users?user_name={email}. One object, not a list: user_name is unique. */
public record UserLookupResponse(UUID userId, UUID tenantId, boolean active) {

	public static UserLookupResponse from(UserLookup lookup) {
		return new UserLookupResponse(lookup.userId(), lookup.tenantId(), lookup.active());
	}

}
