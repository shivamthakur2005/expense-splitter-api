package com.shivam.expensesplitter.expense.split;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.shivam.expensesplitter.common.ApiException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class SplitCalculatorTests {

	private final SplitCalculator calculator =
			new SplitCalculator(List.of(new EqualSplit(), new ExactSplit(), new PercentageSplit()));

	@Test
	void equalSplitGivesLeftoverPaiseToTheFirstParticipants() {
		assertThat(split(SplitType.EQUAL, "100.00", null, null, null)).containsExactly("33.34", "33.33", "33.33");
		assertThat(split(SplitType.EQUAL, "0.01", null, null)).containsExactly("0.01", "0.00");
	}

	@Test
	void equalSplitRejectsValues() {
		assertRejected(SplitType.EQUAL, "100.00", "50", "50");
	}

	@Test
	void exactSplitKeepsTheGivenAmounts() {
		assertThat(split(SplitType.EXACT, "100.00", "70", "30.00")).containsExactly("70.00", "30.00");
	}

	@Test
	void exactSplitMustMatchTheTotal() {
		assertRejected(SplitType.EXACT, "100.00", "70", "29.99");
		assertRejected(SplitType.EXACT, "100.00", "100", null);
	}

	@Test
	void percentageSplitGivesLeftoverPaiseToTheLargestRemainder() {
		// Exact shares are 3.333, 3.333 and 3.334, so the third participant gets the leftover paisa.
		assertThat(split(SplitType.PERCENTAGE, "10.00", "33.33", "33.33", "33.34"))
				.containsExactly("3.33", "3.33", "3.34");
		assertThat(split(SplitType.PERCENTAGE, "200.00", "50", "25", "25")).containsExactly("100.00", "50.00", "50.00");
	}

	@Test
	void percentagesMustAddUpToOneHundred() {
		assertRejected(SplitType.PERCENTAGE, "100.00", "50", "49.99");
		assertRejected(SplitType.PERCENTAGE, "100.00", "60", "60");
		assertRejected(SplitType.PERCENTAGE, "100.00", "100", null);
	}

	/** The rule that matters most: no paisa is ever lost or created. */
	@ParameterizedTest
	@EnumSource(names = { "EQUAL", "PERCENTAGE" })
	void sharesAlwaysAddUpToTheExpense(SplitType type) {
		Random random = new Random(42);
		for (int round = 0; round < 2_000; round++) {
			BigDecimal amount = BigDecimal.valueOf(1 + random.nextInt(10_000_000), 2);
			int people = 1 + random.nextInt(12);
			List<SplitInput> inputs = new ArrayList<>();
			int percentLeft = 10_000;
			for (int i = 0; i < people; i++) {
				int percent = i == people - 1 ? percentLeft : 1 + random.nextInt(percentLeft - (people - i - 1));
				percentLeft -= percent;
				inputs.add(new SplitInput(i, type == SplitType.EQUAL ? null : BigDecimal.valueOf(percent, 2)));
			}
			Map<Long, BigDecimal> shares = calculator.split(type, amount, inputs);
			assertThat(shares).hasSize(people);
			assertThat(shares.values()).allMatch(share -> share.signum() >= 0);
			assertThat(shares.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualByComparingTo(amount);
		}
	}

	private List<String> split(SplitType type, String amount, String... values) {
		return calculator.split(type, new BigDecimal(amount), inputs(values)).values().stream()
				.map(BigDecimal::toPlainString).toList();
	}

	private void assertRejected(SplitType type, String amount, String... values) {
		assertThatThrownBy(() -> calculator.split(type, new BigDecimal(amount), inputs(values)))
				.isInstanceOf(ApiException.class);
	}

	private static List<SplitInput> inputs(String... values) {
		List<SplitInput> inputs = new ArrayList<>();
		for (int i = 0; i < values.length; i++) {
			inputs.add(new SplitInput(i + 1, values[i] == null ? null : new BigDecimal(values[i])));
		}
		return inputs;
	}
}
