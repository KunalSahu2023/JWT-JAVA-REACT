package com.secure.backend_JWT.auth;

import com.secure.backend_JWT.user.UserResponse;

public record AuthResponse(String accessToken, String tokenType, long expiresInMs, UserResponse user){

    public static AuthResponse bearer(String accessToken, long expiresInMs, UserResponse user){
        return new AuthResponse(accessToken, "Bearer", expiresInMs, user);
    }
}
