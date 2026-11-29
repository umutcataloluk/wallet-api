package com.umut.walletapi.dto;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Hesap ekstresindeki tek satır.
 * amount: pozitifse hesaba giren, negatifse hesaptan çıkan para.
 * balanceAfter: bu hareketten hemen sonraki bakiye.
 */
public record LedgerEntryResponse(Long id, Long transactionId, BigDecimal amount,
                                  BigDecimal balanceAfter, Instant createdAt) {
}
