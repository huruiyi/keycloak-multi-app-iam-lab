package com.example.appa.service.impl;

import com.example.appa.dto.RegistrationRequest;
import com.example.appa.service.UserService;
import com.example.appa.service.registration.RegistrationCoordinator;
import com.example.appa.service.registration.RegistrationCoordinator.Conflict;
import com.example.appa.service.registration.RegistrationCoordinator.RegistrationFailure;

import lombok.RequiredArgsConstructor;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Locale;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
    private final RegistrationCoordinator coordinator;
    private final BCryptPasswordEncoder passwordEncoder;

    @Override
    public void register(RegistrationRequest request) {
        register(request, java.util.UUID.randomUUID());
    }

    @Override public String registrationStatus(java.util.UUID key) { return coordinator.status(key); }

    @Override
    public void register(RegistrationRequest request, java.util.UUID key) {
        if (request == null || !request.valid()) {
            throw new IllegalArgumentException("注册信息无效");
        }
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new RegistrationFailure("注册必须在独立事务边界执行");
        }
        try {
            coordinator.register(key, request.username().toLowerCase(Locale.ROOT),
                    request.email().toLowerCase(Locale.ROOT), request.password(),
                    passwordEncoder.encode(request.password()));
        } catch (Conflict conflict) {
            throw new DuplicateKeyException("用户名或邮箱已存在");
        } catch (RegistrationFailure safe) {
            throw safe;
        } catch (RuntimeException failure) {
            throw new RegistrationFailure("注册服务暂不可用，请联系管理员");
        }
    }
}
