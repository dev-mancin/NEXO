package com.nexo.app.models;

public class AuthRequest {
    public final String email;
    public final String password;

    public AuthRequest(String email, String password) {
        this.email = email;
        this.password = password;
    }
}
