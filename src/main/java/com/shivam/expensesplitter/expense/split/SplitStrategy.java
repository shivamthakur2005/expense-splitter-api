package com.shivam.expensesplitter.expense.split;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Works out what each participant owes. The returned shares always add up to exactly {@code amount}. */
public interface SplitStrategy {

	SplitType type();

	Map<Long, BigDecimal> split(BigDecimal amount, List<SplitInput> participants);
}
