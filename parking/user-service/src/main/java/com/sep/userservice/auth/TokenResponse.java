package com.sep.userservice.auth;

/**
 * @param expiresIn how long the token is valid, in seconds
 */
public record TokenResponse(String accessToken, String tokenType, long expiresIn) {
}
