package com.shivam.expensesplitter.settlement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.shivam.expensesplitter.settlement.SettleUpCalculator.Payment;

import org.junit.jupiter.api.Test;

class SettleUpCalculatorTests {

	private final SettleUpCalculator calculator = new SettleUpCalculator();

	@Test
	void matchesTheBiggestDebtorWithTheBiggestCreditor() {
		List<Payment> payments = calculator.calculate(Map.of(
				1L, new BigDecimal("70.00"), 2L, new BigDecimal("30.00"),
				3L, new BigDecimal("-60.00"), 4L, new BigDecimal("-40.00")));

		assertThat(payments).containsExactly(
				new Payment(3, 1, new BigDecimal("60.00")),
				new Payment(4, 2, new BigDecimal("30.00")),
				new Payment(4, 1, new BigDecimal("10.00")));
	}

	@Test
	void nothingToPayWhenEveryoneIsEven() {
		assertThat(calculator.calculate(Map.of())).isEmpty();
		assertThat(calculator.calculate(Map.of(1L, new BigDecimal("0.00"), 2L, BigDecimal.ZERO))).isEmpty();
	}

	@Test
	void rejectsBalancesThatDoNotAddUpToZero() {
		assertThatThrownBy(() -> calculator.calculate(Map.of(1L, BigDecimal.ONE)))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void alwaysClearsEveryoneInAtMostNMinusOnePayments() {
		Random random = new Random(7);
		for (int round = 0; round < 2_000; round++) {
			int people = 2 + random.nextInt(20);
			Map<Long, BigDecimal> balances = new HashMap<>();
			BigDecimal sum = BigDecimal.ZERO;
			for (long id = 1; id < people; id++) {
				BigDecimal balance = BigDecimal.valueOf(random.nextInt(200_001) - 100_000, 2);
				balances.put(id, balance);
				sum = sum.add(balance);
			}
			balances.put((long) people, sum.negate());

			List<Payment> payments = calculator.calculate(balances);

			assertThat(payments).hasSizeLessThanOrEqualTo(people - 1);
			for (Payment payment : payments) {
				assertThat(payment.amount()).isPositive();
				balances.merge(payment.fromUserId(), payment.amount(), BigDecimal::add);
				balances.merge(payment.toUserId(), payment.amount().negate(), BigDecimal::add);
			}
			assertThat(balances.values()).allMatch(balance -> balance.signum() == 0);
		}
	}
}
