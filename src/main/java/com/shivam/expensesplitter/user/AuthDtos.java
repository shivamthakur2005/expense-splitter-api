package com.shivam.expensesplitter.user;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

	private AuthDtos() {
	}

	public record RegisterRequest(
			@Schema(example = "Asha Verma") @NotBlank @Size(max = 100) String name,
			@Schema(example = "asha@example.com") @NotBlank @Email @Size(max = 255) String email,
			@Schema(example = "choose-a-password") @NotBlank @Size(min = 8, max = 72) String password) {
	}

	public record LoginRequest(
			@Schema(example = "asha@example.com") @NotBlank @Size(max = 255) String email,
			@Schema(example = "choose-a-password") @NotBlank @Size(max = 72) String password) {
	}

	public record TokenResponse(@Schema(example = "eyJhbGciOiJIUzI1NiJ9...") String accessToken,
			@Schema(example = "Bearer") String tokenType, @Schema(example = "7200") long expiresInSeconds,
			UserSummary user) {
	}
}
