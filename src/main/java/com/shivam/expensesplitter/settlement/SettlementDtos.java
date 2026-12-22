package com.shivam.expensesplitter.settlement;

import java.math.BigDecimal;
import java.time.Instant;

import com.shivam.expensesplitter.user.UserSummary;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

public final class SettlementDtos {

	private SettlementDtos() {
	}

	/** net is positive if the user should get money back, negative if they owe money. */
	public record BalanceResponse(UserSummary user, BigDecimal net) {
	}

	public record SuggestedPayment(UserSummary from, UserSummary to, BigDecimal amount) {
	}

	public record CreateSettlementRequest(
			@NotNull Long fromUserId,
			@NotNull Long toUserId,
			@NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal amount) {
	}

	public record SettlementResponse(Long id, UserSummary from, UserSummary to, BigDecimal amount, Instant createdAt) {
	}
}
