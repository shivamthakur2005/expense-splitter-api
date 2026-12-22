package com.shivam.expensesplitter.user;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

import com.shivam.expensesplitter.common.ApiException;
import com.shivam.expensesplitter.config.JwtProperties;
import com.shivam.expensesplitter.user.AuthDtos.LoginRequest;
import com.shivam.expensesplitter.user.AuthDtos.RegisterRequest;
import com.shivam.expensesplitter.user.AuthDtos.TokenResponse;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

	private static final int BCRYPT_MAX_BYTES = 72;

	private final UserRepository users;
	private final PasswordEncoder passwordEncoder;
	private final JwtEncoder jwtEncoder;
	private final JwtProperties jwtProperties;
	private final LoginAttemptLimiter loginLimiter;
	private final String dummyHash;

	public AuthService(UserRepository users, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder,
			JwtProperties jwtProperties, LoginAttemptLimiter loginLimiter) {
		this.users = users;
		this.passwordEncoder = passwordEncoder;
		this.jwtEncoder = jwtEncoder;
		this.jwtProperties = jwtProperties;
		this.loginLimiter = loginLimiter;
		this.dummyHash = passwordEncoder.encode("no-such-user");
	}

	public UserSummary register(RegisterRequest request) {
		if (request.password().getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
			throw ApiException.badRequest("Password is too long");
		}
		String email = normalise(request.email());
		if (users.existsByEmail(email)) {
			throw ApiException.conflict("Email is already registered");
		}
		User user = new User(request.name().trim(), email, passwordEncoder.encode(request.password()));
		return UserSummary.from(users.save(user));
	}

	public TokenResponse login(LoginRequest request, String clientAddress) {
		String email = normalise(request.email());
		// Per email and address, so an attacker cannot lock the real user out from somewhere else.
		String limiterKey = clientAddress + "|" + email;
		if (!loginLimiter.tryAttempt(limiterKey)) {
			throw ApiException.tooManyRequests("Too many failed logins. Try again in 15 minutes");
		}
		Optional<User> user = users.findByEmail(email);
		// Always check a hash, so response time does not reveal which emails are registered.
		boolean matches = passwordEncoder.matches(request.password(), user.map(User::getPasswordHash).orElse(dummyHash));
		if (user.isEmpty() || !matches) {
			throw ApiException.unauthorized("Email or password is incorrect");
		}
		loginLimiter.reset(limiterKey);
		return createToken(user.get());
	}

	private TokenResponse createToken(User user) {
		Instant now = Instant.now();
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.subject(user.getId().toString())
				.issuedAt(now)
				.expiresAt(now.plus(jwtProperties.ttl()))
				.build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
		String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
		return new TokenResponse(token, "Bearer", jwtProperties.ttl().toSeconds(), UserSummary.from(user));
	}

	public static String normalise(String email) {
		return email.trim().toLowerCase(Locale.ROOT);
	}
}
