package com.shivam.expensesplitter.common;

import org.springframework.security.oauth2.jwt.Jwt;

public final class CurrentUser {

	private CurrentUser() {
	}

	/** The token's subject is the user's id. The signature was already checked by Spring Security. */
	public static long id(Jwt jwt) {
		return Long.parseLong(jwt.getSubject());
	}
}
