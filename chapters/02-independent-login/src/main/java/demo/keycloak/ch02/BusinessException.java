package demo.keycloak.ch02;

final class BusinessException extends RuntimeException {
    enum Kind {
        DENIED,
        MISSING
    }

    final Kind kind;

    BusinessException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }
}
