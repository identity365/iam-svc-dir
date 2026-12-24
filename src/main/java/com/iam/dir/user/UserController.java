package com.iam.dir.user;

import com.iam.dir.user.dto.DeactivateResponse;
import com.iam.dir.user.dto.UserLookupResponse;
import com.iam.dir.user.dto.UserProfileResponse;
import jakarta.validation.constraints.NotBlank;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/v1")
public class UserController {

	private final UserService userService;

	public UserController(UserService userService) {
		this.userService = userService;
	}

	@GetMapping("/users")
	public UserLookupResponse lookup(@RequestParam("user_name") @NotBlank String userName) {
		return userService.lookup(userName);
	}

	@GetMapping("/users/{id}")
	public UserProfileResponse get(@PathVariable UUID id) {
		return userService.getProfile(id);
	}

	@PostMapping("/users/{id}/deactivate")
	public DeactivateResponse deactivate(@PathVariable UUID id) {
		return userService.deactivate(id);
	}

}
