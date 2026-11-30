package com.umut.walletapi.service;

import com.umut.walletapi.dto.DepositRequest;
import com.umut.walletapi.dto.TransactionResponse;
import com.umut.walletapi.dto.TransferRequest;
import com.umut.walletapi.entity.Account;
import com.umut.walletapi.entity.LedgerEntry;
import com.umut.walletapi.entity.Transaction;
import com.umut.walletapi.exception.BusinessRuleException;
import com.umut.walletapi.exception.ForbiddenException;
import com.umut.walletapi.exception.NotFoundException;
import com.umut.walletapi.repository.AccountRepository;
import com.umut.walletapi.repository.LedgerEntryRepository;
import com.umut.walletapi.repository.TransactionRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.Optional;

@Service
public class TransferService {

    private final AccountRepository accountRepository;
    private final TransactionRepository transactionRepository;
    private final LedgerEntryRepository ledgerEntryRepository;
    private final EntityManager entityManager;

    public TransferService(AccountRepository accountRepository,
                           TransactionRepository transactionRepository,
                           LedgerEntryRepository ledgerEntryRepository,
                           EntityManager entityManager) {
        this.accountRepository = accountRepository;
        this.transactionRepository = transactionRepository;
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.entityManager = entityManager;
    }

    @Transactional
    public TransactionResponse deposit(DepositRequest request, String idempotencyKey, Long userId) {
        validateKey(idempotencyKey);
        Optional<Transaction> existing = transactionRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            requireOwner(existing.get().getToAccountId(), userId);
            return toResponse(existing.get());
        }
        Account target = requireOwner(request.accountId(), userId);
        Account vault = accountRepository.findFirstByStatusAndCurrency("SYSTEM", target.getCurrency())
                .orElseThrow(() -> new BusinessRuleException("Bu para birimi için kasa yok: " + target.getCurrency()));
        return move("DEPOSIT", vault.getId(), target.getId(), request.amount(), idempotencyKey);
    }

    @Transactional
    public TransactionResponse transfer(TransferRequest request, String idempotencyKey, Long userId) {
        validateKey(idempotencyKey);
        Optional<Transaction> existing = transactionRepository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            requireOwner(existing.get().getFromAccountId(), userId);
            return toResponse(existing.get());
        }
        if (request.fromAccountId().equals(request.toAccountId())) {
            throw new BusinessRuleException("Bir hesaptan aynı hesaba transfer yapılamaz.");
        }
        requireOwner(request.fromAccountId(), userId);
        return move("TRANSFER", request.fromAccountId(), request.toAccountId(), request.amount(), idempotencyKey);
    }

    private TransactionResponse move(String type, Long fromId, Long toId, BigDecimal amount, String key) {
        // Kilitleri her zaman küçük id'den büyüğe doğru al (deadlock'u önler)
        Account first = lock(Math.min(fromId, toId));
        Account second = lock(Math.max(fromId, toId));
        Account from = first.getId().equals(fromId) ? first : second;
        Account to = first.getId().equals(fromId) ? second : first;

        if (!from.getCurrency().equals(to.getCurrency())) {
            throw new BusinessRuleException("Farklı para birimleri arasında transfer yapılamaz.");
        }
        if (isBlocked(from) || isBlocked(to)) {
            throw new BusinessRuleException("Hesaplardan biri işleme kapalı.");
        }
        if (from.getBalance().compareTo(amount) < 0) {
            throw new BusinessRuleException("Yetersiz bakiye.");
        }

        from.debit(amount);
        to.credit(amount);

        Transaction tx = transactionRepository.save(
                new Transaction(type, fromId, toId, amount, from.getCurrency(), "COMPLETED", key));
        ledgerEntryRepository.save(new LedgerEntry(tx.getId(), from.getId(), amount.negate(), from.getBalance()));
        ledgerEntryRepository.save(new LedgerEntry(tx.getId(), to.getId(), amount, to.getBalance()));
        return toResponse(tx);
    }

    private Account requireOwner(Long accountId, Long userId) {
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new NotFoundException("Hesap bulunamadı: " + accountId));
        if (!account.getUserId().equals(userId)) {
            throw new ForbiddenException("Bu hesap size ait değil.");
        }
        return account;
    }

    private Account lock(Long id) {
        Account account = accountRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Hesap bulunamadı: " + id));
        entityManager.refresh(account, LockModeType.PESSIMISTIC_WRITE);
        return account;
    }

    private boolean isBlocked(Account account) {
        return account.getStatus().equals("FROZEN") || account.getStatus().equals("CLOSED");
    }

    private void validateKey(String key) {
        if (key == null || key.isBlank() || key.length() > 64) {
            throw new BusinessRuleException("Idempotency-Key 1-64 karakter olmalı.");
        }
    }

    private static TransactionResponse toResponse(Transaction t) {
        return new TransactionResponse(t.getId(), t.getType(), t.getFromAccountId(), t.getToAccountId(),
                t.getAmount(), t.getCurrency(), t.getStatus(), t.getIdempotencyKey(), t.getCreatedAt());
    }
}