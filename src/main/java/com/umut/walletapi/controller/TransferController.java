package com.umut.walletapi.controller;

import com.umut.walletapi.dto.DepositRequest;
import com.umut.walletapi.dto.TransactionResponse;
import com.umut.walletapi.dto.TransferRequest;
import com.umut.walletapi.service.TransferService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @PostMapping("/deposits")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse deposit(@RequestHeader("Idempotency-Key") String idempotencyKey,
                                       @Valid @RequestBody DepositRequest request) {
        return transferService.deposit(request, idempotencyKey);
    }

    @PostMapping("/transfers")
    @ResponseStatus(HttpStatus.CREATED)
    public TransactionResponse transfer(@RequestHeader("Idempotency-Key") String idempotencyKey,
                                        @Valid @RequestBody TransferRequest request) {
        return transferService.transfer(request, idempotencyKey);
    }
}