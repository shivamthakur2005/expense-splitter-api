package com.shivam.expensesplitter.common;

import java.math.BigDecimal;

/** One row of a "sum per user" query. */
public interface UserTotal {

	Long getUserId();

	BigDecimal getTotal();
}
