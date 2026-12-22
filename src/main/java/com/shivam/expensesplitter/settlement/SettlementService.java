package com.shivam.expensesplitter.settlement;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.shivam.expensesplitter.common.ApiException;
import com.shivam.expensesplitter.common.UserTotal;
import com.shivam.expensesplitter.expense.ExpenseRepository;
import com.shivam.expensesplitter.group.ExpenseGroup;
import com.shivam.expensesplitter.group.GroupService;
import com.shivam.expensesplitter.settlement.SettlementDtos.BalanceResponse;
import com.shivam.expensesplitter.settlement.SettlementDtos.CreateSettlementRequest;
import com.shivam.expensesplitter.settlement.SettlementDtos.SettlementResponse;
import com.shivam.expensesplitter.settlement.SettlementDtos.SuggestedPayment;
import com.shivam.expensesplitter.user.UserRepository;
import com.shivam.expensesplitter.user.UserSummary;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SettlementService {

	private final SettlementRepository settlements;
	private final ExpenseRepository expenses;
	private final UserRepository users;
	private final GroupService groupService;
	private final SettleUpCalculator calculator;

	public SettlementService(SettlementRepository settlements, ExpenseRepository expenses, UserRepository users,
			GroupService groupService, SettleUpCalculator calculator) {
		this.settlements = settlements;
		this.expenses = expenses;
		this.users = users;
		this.groupService = groupService;
		this.calculator = calculator;
	}

	@Transactional(readOnly = true)
	public List<BalanceResponse> balances(long userId, long groupId) {
		groupService.requireMembership(userId, groupId);
		Map<Long, BigDecimal> net = netBalances(groupId);
		return groupService.listMembers(groupId).stream()
				.map(member -> new BalanceResponse(member, net.getOrDefault(member.id(), zero())))
				.toList();
	}

	@Transactional(readOnly = true)
	public List<SuggestedPayment> settleUp(long userId, long groupId) {
		groupService.requireMembership(userId, groupId);
		Map<Long, UserSummary> members = membersById(groupId);
		return calculator.calculate(netBalances(groupId)).stream()
				.map(payment -> new SuggestedPayment(members.get(payment.fromUserId()),
						members.get(payment.toUserId()), payment.amount()))
				.toList();
	}

	/** The 50 newest payments. */
	@Transactional(readOnly = true)
	public List<SettlementResponse> list(long userId, long groupId) {
		groupService.requireMembership(userId, groupId);
		return settlements.findNewest(groupId, Limit.of(50)).stream().map(SettlementResponse::from).toList();
	}

	/**
	 * Records a payment. The group row stays locked while the balance is checked, so two identical requests
	 * sent at the same time cannot both be accepted.
	 */
	@Transactional
	public SettlementResponse record(long userId, long groupId, CreateSettlementRequest request) {
		ExpenseGroup group = groupService.requireMembershipAndLock(userId, groupId);
		long from = request.fromUserId();
		long to = request.toUserId();
		if (userId != from && userId != to) {
			throw ApiException.forbidden("You can only record payments you made or received");
		}
		Map<Long, UserSummary> members = membersById(groupId);
		if (from == to || !members.containsKey(from) || !members.containsKey(to)) {
			throw ApiException.badRequest("A payment must be between two different members of this group");
		}

		Map<Long, BigDecimal> net = netBalances(groupId);
		BigDecimal owes = net.getOrDefault(from, zero()).negate();
		BigDecimal isOwed = net.getOrDefault(to, zero());
		BigDecimal limit = owes.min(isOwed).max(zero());
		if (request.amount().compareTo(limit) > 0) {
			throw ApiException.conflict("The most that can be settled between these members is " + limit);
		}

		BigDecimal amount = request.amount().setScale(2, RoundingMode.UNNECESSARY);
		Settlement saved = settlements.save(
				new Settlement(group, users.getReferenceById(from), users.getReferenceById(to), amount));
		return new SettlementResponse(saved.getId(), members.get(from), members.get(to), saved.getAmount(),
				saved.getCreatedAt());
	}

	/** net = paid - own share + settlements sent - settlements received. Adds up to zero across a group. */
	private Map<Long, BigDecimal> netBalances(long groupId) {
		Map<Long, BigDecimal> net = new LinkedHashMap<>();
		add(net, expenses.totalPaid(groupId));
		subtract(net, expenses.totalOwed(groupId));
		add(net, settlements.totalSent(groupId));
		subtract(net, settlements.totalReceived(groupId));
		return net;
	}

	private static void add(Map<Long, BigDecimal> net, List<UserTotal> totals) {
		totals.forEach(row -> net.merge(row.getUserId(), row.getTotal(), BigDecimal::add));
	}

	private static void subtract(Map<Long, BigDecimal> net, List<UserTotal> totals) {
		totals.forEach(row -> net.merge(row.getUserId(), row.getTotal().negate(), BigDecimal::add));
	}

	private Map<Long, UserSummary> membersById(long groupId) {
		return groupService.listMembers(groupId).stream()
				.collect(Collectors.toMap(UserSummary::id, Function.identity()));
	}

	private static BigDecimal zero() {
		return BigDecimal.ZERO.setScale(2);
	}
}
