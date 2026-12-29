package com.tomasdev.localmarket.security.jwt;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.tomasdev.localmarket.exceptions.UnauthorizedException;
import com.tomasdev.localmarket.users.User;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Date;
import java.util.HexFormat;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class JwtService {

    private static final String BEARER = "Bearer ";
    private static final String TYPE = "type";
    private static final String USER_ID = "userId";
    private static final String VERSION = "version";
    private static final String ACCESS = "access";
    private static final String REFRESH = "refresh";

    private final TokenBlacklistRepository blacklistRepository;
    @Value("${application.security.jwt.secret-key}")
    private String secretKey;
    @Value("${application.security.jwt.expiration}")
    private long accessTokenExpiration;
    @Value("${application.security.jwt.refresh-token.expiration}")
    private long refreshTokenExpiration;

    /**
     * Extrae el token de un header con formato "Bearer token"
     */
    public static String fromHeader(String header) {
        if (header == null || !header.startsWith(BEARER)) {
            throw new UnauthorizedException("Formato de token inválido.");
        }
        return header.substring(BEARER.length());
    }

    public JwtResponseDTO grantAccess(User user) {
        return new JwtResponseDTO(
                buildToken(user, ACCESS, accessTokenExpiration),
                buildToken(user, REFRESH, refreshTokenExpiration));
    }

    /**
     * Valida un token de acceso. Falta comprobarlo contra su usuario con {@link VerifiedToken#isValidFor}
     */
    public VerifiedToken verifyAccessToken(String jwt) {
        return verify(jwt, ACCESS);
    }

    /**
     * Valida un token de refresco. Falta comprobarlo contra su usuario con {@link VerifiedToken#isValidFor}
     */
    public VerifiedToken verifyRefreshToken(String jwt) {
        return verify(jwt, REFRESH);
    }

    public void revokeToken(String jwt) {
        try {
            blacklistRepository.save(new TokenBlacklist(null, hash(jwt)));
        } catch (DataIntegrityViolationException e) {
            // Otra petición simultánea ya lo revocó
            throw new UnauthorizedException("Token expirado/revocado.");
        }
    }

    // El rol y el nombre son informativos para el cliente: los permisos se leen siempre de la base de datos
    private String buildToken(User user, String type, long expirationTime) {
        long now = System.currentTimeMillis();
        return JWT.create()
                .withJWTId(UUID.randomUUID().toString())
                .withClaim(TYPE, type)
                .withClaim(USER_ID, user.getId())
                .withClaim(VERSION, user.getTokenVersion())
                .withClaim("role", user.getRole())
                .withClaim("username", user.getUsername())
                .withIssuedAt(new Date(now))
                .withExpiresAt(new Date(now + expirationTime))
                .sign(Algorithm.HMAC256(secretKey));
    }

    // Valida firma, expiración, tipo y revocación
    private VerifiedToken verify(String jwt, String type) {
        DecodedJWT decoded = JWT.require(Algorithm.HMAC256(secretKey))
                .withClaim(TYPE, type)
                .withClaimPresence(USER_ID)
                .withClaimPresence(VERSION)
                .build()
                .verify(jwt);

        if (blacklistRepository.existsByTokenHash(hash(jwt))) {
            throw new UnauthorizedException("Token expirado/revocado.");
        }

        return new VerifiedToken(decoded.getClaim(USER_ID).asString(), decoded.getClaim(VERSION).asInt());
    }

    private static String hash(String jwt) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(jwt.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
