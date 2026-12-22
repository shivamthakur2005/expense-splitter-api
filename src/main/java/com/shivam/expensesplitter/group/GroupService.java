package com.shivam.expensesplitter.group;

import java.util.List;

import com.shivam.expensesplitter.common.ApiException;
import com.shivam.expensesplitter.group.GroupDtos.AddMemberRequest;
import com.shivam.expensesplitter.group.GroupDtos.CreateGroupRequest;
import com.shivam.expensesplitter.group.GroupDtos.GroupDetailResponse;
import com.shivam.expensesplitter.group.GroupDtos.GroupResponse;
import com.shivam.expensesplitter.user.AuthService;
import com.shivam.expensesplitter.user.User;
import com.shivam.expensesplitter.user.UserRepository;
import com.shivam.expensesplitter.user.UserSummary;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GroupService {

	private final ExpenseGroupRepository groups;
	private final GroupMemberRepository members;
	private final UserRepository users;

	public GroupService(ExpenseGroupRepository groups, GroupMemberRepository members, UserRepository users) {
		this.groups = groups;
		this.members = members;
		this.users = users;
	}

	/** The creator becomes the first member. Both rows are saved, or neither is. */
	@Transactional
	public GroupResponse create(long userId, CreateGroupRequest request) {
		User creator = users.findById(userId).orElseThrow(() -> ApiException.unauthorized("User no longer exists"));
		ExpenseGroup group = groups.save(new ExpenseGroup(request.name().trim(), creator));
		members.save(new GroupMember(group, creator));
		return GroupResponse.from(group);
	}

	@Transactional(readOnly = true)
	public List<GroupResponse> listMine(long userId) {
		return members.findGroupsOf(userId).stream().map(GroupResponse::from).toList();
	}

	@Transactional(readOnly = true)
	public GroupDetailResponse get(long userId, long groupId) {
		ExpenseGroup group = requireMembership(userId, groupId);
		return new GroupDetailResponse(group.getId(), group.getName(), group.getCreatedAt(), listMembers(groupId));
	}

	@Transactional
	public UserSummary addMember(long userId, long groupId, AddMemberRequest request) {
		ExpenseGroup group = requireMembership(userId, groupId);
		User newMember = users.findByEmail(AuthService.normalise(request.email()))
				.orElseThrow(() -> ApiException.notFound("No user is registered with that email"));
		if (members.existsByGroupIdAndUserId(groupId, newMember.getId())) {
			throw ApiException.conflict("User is already a member of this group");
		}
		members.save(new GroupMember(group, newMember));
		return UserSummary.from(newMember);
	}

	public List<UserSummary> listMembers(long groupId) {
		return members.findMembers(groupId).stream().map(member -> UserSummary.from(member.getUser())).toList();
	}

	/** Every group endpoint goes through this check: 404 if there is no such group, 403 for outsiders. */
	public ExpenseGroup requireMembership(long userId, long groupId) {
		ExpenseGroup group = groups.findById(groupId).orElseThrow(() -> ApiException.notFound("Group not found"));
		checkMember(userId, groupId);
		return group;
	}

	/**
	 * Same check, but locks the group row until the transaction ends. Call it before any other read:
	 * MySQL's REPEATABLE READ takes its snapshot at the first normal read, so reading before the lock
	 * would mean working with old data.
	 */
	public ExpenseGroup requireMembershipAndLock(long userId, long groupId) {
		ExpenseGroup group = groups.findByIdForUpdate(groupId)
				.orElseThrow(() -> ApiException.notFound("Group not found"));
		checkMember(userId, groupId);
		return group;
	}

	private void checkMember(long userId, long groupId) {
		if (!members.existsByGroupIdAndUserId(groupId, userId)) {
			throw ApiException.forbidden("You are not a member of this group");
		}
	}
}
