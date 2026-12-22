package com.shivam.expensesplitter.group;

import java.util.List;

import com.shivam.expensesplitter.common.CurrentUser;
import com.shivam.expensesplitter.group.GroupDtos.AddMemberRequest;
import com.shivam.expensesplitter.group.GroupDtos.CreateGroupRequest;
import com.shivam.expensesplitter.group.GroupDtos.GroupDetailResponse;
import com.shivam.expensesplitter.group.GroupDtos.GroupResponse;
import com.shivam.expensesplitter.user.UserSummary;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/groups")
@Tag(name = "2. Groups")
public class GroupController {

	private final GroupService groupService;

	public GroupController(GroupService groupService) {
		this.groupService = groupService;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public GroupResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateGroupRequest request) {
		return groupService.create(CurrentUser.id(jwt), request);
	}

	@GetMapping
	public List<GroupResponse> listMine(@AuthenticationPrincipal Jwt jwt) {
		return groupService.listMine(CurrentUser.id(jwt));
	}

	@GetMapping("/{groupId}")
	public GroupDetailResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable long groupId) {
		return groupService.get(CurrentUser.id(jwt), groupId);
	}

	@PostMapping("/{groupId}/members")
	@ResponseStatus(HttpStatus.CREATED)
	public UserSummary addMember(@AuthenticationPrincipal Jwt jwt, @PathVariable long groupId,
			@Valid @RequestBody AddMemberRequest request) {
		return groupService.addMember(CurrentUser.id(jwt), groupId, request);
	}
}
