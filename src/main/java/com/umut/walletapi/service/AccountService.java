package com.umut.walletapi.service;

import com.umut.walletapi.dto.AccountResponse;
import com.umut.walletapi.dto.CreateAccountRequest;
import com.umut.walletapi.dto.LedgerEntryResponse;
import com.umut.walletapi.entity.Account;
import com.umut.walletapi.exception.ForbiddenException;
import com.umut.walletapi.exception.NotFoundException;
import com.umut.walletapi.repository.AccountRepository;
import com.umut.walletapi.repository.LedgerEntryRepository;
import com.umut.walletapi.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class AccountService {

    private final AccountRepository accountRepository;
    private final UserRepository userRepository;
    private final LedgerEntryRepository ledgerEntryRepository;

    public AccountService(AccountRepository accountRepository,
                          UserRepository userRepository,
                          LedgerEntryRepository ledgerEntryRepository) {
        this.accountRepository = accountRepository;
        this.userRepository = userRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    public AccountResponse createAccount(Long userId, CreateAccountRequest request) {
        if (!userRepository.existsById(userId)) {
            throw new NotFoundException("Kullanıcı bulunamadı: " + userId);
        }
        String name = (request.name() == null || request.name().isBlank()) ? "Ana hesap" : request.name();
        Account account = accountRepository.save(new Account(userId, request.currency(), name));
        return toResponse(account);
    }

    public List<AccountResponse> getMyAccounts(Long userId) {
        return accountRepository.findByUserIdOrderByIdAsc(userId).stream()
                .map(AccountService::toResponse)
                .toList();
    }

    public AccountResponse getAccount(Long accountId, Long userId) {
        return toResponse(findOwnedAccount(accountId, userId));
    }

    @Transactional(readOnly = true)
    public List<LedgerEntryResponse> getLedger(Long accountId, Long userId) {
        findOwnedAccount(accountId, userId);
        return ledgerEntryRepository.findByAccountIdOrderByIdDesc(accountId).stream()
                .map(e -> new LedgerEntryResponse(e.getId(), e.getTransactionId(),
                        e.getAmount(), e.getBalanceAfter(), e.getCreatedAt()))
                .toList();
    }

    private Account findOwnedAccount(Long accountId, Long userId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new NotFoundException("Hesap bulunamadı: " + accountId));
        if (!account.getUserId().equals(userId)) {
            throw new ForbiddenException("Bu hesap size ait değil.");
        }
        return account;
    }

    public static AccountResponse toResponse(Account a) {
        return new AccountResponse(a.getId(), a.getUserId(), a.getCurrency(), a.getBalance(),
                a.getStatus(), a.getName(), a.getCreatedAt());
    }
}