package com.shivam.expensesplitter.user;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class LoginAttemptLimiterTests {

	private Instant now = Instant.parse("2026-01-01T00:00:00Z");

	private final LoginAttemptLimiter limiter = new LoginAttemptLimiter(new Clock() {
		@Override
		public Instant instant() {
			return now;
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}
	});

	@Test
	void blocksAfterTheLimitUntilTheWindowEnds() {
		useAllAttempts("a");
		assertThat(limiter.tryAttempt("a")).isFalse();
		assertThat(limiter.tryAttempt("b")).isTrue();

		now = now.plus(LoginAttemptLimiter.WINDOW);
		assertThat(limiter.tryAttempt("a")).isTrue();
	}

	@Test
	void aSuccessfulLoginClearsTheCount() {
		useAllAttempts("a");
		limiter.reset("a");
		assertThat(limiter.tryAttempt("a")).isTrue();
	}

	private void useAllAttempts(String key) {
		for (int i = 0; i < LoginAttemptLimiter.MAX_FAILURES; i++) {
			assertThat(limiter.tryAttempt(key)).isTrue();
		}
	}
}
