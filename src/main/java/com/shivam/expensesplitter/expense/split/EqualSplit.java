package com.shivam.expensesplitter.expense.split;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.shivam.expensesplitter.common.ApiException;

import org.springframework.stereotype.Component;

/** Works in whole paise. Any paise left over go to the first participants, one each: 33.34, 33.33, 33.33. */
@Component
public class EqualSplit implements SplitStrategy {

	@Override
	public SplitType type() {
		return SplitType.EQUAL;
	}

	@Override
	public Map<Long, BigDecimal> split(BigDecimal amount, List<SplitInput> participants) {
		if (participants.stream().anyMatch(participant -> participant.value() != null)) {
			throw ApiException.badRequest("Do not send a value for participants in an EQUAL split");
		}
		long totalPaise = amount.movePointRight(2).longValueExact();
		long base = totalPaise / participants.size();
		long leftover = totalPaise % participants.size();

		Map<Long, BigDecimal> shares = new LinkedHashMap<>();
		for (int i = 0; i < participants.size(); i++) {
			long paise = base + (i < leftover ? 1 : 0);
			shares.put(participants.get(i).userId(), BigDecimal.valueOf(paise, 2));
		}
		return shares;
	}
}
