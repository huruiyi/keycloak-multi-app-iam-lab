package com.example.appa.service;

import com.example.appa.dto.RegistrationRequest;

public interface UserService {
    void register(RegistrationRequest request);
    void register(RegistrationRequest request, java.util.UUID key);
    String registrationStatus(java.util.UUID key);
}
