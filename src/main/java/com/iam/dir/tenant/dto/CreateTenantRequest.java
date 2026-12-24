package com.iam.dir.tenant.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body of POST /internal/v1/tenants: {"name": "...", "admin": {"email": "...", "name": "..."}}. */
public record CreateTenantRequest(@NotBlank @Size(max = 200) String name, @NotNull @Valid Admin admin) {

	public record Admin(@NotBlank @Email @Size(max = 320) String email, @Size(max = 200) String name) {
	}

}
