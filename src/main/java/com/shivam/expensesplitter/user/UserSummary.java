package com.shivam.expensesplitter.user;

import io.swagger.v3.oas.annotations.media.Schema;

/** The only user details other group members can see. */
public record UserSummary(@Schema(example = "1") Long id, @Schema(example = "Asha Verma") String name) {

	public static UserSummary from(User user) {
		return new UserSummary(user.getId(), user.getName());
	}
}
