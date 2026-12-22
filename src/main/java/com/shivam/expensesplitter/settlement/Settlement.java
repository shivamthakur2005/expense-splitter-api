package com.shivam.expensesplitter.settlement;

import java.math.BigDecimal;
import java.time.Instant;

import com.shivam.expensesplitter.group.ExpenseGroup;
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

/** A payment that one member made to another outside the app. */
@Entity
@Table(name = "settlements")
public class Settlement {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "group_id")
	private ExpenseGroup group;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "from_user")
	private User fromUser;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "to_user")
	private User toUser;

	@Column(precision = 12, scale = 2)
	private BigDecimal amount;

	private Instant createdAt;

	protected Settlement() {
	}

	public Settlement(ExpenseGroup group, User fromUser, User toUser, BigDecimal amount) {
		this.group = group;
		this.fromUser = fromUser;
		this.toUser = toUser;
		this.amount = amount;
		this.createdAt = Instant.now();
	}

	public Long getId() {
		return id;
	}

	public User getFromUser() {
		return fromUser;
	}

	public User getToUser() {
		return toUser;
	}

	public BigDecimal getAmount() {
		return amount;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
