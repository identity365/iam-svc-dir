package com.iam.dir.user.model;

import java.util.UUID;

/** Row read by UserRepository.findByUserName. */
public record UserLookup(UUID userId, UUID tenantId, boolean active) {
}
