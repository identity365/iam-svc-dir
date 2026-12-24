package com.iam.dir.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Bound from IDP_TO_DIRECTORY_KEY. The app refuses to start without a key of reasonable length. */
@Validated
@ConfigurationProperties(prefix = "iam.dir")
public record ServiceKeyProperties(
		@NotBlank(message = "IDP_TO_DIRECTORY_KEY must be set; generate one with: openssl rand -base64 32")
		@Size(min = 32, message = "IDP_TO_DIRECTORY_KEY must be at least 32 characters; generate one with: openssl rand -base64 32")
		String serviceKey) {
}
