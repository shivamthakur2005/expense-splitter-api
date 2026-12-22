package com.shivam.expensesplitter.settlement;

import java.math.BigDecimal;
import java.time.Instant;

import com.shivam.expensesplitter.user.UserSummary;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

public final class SettlementDtos {

	private SettlementDtos() {
	}

	/** net is positive if the user should get money back, negative if they owe money. */
	public record BalanceResponse(UserSummary user, @Schema(example = "2250.00") BigDecimal net) {
	}

	public record SuggestedPayment(UserSummary from, UserSummary to,
			@Schema(example = "2250.00") BigDecimal amount) {
	}

	public record CreateSettlementRequest(
			@Schema(example = "2") @NotNull Long fromUserId,
			@Schema(example = "1") @NotNull Long toUserId,
			@Schema(example = "2250.00") @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal amount) {
	}

	public record SettlementResponse(@Schema(example = "1") Long id, UserSummary from, UserSummary to,
			@Schema(example = "2250.00") BigDecimal amount, Instant createdAt) {

		static SettlementResponse from(Settlement settlement) {
			return new SettlementResponse(settlement.getId(), UserSummary.from(settlement.getFromUser()),
					UserSummary.from(settlement.getToUser()), settlement.getAmount(), settlement.getCreatedAt());
		}
	}
}
