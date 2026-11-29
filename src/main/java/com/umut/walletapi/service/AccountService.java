package com.umut.walletapi.service;

import com.umut.walletapi.dto.AccountResponse;
import com.umut.walletapi.dto.CreateAccountRequest;
import com.umut.walletapi.dto.LedgerEntryResponse;
import com.umut.walletapi.entity.Account;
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

    public AccountService(AccountRepository accountRepository, UserRepository userRepository,
                          LedgerEntryRepository ledgerEntryRepository) {
        this.accountRepository = accountRepository;
        this.userRepository = userRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    public AccountResponse createAccount(CreateAccountRequest request) {
        if (!userRepository.existsById(request.userId())) {
            throw new NotFoundException("Kullanıcı bulunamadı: " + request.userId());
        }
        String name = (request.name() == null || request.name().isBlank()) ? "Ana hesap" : request.name();
        Account saved = accountRepository.save(new Account(request.userId(), request.currency(), name));
        return toResponse(saved);
    }

    public AccountResponse getAccount(Long id) {
        Account account = accountRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Hesap bulunamadı: " + id));
        return toResponse(account);
    }

    @Transactional(readOnly = true)
    public List<LedgerEntryResponse> getLedger(Long accountId) {
        // Hesap yoksa boş liste yerine 404 dön: "hareket yok" ile "hesap yok" farklı şeyler
        if (!accountRepository.existsById(accountId)) {
            throw new NotFoundException("Hesap bulunamadı: " + accountId);
        }
        return ledgerEntryRepository.findByAccountIdOrderByIdDesc(accountId).stream()
                .map(e -> new LedgerEntryResponse(e.getId(), e.getTransactionId(), e.getAmount(),
                        e.getBalanceAfter(), e.getCreatedAt()))
                .toList();
    }

    static AccountResponse toResponse(Account a) {
        return new AccountResponse(a.getId(), a.getUserId(), a.getCurrency(), a.getBalance(),
                a.getStatus(), a.getName(), a.getCreatedAt());
    }
}