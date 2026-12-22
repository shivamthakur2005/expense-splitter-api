package com.shivam.expensesplitter.group;

import java.time.Instant;

import com.shivam.expensesplitter.user.User;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "group_members")
public class GroupMember {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "group_id")
	private ExpenseGroup group;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "user_id")
	private User user;

	private Instant joinedAt;

	protected GroupMember() {
	}

	public GroupMember(ExpenseGroup group, User user) {
		this.group = group;
		this.user = user;
		this.joinedAt = Instant.now();
	}

	public ExpenseGroup getGroup() {
		return group;
	}

	public User getUser() {
		return user;
	}
}
