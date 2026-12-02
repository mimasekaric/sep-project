package com.sep.parkingservice.session;

/**
 * Status of a parking session. Extend when the extension rules are implemented.
 */
public enum SessionStatus {
    ACTIVE, EXTENSION_IN_PROGRESS, EXPIRED
}
