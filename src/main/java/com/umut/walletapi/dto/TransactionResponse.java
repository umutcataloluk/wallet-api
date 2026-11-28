package com.umut.walletapi.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record TransactionResponse(Long id, String type, Long fromAccountId, Long toAccountId,
                                  BigDecimal amount, String currency, String status,
                                  String idempotencyKey, Instant createdAt) {
}