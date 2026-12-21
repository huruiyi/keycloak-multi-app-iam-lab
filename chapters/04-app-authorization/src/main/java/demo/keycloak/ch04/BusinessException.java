package demo.keycloak.ch04;

final class BusinessException extends RuntimeException {
    enum Kind {
        DENIED,
        MISSING,
        INVALID
    }

    final Kind kind;

    BusinessException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }
}
