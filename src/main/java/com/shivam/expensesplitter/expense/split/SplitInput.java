package com.shivam.expensesplitter.expense.split;

import java.math.BigDecimal;

/** One participant. {@code value} is rupees for EXACT, percent for PERCENTAGE, and unused for EQUAL. */
public record SplitInput(long userId, BigDecimal value) {
}
