package com.shivam.expensesplitter.expense.split;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

/** Picks the strategy for a split type. A new split type only needs a new {@link SplitStrategy} class. */
@Component
public class SplitCalculator {

	private final Map<SplitType, SplitStrategy> strategies = new EnumMap<>(SplitType.class);

	public SplitCalculator(List<SplitStrategy> available) {
		available.forEach(strategy -> strategies.put(strategy.type(), strategy));
	}

	public Map<Long, BigDecimal> split(SplitType type, BigDecimal amount, List<SplitInput> participants) {
		return strategies.get(type).split(amount, participants);
	}
}
