package com.shivam.expensesplitter.expense.split;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import com.shivam.expensesplitter.common.ApiException;

import org.springframework.stereotype.Component;

/**
 * Largest remainder method: round every share down to whole paise, then give the leftover paise, one each,
 * to the participants who lost the most in rounding.
 */
@Component
public class PercentageSplit implements SplitStrategy {

	private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

	@Override
	public SplitType type() {
		return SplitType.PERCENTAGE;
	}

	@Override
	public Map<Long, BigDecimal> split(BigDecimal amount, List<SplitInput> participants) {
		int count = participants.size();
		long[] paise = new long[count];
		BigDecimal[] lost = new BigDecimal[count];
		BigDecimal totalPercent = BigDecimal.ZERO;
		long assigned = 0;

		for (int i = 0; i < count; i++) {
			BigDecimal percent = participants.get(i).value();
			if (percent == null) {
				throw ApiException.badRequest("Every participant needs a value in a PERCENTAGE split");
			}
			totalPercent = totalPercent.add(percent);
			// amount in paise = amount * 100, and percent means / 100, so the two cancel out.
			BigDecimal exactPaise = amount.multiply(percent);
			paise[i] = exactPaise.setScale(0, RoundingMode.DOWN).longValueExact();
			lost[i] = exactPaise.subtract(BigDecimal.valueOf(paise[i]));
			assigned += paise[i];
		}
		if (totalPercent.compareTo(HUNDRED) != 0) {
			throw ApiException.badRequest("Percentages add up to " + totalPercent + ", not 100");
		}

		long leftover = amount.movePointRight(2).longValueExact() - assigned;
		IntStream.range(0, count).boxed()
				.sorted(Comparator.comparing((Integer i) -> lost[i]).reversed())
				.limit(leftover)
				.forEach(i -> paise[i]++);

		Map<Long, BigDecimal> shares = new LinkedHashMap<>();
		for (int i = 0; i < count; i++) {
			shares.put(participants.get(i).userId(), BigDecimal.valueOf(paise[i], 2));
		}
		return shares;
	}
}
