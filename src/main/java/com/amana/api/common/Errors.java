package com.amana.api.common;

/** The exceptions services throw; {@link GlobalExceptionHandler} turns each into an HTTP status. */
public final class Errors {

    private Errors() {}

    /** 404. */
    public static class NotFoundException extends RuntimeException {
        public NotFoundException(String what, Object id) {
            super(what + " " + id + " was not found");
        }
    }

    /** 422: the request is well formed but breaks a business rule, such as hiring a worker who is not listed. */
    public static class BusinessRuleException extends RuntimeException {
        public BusinessRuleException(String message) {
            super(message);
        }
    }

    /** 401 with a message the user can act on, such as an expired Google sign-in. */
    public static class UnauthorizedException extends RuntimeException {
        public UnauthorizedException(String message) {
            super(message);
        }
    }

    /** 409: the thing already exists, such as a second account with the same email. */
    public static class ConflictException extends RuntimeException {
        public ConflictException(String message) {
            super(message);
        }
    }

    /** 503: something Amana depends on, such as the mail server, is not working; trying again later may help. */
    public static class ServiceUnavailableException extends RuntimeException {
        public ServiceUnavailableException(String message) {
            super(message);
        }
    }
}
