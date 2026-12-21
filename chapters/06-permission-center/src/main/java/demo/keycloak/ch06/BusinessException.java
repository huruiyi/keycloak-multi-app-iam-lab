package demo.keycloak.ch06;

final class BusinessException extends RuntimeException {
    enum Kind {
        MISSING,
        LOGIN_REQUIRED,
        DENIED,
        UPSTREAM,
        CONFLICT,
        INVALID
    }

    final Kind kind;

    BusinessException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }

    BusinessException(Kind kind, String message, Throwable cause) {
        super(message, cause);
        this.kind = kind;
    }
}
