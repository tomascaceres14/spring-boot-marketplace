package com.tomasdev.localmarket.auth;

import com.tomasdev.localmarket.auth.dto.LogInCredentialsDTO;
import com.tomasdev.localmarket.auth.dto.LogoutDTO;
import com.tomasdev.localmarket.security.jwt.JwtResponseDTO;
import com.tomasdev.localmarket.security.jwt.JwtService;
import com.tomasdev.localmarket.auth.dto.UserRegisterDTO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService service;

    @PostMapping("/register")
    public ResponseEntity<JwtResponseDTO> registerUser(@RequestBody @Valid UserRegisterDTO userDTO) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.registerUser(userDTO));
    }

    @PostMapping(path = "/login")
    public ResponseEntity<JwtResponseDTO> logIn(@RequestBody @Valid LogInCredentialsDTO credentials) {
        return ResponseEntity.ok(service.logIn(credentials));
    }

    @PostMapping(path = "/logout")
    public ResponseEntity<String> logOut(@RequestHeader(name = HttpHeaders.AUTHORIZATION) String header,
                                         @RequestBody(required = false) LogoutDTO body) {
        service.signOut(JwtService.fromHeader(header), body == null ? null : body.getRefreshToken());
        return ResponseEntity.status(HttpStatus.RESET_CONTENT).body("Signed out");
    }

    @PostMapping("/refresh-token")
    public ResponseEntity<JwtResponseDTO> refreshAccessToken(@RequestHeader(name = HttpHeaders.AUTHORIZATION) String header) {
        return ResponseEntity.ok(service.refreshAccessToken(JwtService.fromHeader(header)));
    }
}
