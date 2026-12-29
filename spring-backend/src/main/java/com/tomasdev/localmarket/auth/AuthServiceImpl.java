package com.tomasdev.localmarket.auth;

import com.tomasdev.localmarket.auth.dto.LogInCredentialsDTO;
import com.tomasdev.localmarket.exceptions.UnauthorizedException;
import com.tomasdev.localmarket.exceptions.WrongCredentialsException;
import com.tomasdev.localmarket.security.jwt.JwtResponseDTO;
import com.tomasdev.localmarket.security.jwt.JwtService;
import com.tomasdev.localmarket.security.jwt.VerifiedToken;
import com.tomasdev.localmarket.auth.dto.UserRegisterDTO;
import com.tomasdev.localmarket.users.User;
import com.tomasdev.localmarket.users.UserRepository;
import com.tomasdev.localmarket.users.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserService userService;
    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;

    public JwtResponseDTO registerUser(UserRegisterDTO customerDTO) {
        User user = userService.register(customerDTO);
        return jwtService.grantAccess(user);
    }

    public JwtResponseDTO logIn(LogInCredentialsDTO credentials) {

        User user = userRepository.findByEmail(credentials.getEmail()).orElseThrow(WrongCredentialsException::new);

        if (!passwordEncoder.matches(credentials.getPassword(), user.getPassword())) {
            throw new WrongCredentialsException();
        }

        if (!user.hasActiveStatus()) {
            throw new UnauthorizedException("La cuenta está deshabilitada.");
        }

        return jwtService.grantAccess(user);
    }

    public void signOut(String accessToken, String refreshToken) {
        String userId = jwtService.verifyAccessToken(accessToken).userId();

        if (refreshToken != null) {
            if (!userId.equals(jwtService.verifyRefreshToken(refreshToken).userId())) {
                throw new UnauthorizedException("Los tokens no pertenecen al mismo usuario.");
            }
            jwtService.revokeToken(refreshToken);
        }

        jwtService.revokeToken(accessToken);
    }

    public JwtResponseDTO refreshAccessToken(String refreshToken) {
        VerifiedToken token = jwtService.verifyRefreshToken(refreshToken);
        User user = userRepository.findById(token.userId())
                .filter(token::isValidFor)
                .orElseThrow(() -> new UnauthorizedException("La sesión ya no es válida."));

        // Cada token de refresco se usa una sola vez
        jwtService.revokeToken(refreshToken);
        return jwtService.grantAccess(user);
    }
}
