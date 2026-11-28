package com.umut.walletapi.service;
import com.umut.walletapi.dto.CreateUserRequest;
import com.umut.walletapi.entity.User;

import com.umut.walletapi.dto.UserResponse;
import com.umut.walletapi.exception.EmailAlreadyExistsException;
import com.umut.walletapi.repository.UserRepository;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public List<UserResponse> getAllUsers() {
        return userRepository.findAll().stream()
                .map(user -> new UserResponse(
                        user.getId(),
                        user.getFullName(),
                        user.getEmail(),
                        user.getCreatedAt()))
                .toList();

    }
    public UserResponse createUser(CreateUserRequest request) {

        if (userRepository.existsByEmail(request.email())) {
            throw new EmailAlreadyExistsException(request.email());
        }

        User user = new User(request.fullName(), request.email());
        User saved = userRepository.save(user);
        return new UserResponse(saved.getId(), saved.getFullName(),
                saved.getEmail(), saved.getCreatedAt());
    }

}