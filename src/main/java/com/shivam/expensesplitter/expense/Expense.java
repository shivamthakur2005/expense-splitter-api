package com.shivam.expensesplitter.expense;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.shivam.expensesplitter.expense.split.SplitType;
import com.shivam.expensesplitter.group.ExpenseGroup;
import com.shivam.expensesplitter.user.User;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "expenses")
public class Expense {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "group_id")
	private ExpenseGroup group;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "paid_by")
	private User paidBy;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "created_by")
	private User createdBy;

	@Column(precision = 12, scale = 2)
	private BigDecimal amount;

	private String description;

	@Enumerated(EnumType.STRING)
	@JdbcTypeCode(SqlTypes.VARCHAR)
	private SplitType splitType;

	private Instant createdAt;

	@OneToMany(mappedBy = "expense", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("id")
	private List<ExpenseShare> shares = new ArrayList<>();

	protected Expense() {
	}

	public Expense(ExpenseGroup group, User paidBy, User createdBy, BigDecimal amount, String description,
			SplitType splitType) {
		this.group = group;
		this.paidBy = paidBy;
		this.createdBy = createdBy;
		this.amount = amount;
		this.description = description;
		this.splitType = splitType;
		this.createdAt = Instant.now();
	}

	public void addShare(User user, BigDecimal shareAmount) {
		shares.add(new ExpenseShare(this, user, shareAmount));
	}

	public Long getId() {
		return id;
	}

	public ExpenseGroup getGroup() {
		return group;
	}

	public User getPaidBy() {
		return paidBy;
	}

	public User getCreatedBy() {
		return createdBy;
	}

	public BigDecimal getAmount() {
		return amount;
	}

	public String getDescription() {
		return description;
	}

	public SplitType getSplitType() {
		return splitType;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public List<ExpenseShare> getShares() {
		return shares;
	}
}
