package com.sep.userservice.user;

public record UserResponse(Long id, String email, String firstName, String lastName, int minutesBeforeExpiry) {

    public static UserResponse from(AppUser user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getFirstName(), user.getLastName(),
                user.getMinutesBeforeExpiry());
    }
}
