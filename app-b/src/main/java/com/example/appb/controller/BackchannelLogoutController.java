package com.example.appb.controller;

import com.example.appb.service.LogoutService;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class BackchannelLogoutController {
    private final LogoutService sessions;
    private final JwtDecoder decoder;

    @PostMapping("/logout/connect/back-channel/keycloak")
    public ResponseEntity<String> backchannelLogout(@RequestParam("logout_token") String token) {
        try {
            var jwt = decoder.decode(token);
            sessions.expire(jwt.getSubject(), jwt.getClaimAsString("sid"));
            return ResponseEntity.ok("Logout successful");
        } catch (JwtException invalid) {
            return ResponseEntity.badRequest().body("Invalid logout notification");
        }
    }
}
