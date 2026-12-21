package com.example.appa.config;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.proc.DefaultJOSEObjectTypeVerifier;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import com.nimbusds.jwt.proc.JWTProcessor;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

/** 自定义 JwtDecoder，支持解码 Keycloak 的 logout token (typ=logout+jwt) */
public class LogoutTokenJwtDecoder implements JwtDecoder {

    private final JwtDecoder delegate;
    private final String clientId;

    public LogoutTokenJwtDecoder(String jwkSetUri, String issuer, String clientId) {
        this.clientId = clientId;
        var decoder =
                NimbusJwtDecoder.withJwkSetUri(jwkSetUri)
                        .jwtProcessorCustomizer(this::customizeJwtProcessor)
                        .build();
        decoder.setJwtValidator(
                new org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator<>(
                        new org.springframework.security.oauth2.jwt.JwtTimestampValidator(),
                        new org.springframework.security.oauth2.jwt.JwtIssuerValidator(issuer)));
        this.delegate = decoder;
    }

    private void customizeJwtProcessor(JWTProcessor<SecurityContext> jwtProcessor) {
        if (jwtProcessor instanceof DefaultJWTProcessor) {
            DefaultJWTProcessor<SecurityContext> processor =
                    (DefaultJWTProcessor<SecurityContext>) jwtProcessor;
            // 允许 JWT 和 logout+jwt 类型
            processor.setJWSTypeVerifier(
                    new DefaultJOSEObjectTypeVerifier<>(
                            new JOSEObjectType("JWT"), new JOSEObjectType("logout+jwt")));
        }
    }

    @Override
    public Jwt decode(String token) throws JwtException {
        Jwt jwt = delegate.decode(token);
        validate(jwt, clientId);
        return jwt;
    }

    static void validate(Jwt jwt, String clientId) {
        var now = java.time.Instant.now();
        var events = jwt.getClaims().get("events");
        if (jwt.getAudience() == null
                || !jwt.getAudience().contains(clientId)
                || jwt.getIssuedAt() == null
                || jwt.getIssuedAt().isBefore(now.minusSeconds(300))
                || jwt.getIssuedAt().isAfter(now.plusSeconds(60))
                || !org.springframework.util.StringUtils.hasText(jwt.getId())
                || jwt.hasClaim("nonce")
                || (jwt.hasClaim("sub")
                        && (!(jwt.getClaims().get("sub") instanceof String subject)
                                || subject.isBlank()))
                || !(events instanceof java.util.Map<?, ?> map)
                || !(map.get("http://schemas.openid.net/event/backchannel-logout")
                        instanceof java.util.Map)
                || !(jwt.getClaims().get("sid") instanceof String sid)
                || sid.isBlank()) {
            throw new org.springframework.security.oauth2.jwt.BadJwtException(
                    "Invalid logout notification");
        }
    }
}
