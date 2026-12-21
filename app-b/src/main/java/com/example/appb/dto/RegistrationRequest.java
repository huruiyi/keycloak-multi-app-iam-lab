package com.example.appb.dto;

public record RegistrationRequest(
        String username, String email, String password, String confirmPassword) {
    public boolean valid() {
        return username != null
                && username.matches("[a-zA-Z0-9_]{3,20}")
                && email != null
                && email.length() <= 100
                && email.matches("[^@\\s]+@[^@\\s]+")
                && password != null
                && password.length() >= 6
                && password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72
                && password.equals(confirmPassword);
    }

    @Override
    public String toString() {
        return "RegistrationRequest[redacted]";
    }
}
