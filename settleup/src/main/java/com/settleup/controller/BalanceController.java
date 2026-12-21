package com.settleup.controller;

import java.time.Instant;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.settleup.dto.ApiResponse;
import com.settleup.dto.GroupBalancesResponse;
import com.settleup.dto.PersonalBalancesResponse;
import com.settleup.service.BalanceService;

@RestController
public class BalanceController {

    private final BalanceService balanceService;

    public BalanceController(BalanceService balanceService) {
        this.balanceService = balanceService;
    }

    @GetMapping("/api/groups/{groupId}/balances")
    public ResponseEntity<ApiResponse<GroupBalancesResponse>> getGroupBalances(
            @PathVariable Long groupId,
            Authentication authentication) {

        GroupBalancesResponse balances = balanceService.getGroupBalances(
                groupId, authentication.getName()
        );

        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Group balances fetched successfully",
                        balances,
                        Instant.now()
                )
        );
    }

    @GetMapping("/api/users/me/balances")
    public ResponseEntity<ApiResponse<PersonalBalancesResponse>> getMyBalances(
            Authentication authentication) {

        PersonalBalancesResponse balances = balanceService.getMyBalances(
                authentication.getName()
        );

        return ResponseEntity.ok(
                new ApiResponse<>(
                        true,
                        "Personal balances fetched successfully",
                        balances,
                        Instant.now()
                )
        );
    }
}
