package com.shivam.expensesplitter.group;

import java.time.Instant;
import java.util.List;

import com.shivam.expensesplitter.user.UserSummary;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class GroupDtos {

	private GroupDtos() {
	}

	public record CreateGroupRequest(@NotBlank @Size(max = 100) String name) {
	}

	public record AddMemberRequest(@NotBlank @Email String email) {
	}

	public record GroupResponse(Long id, String name, Instant createdAt) {

		static GroupResponse from(ExpenseGroup group) {
			return new GroupResponse(group.getId(), group.getName(), group.getCreatedAt());
		}
	}

	public record GroupDetailResponse(Long id, String name, Instant createdAt, List<UserSummary> members) {
	}
}
