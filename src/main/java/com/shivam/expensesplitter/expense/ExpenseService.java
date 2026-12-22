package com.shivam.expensesplitter.expense;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.shivam.expensesplitter.common.ApiException;
import com.shivam.expensesplitter.common.PageResponse;
import com.shivam.expensesplitter.expense.ExpenseDtos.CreateExpenseRequest;
import com.shivam.expensesplitter.expense.ExpenseDtos.ExpenseResponse;
import com.shivam.expensesplitter.expense.ExpenseDtos.Participant;
import com.shivam.expensesplitter.expense.split.SplitCalculator;
import com.shivam.expensesplitter.expense.split.SplitInput;
import com.shivam.expensesplitter.group.ExpenseGroup;
import com.shivam.expensesplitter.group.GroupMember;
import com.shivam.expensesplitter.group.GroupMemberRepository;
import com.shivam.expensesplitter.group.GroupService;
import com.shivam.expensesplitter.user.User;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExpenseService {

	private final ExpenseRepository expenses;
	private final GroupMemberRepository members;
	private final GroupService groupService;
	private final SplitCalculator splitCalculator;

	public ExpenseService(ExpenseRepository expenses, GroupMemberRepository members, GroupService groupService,
			SplitCalculator splitCalculator) {
		this.expenses = expenses;
		this.members = members;
		this.groupService = groupService;
		this.splitCalculator = splitCalculator;
	}

	/** One transaction: an expense can never be saved without its shares. */
	@Transactional
	public ExpenseResponse create(long userId, long groupId, CreateExpenseRequest request) {
		ExpenseGroup group = groupService.requireMembership(userId, groupId);
		Map<Long, User> memberById = members.findMembers(groupId).stream()
				.map(GroupMember::getUser)
				.collect(Collectors.toMap(User::getId, Function.identity()));
		checkPeople(request, memberById.keySet());

		BigDecimal amount = request.amount().setScale(2, RoundingMode.UNNECESSARY);
		List<SplitInput> inputs = request.participants().stream()
				.map(participant -> new SplitInput(participant.userId(), participant.value()))
				.toList();
		Map<Long, BigDecimal> shares = splitCalculator.split(request.splitType(), amount, inputs);

		Expense expense = new Expense(group, memberById.get(request.paidByUserId()), memberById.get(userId), amount,
				request.description().trim(), request.splitType());
		shares.forEach((participantId, share) -> expense.addShare(memberById.get(participantId), share));
		return ExpenseResponse.from(expenses.save(expense));
	}

	@Transactional(readOnly = true)
	public PageResponse<ExpenseResponse> list(long userId, long groupId, int page, int size) {
		groupService.requireMembership(userId, groupId);
		PageRequest newestFirst = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
		return PageResponse.from(expenses.findByGroupId(groupId, newestFirst).map(ExpenseResponse::from));
	}

	/** Only the person who added the expense or the person who paid for it can delete it. */
	@Transactional
	public void delete(long userId, long groupId, long expenseId) {
		groupService.requireMembership(userId, groupId);
		Expense expense = expenses.findById(expenseId)
				.filter(found -> found.getGroup().getId() == groupId)
				.orElseThrow(() -> ApiException.notFound("Expense not found"));
		if (expense.getCreatedBy().getId() != userId && expense.getPaidBy().getId() != userId) {
			throw ApiException.forbidden("Only the person who added or paid for an expense can delete it");
		}
		expenses.delete(expense);
	}

	private static void checkPeople(CreateExpenseRequest request, Set<Long> memberIds) {
		if (!memberIds.contains(request.paidByUserId())) {
			throw ApiException.badRequest("The payer is not a member of this group");
		}
		Set<Long> seen = new HashSet<>();
		for (Participant participant : request.participants()) {
			if (!memberIds.contains(participant.userId())) {
				throw ApiException.badRequest("User " + participant.userId() + " is not a member of this group");
			}
			if (!seen.add(participant.userId())) {
				throw ApiException.badRequest("User " + participant.userId() + " is listed twice");
			}
		}
	}
}
