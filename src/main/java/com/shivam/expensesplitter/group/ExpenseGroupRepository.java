package com.shivam.expensesplitter.group;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface ExpenseGroupRepository extends JpaRepository<ExpenseGroup, Long> {

	/** SELECT ... FOR UPDATE: a second transaction waits here until the first one finishes. */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select g from ExpenseGroup g where g.id = :id")
	Optional<ExpenseGroup> findByIdForUpdate(Long id);
}
