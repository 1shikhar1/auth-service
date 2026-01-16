package com.concept.authservice.service;

import com.concept.authservice.model.User;

import java.util.Optional;
import java.util.UUID;

public interface UserService {

    // Create a new user
    User createUser(User user);

    // Find user by ID
    Optional<User> getUserById(UUID id);

    // Find user by email
    Optional<User> getUserByEmail(String email);

    // Update user status (active/inactive)
    User updateUserStatus(UUID id, boolean isActive);

    // Update verification status
    User verifyUser(UUID id);

    // Delete user
    void deleteUser(UUID id);
}

