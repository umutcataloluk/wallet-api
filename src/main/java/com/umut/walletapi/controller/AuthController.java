package com.umut.walletapi.controller;

import com.umut.walletapi.dto.LoginRequest;
import com.umut.walletapi.dto.RegisterRequest;
import com.umut.walletapi.dto.TokenResponse;
import com.umut.walletapi.dto.UserResponse;
import com.umut.walletapi.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }
}