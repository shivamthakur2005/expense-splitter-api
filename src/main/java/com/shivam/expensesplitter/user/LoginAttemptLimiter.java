package com.shivam.expensesplitter.user;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Component;

/**
 * Slows down password guessing: after too many failed logins, more attempts are refused for a while.
 *
 * <p>Counts are kept in memory, so they reset on restart and are not shared between servers. Running more than
 * one server would need a shared store such as Redis.
 */
@Component
public class LoginAttemptLimiter {

	static final int MAX_FAILURES = 5;
	static final Duration WINDOW = Duration.ofMinutes(15);
	/** Stops an attacker from filling the memory with made-up keys. */
	static final int MAX_KEYS = 10_000;

	private record Attempts(int count, Instant windowEnds) {
	}

	private final Clock clock;

	/** Drops the oldest key once the map is full. */
	private final Map<String, Attempts> attemptsByKey = new LinkedHashMap<>() {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, Attempts> eldest) {
			return size() > MAX_KEYS;
		}
	};

	public LoginAttemptLimiter() {
		this(Clock.systemUTC());
	}

	LoginAttemptLimiter(Clock clock) {
		this.clock = clock;
	}

	/**
	 * Counts an attempt before the password is checked, so parallel guesses cannot slip past the limit.
	 *
	 * @return false if the limit is already reached
	 */
	public synchronized boolean tryAttempt(String key) {
		Instant now = clock.instant();
		Attempts attempts = attemptsByKey.get(key);
		if (attempts == null || !now.isBefore(attempts.windowEnds())) {
			attemptsByKey.remove(key);
			attemptsByKey.put(key, new Attempts(1, now.plus(WINDOW)));
			return true;
		}
		if (attempts.count() >= MAX_FAILURES) {
			return false;
		}
		attemptsByKey.put(key, new Attempts(attempts.count() + 1, attempts.windowEnds()));
		return true;
	}

	/** A correct password clears the count. */
	public synchronized void reset(String key) {
		attemptsByKey.remove(key);
	}
}
