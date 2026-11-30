package com.umut.walletapi.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateAccountRequest(
        @NotNull @Pattern(regexp = "[A-Z]{3}") String currency,
        @Size(max = 50) String name
) {
}