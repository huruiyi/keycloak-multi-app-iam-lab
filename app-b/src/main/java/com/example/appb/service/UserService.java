package com.example.appb.service;

import com.example.appb.dto.RegistrationRequest;

public interface UserService {
    void register(RegistrationRequest request);
    void register(RegistrationRequest request, java.util.UUID key);
    String registrationStatus(java.util.UUID key);
}
