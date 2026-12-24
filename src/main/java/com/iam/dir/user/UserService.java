package com.iam.dir.user;

import com.iam.dir.common.NotFoundException;
import com.iam.dir.user.dto.DeactivateResponse;
import com.iam.dir.user.dto.UserLookupResponse;
import com.iam.dir.user.dto.UserProfileResponse;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * User reads and status changes. Owns transaction boundaries and the "user not found" rule, and maps the
 * repository's model classes to the API's response classes.
 */
@Service
public class UserService {

	private final UserRepository users;

	public UserService(UserRepository users) {
		this.users = users;
	}

	@Transactional(readOnly = true)
	public UserLookupResponse lookup(String userName) {
		return users.findByUserName(userName.trim())
			.map(UserLookupResponse::from)
			.orElseThrow(UserService::notFound);
	}

	@Transactional(readOnly = true)
	public UserProfileResponse getProfile(UUID id) {
		return users.findProfile(id).map(UserProfileResponse::from).orElseThrow(UserService::notFound);
	}

	/** Sets the user's status to deactivated. Repeating the call is harmless. */
	@Transactional
	public DeactivateResponse deactivate(UUID id) {
		if (!users.deactivate(id)) {
			throw notFound();
		}
		return new DeactivateResponse(id, false);
	}

	private static NotFoundException notFound() {
		return new NotFoundException("user not found");
	}

}
