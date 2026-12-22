package com.shivam.expensesplitter.group;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface GroupMemberRepository extends JpaRepository<GroupMember, Long> {

	boolean existsByGroupIdAndUserId(Long groupId, Long userId);

	@Query("select m from GroupMember m join fetch m.user where m.group.id = :groupId order by m.id")
	List<GroupMember> findMembers(Long groupId);

	@Query("select m.group from GroupMember m where m.user.id = :userId order by m.group.id desc")
	List<ExpenseGroup> findGroupsOf(Long userId);
}
