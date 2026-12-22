package com.shivam.expensesplitter.expense;

import com.shivam.expensesplitter.common.CurrentUser;
import com.shivam.expensesplitter.common.PageResponse;
import com.shivam.expensesplitter.expense.ExpenseDtos.CreateExpenseRequest;
import com.shivam.expensesplitter.expense.ExpenseDtos.ExpenseResponse;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/groups/{groupId}/expenses")
@Tag(name = "3. Expenses")
public class ExpenseController {

	private final ExpenseService expenseService;

	public ExpenseController(ExpenseService expenseService) {
		this.expenseService = expenseService;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public ExpenseResponse create(@AuthenticationPrincipal Jwt jwt, @PathVariable long groupId,
			@Valid @RequestBody CreateExpenseRequest request) {
		return expenseService.create(CurrentUser.id(jwt), groupId, request);
	}

	@GetMapping
	public PageResponse<ExpenseResponse> list(@AuthenticationPrincipal Jwt jwt, @PathVariable long groupId,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return expenseService.list(CurrentUser.id(jwt), groupId, page, size);
	}

	@DeleteMapping("/{expenseId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable long groupId, @PathVariable long expenseId) {
		expenseService.delete(CurrentUser.id(jwt), groupId, expenseId);
	}
}
