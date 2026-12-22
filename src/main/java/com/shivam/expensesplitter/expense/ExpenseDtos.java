package com.shivam.expensesplitter.expense;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.shivam.expensesplitter.expense.split.SplitType;
import com.shivam.expensesplitter.user.UserSummary;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ExpenseDtos {

	private ExpenseDtos() {
	}

	public record CreateExpenseRequest(
			@NotBlank @Size(max = 255) String description,
			@NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal amount,
			@NotNull Long paidByUserId,
			@NotNull SplitType splitType,
			@NotEmpty @Size(max = 100) List<@NotNull @Valid Participant> participants) {
	}

	/** value: rupees for EXACT, percent for PERCENTAGE, left out for EQUAL. */
	public record Participant(
			@NotNull Long userId,
			@DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal value) {
	}

	public record ShareResponse(UserSummary user, BigDecimal amount) {
	}

	public record ExpenseResponse(Long id, String description, BigDecimal amount, UserSummary paidBy,
			SplitType splitType, Instant createdAt, List<ShareResponse> shares) {

		static ExpenseResponse from(Expense expense) {
			List<ShareResponse> shares = expense.getShares().stream()
					.map(share -> new ShareResponse(UserSummary.from(share.getUser()), share.getShareAmount()))
					.toList();
			return new ExpenseResponse(expense.getId(), expense.getDescription(), expense.getAmount(),
					UserSummary.from(expense.getPaidBy()), expense.getSplitType(), expense.getCreatedAt(), shares);
		}
	}
}
