package com.example.appa.service;

import com.example.appa.mapper.UserMapper;
import com.example.appa.model.User;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class UserAssociationService {

    @Autowired
    private UserMapper userMapper;

    /**
     * 通过Keycloak用户ID查找本地用户
     */
    public User findUserByKeycloakId(String keycloakUserId) {
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(User::getKeycloakUserId, keycloakUserId);
        return userMapper.selectOne(queryWrapper);
    }

    /**
     * 通过用户名查找本地用户
     */
    public User findUserByUsername(String username) {
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(User::getUsername, username);
        return userMapper.selectOne(queryWrapper);
    }

    /**
     * 检查用户是否已关联
     */
    public boolean isUserAssociated(String keycloakUserId) {
        return findUserByKeycloakId(keycloakUserId) != null;
    }
}
