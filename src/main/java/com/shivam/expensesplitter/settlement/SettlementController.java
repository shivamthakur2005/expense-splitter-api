package com.shivam.expensesplitter.settlement;

import java.util.List;

import com.shivam.expensesplitter.common.CurrentUser;
import com.shivam.expensesplitter.settlement.SettlementDtos.BalanceResponse;
import com.shivam.expensesplitter.settlement.SettlementDtos.CreateSettlementRequest;
import com.shivam.expensesplitter.settlement.SettlementDtos.SettlementResponse;
import com.shivam.expensesplitter.settlement.SettlementDtos.SuggestedPayment;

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
@RequestMapping("/api/groups/{groupId}")
@Tag(name = "4. Balances and settle-up")
public class SettlementController {

	private final SettlementService settlementService;

	public SettlementController(SettlementService settlementService) {
		this.settlementService = settlementService;
	}

	@GetMapping("/balances")
	public List<BalanceResponse> balances(@AuthenticationPrincipal Jwt jwt, @PathVariable long groupId) {
		return settlementService.balances(CurrentUser.id(jwt), groupId);
	}

	@GetMapping("/settle-up")
	public List<SuggestedPayment> settleUp(@AuthenticationPrincipal Jwt jwt, @PathVariable long groupId) {
		return settlementService.settleUp(CurrentUser.id(jwt), groupId);
	}

	@GetMapping("/settlements")
	public List<SettlementResponse> list(@AuthenticationPrincipal Jwt jwt, @PathVariable long groupId) {
		return settlementService.list(CurrentUser.id(jwt), groupId);
	}

	@PostMapping("/settlements")
	@ResponseStatus(HttpStatus.CREATED)
	public SettlementResponse record(@AuthenticationPrincipal Jwt jwt, @PathVariable long groupId,
			@Valid @RequestBody CreateSettlementRequest request) {
		return settlementService.record(CurrentUser.id(jwt), groupId, request);
	}
}
