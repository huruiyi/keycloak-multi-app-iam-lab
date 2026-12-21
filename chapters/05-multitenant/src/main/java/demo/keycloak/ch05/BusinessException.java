package demo.keycloak.ch05;

final class BusinessException extends RuntimeException {
    enum Kind {
        MISSING,
        DENIED,
        INVALID
    }

    final Kind kind;

    BusinessException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }
}
