package demo.keycloak.ch08;

final class BusinessException extends RuntimeException {
    enum Kind {
        DENIED,
        INVALID,
        LOGIN_REQUIRED,
        UPSTREAM,
        CONFLICT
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
