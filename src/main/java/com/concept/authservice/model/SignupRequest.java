package com.concept.authservice.model;

public class SignupRequest {
    private String email;
    private String password;

    // Constructors
    public SignupRequest() {}
    public SignupRequest(String email, String password) {
        this.email = email;
        this.password = password;
    }

    // Getters
    public String getEmail() { return email; }
    public String getPassword() { return password; }
}
