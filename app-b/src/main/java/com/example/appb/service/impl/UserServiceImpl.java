package com.example.appb.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.appb.dto.RegistrationRequest;
import com.example.appb.mapper.UserMapper;
import com.example.appb.model.User;
import com.example.appb.service.KeycloakService;
import com.example.appb.service.UserService;

import lombok.RequiredArgsConstructor;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
    private final UserMapper userMapper;
    private final KeycloakService keycloakService;
    private final BCryptPasswordEncoder passwordEncoder;
    private final TransactionTemplate transactions;

    @Override
    public void register(RegistrationRequest request) {
        if (!request.valid()) {
            throw new IllegalArgumentException("注册信息无效");
        }
        if (userMapper.exists(
                Wrappers.<User>lambdaQuery()
                        .eq(User::getUsername, request.username())
                        .or()
                        .eq(User::getEmail, request.email()))) {
            throw new DuplicateKeyException("用户已存在");
        }
        User user = new User();
        user.setUsername(request.username());
        user.setEmail(request.email());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setKeycloakUserId(
                keycloakService.createKeycloakUser(
                        request.username(), request.email(), request.password()));
        transactions.executeWithoutResult(
                status -> {
                    if (userMapper.insert(user) != 1) {
                        throw new IllegalStateException("用户关联失败");
                    }
                });
    }
}
