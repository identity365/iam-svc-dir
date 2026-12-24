package com.iam.dir.tenant.dto;

import java.util.UUID;

public record CreateTenantResponse(UUID tenantId, UUID userId) {
}
