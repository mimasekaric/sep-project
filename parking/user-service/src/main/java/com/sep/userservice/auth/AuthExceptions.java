package com.sep.userservice.auth;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/**
 * Errors of registration and login, returned as RFC 9457 problem details.
 */
public final class AuthExceptions {

    private AuthExceptions() {
    }

    private static ProblemDetail problem(HttpStatus status, String type, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setType(URI.create("urn:parking:error:" + type));
        return problem;
    }

    public static class EmailAlreadyRegisteredException extends ErrorResponseException {
        public EmailAlreadyRegisteredException() {
            super(HttpStatus.CONFLICT, problem(HttpStatus.CONFLICT, "email-taken",
                    "An account with this email already exists"), null);
        }
    }

    /** Same message for an unknown email and a wrong password, so accounts cannot be discovered. */
    public static class InvalidCredentialsException extends ErrorResponseException {
        public InvalidCredentialsException() {
            super(HttpStatus.UNAUTHORIZED, problem(HttpStatus.UNAUTHORIZED, "invalid-credentials",
                    "Invalid email or password"), null);
        }
    }

    public static class AccountLockedException extends ErrorResponseException {
        public AccountLockedException(long minutesLeft) {
            super(HttpStatus.LOCKED, problem(HttpStatus.LOCKED, "account-locked",
                    "Too many failed logins. Try again in " + minutesLeft + " min"), null);
        }
    }
}
