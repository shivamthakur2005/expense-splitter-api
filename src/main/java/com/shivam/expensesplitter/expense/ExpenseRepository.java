package com.shivam.expensesplitter.expense;

import java.util.List;

import com.shivam.expensesplitter.common.UserTotal;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {

	/**
	 * The payer and creator are joined in the same query. Shares are left out on purpose: joining a collection would make
	 * Hibernate page in memory, so they load in batches instead (default_batch_fetch_size).
	 */
	@EntityGraph(attributePaths = { "paidBy", "createdBy" })
	Page<Expense> findByGroupId(Long groupId, Pageable pageable);

	@Query("""
			select e.paidBy.id as userId, sum(e.amount) as total
			from Expense e where e.group.id = :groupId group by e.paidBy.id""")
	List<UserTotal> totalPaid(Long groupId);

	@Query("""
			select s.user.id as userId, sum(s.shareAmount) as total
			from ExpenseShare s where s.expense.group.id = :groupId group by s.user.id""")
	List<UserTotal> totalOwed(Long groupId);
}
