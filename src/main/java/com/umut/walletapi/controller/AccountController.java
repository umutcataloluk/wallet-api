package com.umut.walletapi.controller;

import com.umut.walletapi.dto.AccountResponse;
import com.umut.walletapi.dto.CreateAccountRequest;
import com.umut.walletapi.dto.LedgerEntryResponse;
import com.umut.walletapi.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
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
    public AccountResponse create(@Valid @RequestBody CreateAccountRequest request) {
        return accountService.createAccount(request);
    }

    @GetMapping("/{id}")
    public AccountResponse get(@PathVariable Long id) {
        return accountService.getAccount(id);
    }

    @GetMapping("/{id}/ledger")
    public List<LedgerEntryResponse> ledger(@PathVariable Long id) {
        return accountService.getLedger(id);
    }
}