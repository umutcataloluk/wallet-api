package com.umut.walletapi.service;

import com.umut.walletapi.dto.LoginRequest;
import com.umut.walletapi.dto.RegisterRequest;
import com.umut.walletapi.dto.TokenResponse;
import com.umut.walletapi.dto.UserResponse;
import com.umut.walletapi.entity.User;
import com.umut.walletapi.exception.EmailAlreadyExistsException;
import com.umut.walletapi.exception.InvalidCredentialsException;
import com.umut.walletapi.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, TokenService tokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    public UserResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new EmailAlreadyExistsException("Bu e-posta zaten kayıtlı: " + request.email());
        }
        String hash = passwordEncoder.encode(request.password());
        User user = userRepository.save(new User(request.fullName(), request.email(), hash));
        return new UserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getCreatedAt());
    }

    public TokenResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .filter(u -> u.getPasswordHash() != null)
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(InvalidCredentialsException::new);
        return tokenService.issue(user);
    }
}