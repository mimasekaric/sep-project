package com.sep.userservice.auth;

/**
 * @param expiresIn lifetime of the token in seconds
 */
public record TokenResponse(String accessToken, String tokenType, long expiresIn) {

    @Override
    public String toString() {
        return "TokenResponse[tokenType=" + tokenType + ", expiresIn=" + expiresIn + "]"; // never print the token
    }
}
