package demo.keycloak.ch07;

final class BusinessException extends RuntimeException {
    enum Kind {
        DENIED
    }

    final Kind kind;

    BusinessException(Kind kind, String message) {
        super(message);
        this.kind = kind;
    }
}
