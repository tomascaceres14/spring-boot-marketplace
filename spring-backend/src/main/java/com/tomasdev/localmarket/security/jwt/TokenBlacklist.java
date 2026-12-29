package com.tomasdev.localmarket.security.jwt;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import lombok.*;

@Entity
@ToString
@Getter @Setter
@NoArgsConstructor
@AllArgsConstructor
public class TokenBlacklist {

    @Id
    @GeneratedValue
    private Long id;
    // SHA-256 del token, para no guardar credenciales
    @Column(length = 64, unique = true, nullable = false)
    private String tokenHash;

}
