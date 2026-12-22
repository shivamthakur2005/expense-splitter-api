package com.shivam.expensesplitter.group;

import java.time.Instant;
import java.util.List;

import com.shivam.expensesplitter.user.UserSummary;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class GroupDtos {

	private GroupDtos() {
	}

	public record CreateGroupRequest(@Schema(example = "Goa trip") @NotBlank @Size(max = 100) String name) {
	}

	public record AddMemberRequest(@Schema(example = "ravi@example.com") @NotBlank @Email String email) {
	}

	public record GroupResponse(@Schema(example = "1") Long id, @Schema(example = "Goa trip") String name, Instant createdAt) {

		static GroupResponse from(ExpenseGroup group) {
			return new GroupResponse(group.getId(), group.getName(), group.getCreatedAt());
		}
	}

	public record GroupDetailResponse(@Schema(example = "1") Long id, @Schema(example = "Goa trip") String name,
			Instant createdAt, List<UserSummary> members) {
	}
}
