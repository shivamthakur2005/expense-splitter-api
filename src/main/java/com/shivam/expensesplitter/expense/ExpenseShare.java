package com.shivam.expensesplitter.expense;

import java.math.BigDecimal;

import com.shivam.expensesplitter.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "expense_shares")
public class ExpenseShare {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "expense_id")
	private Expense expense;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "user_id")
	private User user;

	@Column(precision = 12, scale = 2)
	private BigDecimal shareAmount;

	protected ExpenseShare() {
	}

	ExpenseShare(Expense expense, User user, BigDecimal shareAmount) {
		this.expense = expense;
		this.user = user;
		this.shareAmount = shareAmount;
	}

	public User getUser() {
		return user;
	}

	public BigDecimal getShareAmount() {
		return shareAmount;
	}
}
