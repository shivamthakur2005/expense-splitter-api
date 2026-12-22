package com.shivam.expensesplitter.expense.split;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.shivam.expensesplitter.common.ApiException;

import org.springframework.stereotype.Component;

/** Each participant's amount is given, and together they must match the expense. */
@Component
public class ExactSplit implements SplitStrategy {

	@Override
	public SplitType type() {
		return SplitType.EXACT;
	}

	@Override
	public Map<Long, BigDecimal> split(BigDecimal amount, List<SplitInput> participants) {
		Map<Long, BigDecimal> shares = new LinkedHashMap<>();
		BigDecimal total = BigDecimal.ZERO;
		for (SplitInput participant : participants) {
			if (participant.value() == null) {
				throw ApiException.badRequest("Every participant needs a value in an EXACT split");
			}
			total = total.add(participant.value());
			shares.put(participant.userId(), participant.value().setScale(2, RoundingMode.UNNECESSARY));
		}
		// compareTo, not equals: equals treats 100.0 and 100.00 as different.
		if (total.compareTo(amount) != 0) {
			throw ApiException.badRequest("Shares add up to " + total + " but the expense is " + amount);
		}
		return shares;
	}
}
