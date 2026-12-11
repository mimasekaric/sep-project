package com.sep.clientservice.auth;

/**
 * Where a user is in the login. Each step gets a token that allows only that step's endpoint:
 * password ({@code /login}) -> [{@link #PASSWORD_CHANGE}] -> {@link #MFA_SETUP} or {@link #MFA_VERIFY}
 * -> {@link #AUTHENTICATED} (role token). A password alone never gives access to the dashboard (PCI DSS 8.4).
 */
public enum AuthStep {
    /** First login of a client or after a password reset (spec). */
    PASSWORD_CHANGE,
    /** No Authenticator app paired yet: show the QR code and confirm it with a code. */
    MFA_SETUP,
    /** Enter the code from the Authenticator app. */
    MFA_VERIFY,
    AUTHENTICATED
}
