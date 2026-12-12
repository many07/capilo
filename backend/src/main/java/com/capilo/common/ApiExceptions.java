package com.capilo.common;

/** Exceptions the API turns into Spanish error responses (see ApiExceptionMappers). */
public final class ApiExceptions {

    private ApiExceptions() {
    }

    /** 400: invalid input; {@code field} tells the UI which input to highlight. */
    public static class InvalidInput extends RuntimeException {
        public final String field;

        public InvalidInput(String field, String message) {
            super(message);
            this.field = field;
        }
    }

    /**
     * 409: a business rule prevents the operation (slot unavailable, quota full, state).
     * {@code field}, when present, names the input already in use (spec 004, research §2).
     */
    public static class BusinessRule extends RuntimeException {
        public final String field;

        public BusinessRule(String message) {
            this(message, null);
        }

        public BusinessRule(String message, String field) {
            super(message);
            this.field = field;
        }
    }

    /** 404: does not exist, or does not belong to the business being managed. */
    public static class NotFound extends RuntimeException {
        public NotFound(String message) {
            super(message);
        }
    }

    /** 403: authenticated but not allowed. */
    public static class AccessDenied extends RuntimeException {
        public AccessDenied() {
            super("No tienes permiso para realizar esta acción.");
        }
    }

    /** 503: a dependency (the email server) failed; the person can retry. */
    public static class Unavailable extends RuntimeException {
        public Unavailable(String message) {
            super(message);
        }
    }

    /** 429: the person must wait before asking again (a new code every 60 seconds). */
    public static class TooSoon extends RuntimeException {
        public TooSoon(String message) {
            super(message);
        }
    }

    public static InvalidInput invalid(String field, String message) {
        return new InvalidInput(field, message);
    }

    public static BusinessRule rule(String message) {
        return new BusinessRule(message);
    }

    public static BusinessRule taken(String field, String message) {
        return new BusinessRule(message, field);
    }

    public static NotFound notFound(String message) {
        return new NotFound(message);
    }
}
