package com.iam.dir.tenant;

import com.iam.dir.common.UuidV7;
import com.iam.dir.tenant.dto.CreateTenantRequest;
import com.iam.dir.tenant.dto.CreateTenantResponse;
import com.iam.dir.user.UserRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TenantService {

	private final TenantRepository tenants;

	private final UserRepository users;

	public TenantService(TenantRepository tenants, UserRepository users) {
		this.tenants = tenants;
		this.users = users;
	}

	/**
	 * Creates the tenant and its first user in one transaction. If the email is taken, the unique violation
	 * on users.user_name rolls back the tenant insert too, so a tenant never exists without its first user.
	 */
	@Transactional
	public CreateTenantResponse create(CreateTenantRequest request) {
		UUID tenantId = UuidV7.generate();
		UUID userId = UuidV7.generate();
		String displayName = request.admin().name() == null ? null : request.admin().name().strip();
		tenants.insert(tenantId, request.name().strip());
		users.insert(userId, tenantId, request.admin().email().strip(), displayName);
		return new CreateTenantResponse(tenantId, userId);
	}

}
