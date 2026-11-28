package com.umut.walletapi.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record AccountResponse(Long id, Long userId, String currency, BigDecimal balance,
                              String status, String name, Instant createdAt) {
}