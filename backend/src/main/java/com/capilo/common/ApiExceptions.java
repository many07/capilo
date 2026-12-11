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

    /** 409: a business rule prevents the operation (slot unavailable, quota full, state). */
    public static class BusinessRule extends RuntimeException {
        public BusinessRule(String message) {
            super(message);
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

    public static InvalidInput invalid(String field, String message) {
        return new InvalidInput(field, message);
    }

    public static BusinessRule rule(String message) {
        return new BusinessRule(message);
    }

    public static NotFound notFound(String message) {
        return new NotFound(message);
    }
}
