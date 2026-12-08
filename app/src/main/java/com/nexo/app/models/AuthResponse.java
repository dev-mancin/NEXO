package com.nexo.app.models;

import com.google.gson.annotations.SerializedName;

/** Respuesta de /auth/v1/token (login y refresh). */
public class AuthResponse {
    @SerializedName("access_token") public String accessToken;
    @SerializedName("refresh_token") public String refreshToken;
    @SerializedName("expires_in") public long expiresIn;
    public User user;

    public static class User {
        public String id;
        public String email;
    }
}
