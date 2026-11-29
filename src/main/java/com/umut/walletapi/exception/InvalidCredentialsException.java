package com.umut.walletapi.exception;

public class InvalidCredentialsException extends RuntimeException {
    public InvalidCredentialsException() {
        super("E-posta veya şifre hatalı.");
    }
}