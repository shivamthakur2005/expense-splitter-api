package com.shivam.expensesplitter.settlement;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

import org.springframework.stereotype.Component;

/**
 * Turns net balances into a short list of payments.
 *
 * <p>Greedy approach: match the biggest debtor with the biggest creditor and pay the smaller of the two amounts.
 * Each payment clears at least one person and the last one clears two, so n people need at most n - 1 payments.
 * That is not always the fewest possible: finding the true minimum is NP-hard.
 *
 * <p>Time is O(n log n), because each of the at most n - 1 rounds does a constant number of heap operations.
 */
@Component
public class SettleUpCalculator {

	public record Payment(long fromUserId, long toUserId, BigDecimal amount) {
	}

	private record Entry(long userId, BigDecimal amount) {
	}

	/** Largest amount first. Ties go to the lower user id, so the result is always the same. */
	private static final Comparator<Entry> LARGEST_FIRST =
			Comparator.comparing(Entry::amount).reversed().thenComparing(Entry::userId);

	/** @param netBalances positive if the user should get money back, negative if they owe. Must sum to zero. */
	public List<Payment> calculate(Map<Long, BigDecimal> netBalances) {
		PriorityQueue<Entry> creditors = new PriorityQueue<>(LARGEST_FIRST);
		PriorityQueue<Entry> debtors = new PriorityQueue<>(LARGEST_FIRST);
		BigDecimal sum = BigDecimal.ZERO;
		for (Map.Entry<Long, BigDecimal> balance : netBalances.entrySet()) {
			sum = sum.add(balance.getValue());
			if (balance.getValue().signum() > 0) {
				creditors.add(new Entry(balance.getKey(), balance.getValue()));
			}
			else if (balance.getValue().signum() < 0) {
				debtors.add(new Entry(balance.getKey(), balance.getValue().negate()));
			}
		}
		if (sum.signum() != 0) {
			throw new IllegalArgumentException("Balances must add up to zero but add up to " + sum);
		}

		List<Payment> payments = new ArrayList<>();
		while (!debtors.isEmpty()) {
			Entry debtor = debtors.poll();
			Entry creditor = creditors.poll();
			BigDecimal amount = debtor.amount().min(creditor.amount());
			payments.add(new Payment(debtor.userId(), creditor.userId(), amount));
			addIfUnpaid(debtors, debtor, amount);
			addIfUnpaid(creditors, creditor, amount);
		}
		return payments;
	}

	private static void addIfUnpaid(PriorityQueue<Entry> queue, Entry entry, BigDecimal paid) {
		BigDecimal left = entry.amount().subtract(paid);
		if (left.signum() > 0) {
			queue.add(new Entry(entry.userId(), left));
		}
	}
}
