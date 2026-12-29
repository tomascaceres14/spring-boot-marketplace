package com.tomasdev.localmarket.auth;

import com.tomasdev.localmarket.auth.dto.LogInCredentialsDTO;
import com.tomasdev.localmarket.security.jwt.JwtResponseDTO;
import com.tomasdev.localmarket.auth.dto.UserRegisterDTO;

public interface AuthService {

    JwtResponseDTO registerUser(UserRegisterDTO customerDTO);

    JwtResponseDTO logIn(LogInCredentialsDTO credentials);

    JwtResponseDTO refreshAccessToken(String refreshToken);
    void signOut(String accessToken, String refreshToken);


}
