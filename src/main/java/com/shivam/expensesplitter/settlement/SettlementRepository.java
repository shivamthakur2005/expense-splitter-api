package com.shivam.expensesplitter.settlement;

import java.util.List;

import com.shivam.expensesplitter.common.UserTotal;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SettlementRepository extends JpaRepository<Settlement, Long> {

	@Query("""
			select s from Settlement s join fetch s.fromUser join fetch s.toUser
			where s.group.id = :groupId order by s.id desc""")
	List<Settlement> findNewest(Long groupId, Limit limit);

	@Query("""
			select s.fromUser.id as userId, sum(s.amount) as total
			from Settlement s where s.group.id = :groupId group by s.fromUser.id""")
	List<UserTotal> totalSent(Long groupId);

	@Query("""
			select s.toUser.id as userId, sum(s.amount) as total
			from Settlement s where s.group.id = :groupId group by s.toUser.id""")
	List<UserTotal> totalReceived(Long groupId);
}
