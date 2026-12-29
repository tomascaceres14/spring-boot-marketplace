package com.tomasdev.localmarket.security.jwt;

import com.tomasdev.localmarket.users.User;

/**
 * Datos de un token ya verificado (firma, expiración, tipo y revocación)
 */
public record VerifiedToken(String userId, int version) {

    /**
     * El usuario sigue activo y no ha cambiado su contraseña desde que se emitió el token
     */
    public boolean isValidFor(User user) {
        return user.hasActiveStatus() && user.getTokenVersion() == version;
    }
}
