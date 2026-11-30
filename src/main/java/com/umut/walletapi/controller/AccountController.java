package com.umut.walletapi.controller;

import com.umut.walletapi.dto.AccountResponse;
import com.umut.walletapi.dto.CreateAccountRequest;
import com.umut.walletapi.dto.LedgerEntryResponse;
import com.umut.walletapi.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/accounts")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse create(@AuthenticationPrincipal Jwt jwt,
                                  @Valid @RequestBody CreateAccountRequest request) {
        return accountService.createAccount(userId(jwt), request);
    }

    @GetMapping
    public List<AccountResponse> myAccounts(@AuthenticationPrincipal Jwt jwt) {
        return accountService.getMyAccounts(userId(jwt));
    }

    @GetMapping("/{id}")
    public AccountResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return accountService.getAccount(id, userId(jwt));
    }

    @GetMapping("/{id}/ledger")
    public List<LedgerEntryResponse> ledger(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return accountService.getLedger(id, userId(jwt));
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}