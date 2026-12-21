package com.example.appb.service;

import com.example.appb.config.OAuth2LoginSuccessHandler.Identity;

import lombok.RequiredArgsConstructor;

import org.springframework.security.core.session.SessionRegistry;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LogoutService {
    private final SessionRegistry sessions;

    public void expire(String subject, String sid) {
        for (Object principal : sessions.getAllPrincipals()) {
            if (principal instanceof Identity identity
                    && sid != null
                    && sid.equals(identity.sid())
                    && (subject == null || subject.equals(identity.subject()))) {
                sessions.getAllSessions(identity, false).forEach(session -> session.expireNow());
            }
        }
    }
}
