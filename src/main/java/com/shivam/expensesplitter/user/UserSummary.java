package com.shivam.expensesplitter.user;

/** The only user details other group members can see. */
public record UserSummary(Long id, String name) {

	public static UserSummary from(User user) {
		return new UserSummary(user.getId(), user.getName());
	}
}
