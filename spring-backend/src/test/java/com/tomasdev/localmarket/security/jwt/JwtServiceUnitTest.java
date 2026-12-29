package com.tomasdev.localmarket.security.jwt;

import com.auth0.jwt.exceptions.JWTVerificationException;
import com.tomasdev.localmarket.exceptions.UnauthorizedException;
import com.tomasdev.localmarket.users.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JwtServiceUnitTest {

    private final TokenBlacklistRepository blacklist = mock(TokenBlacklistRepository.class);
    private final JwtService service = new JwtService(blacklist);
    private final User user = new User();

    @BeforeEach
    void setUp() {
        user.setId("user-id");
        ReflectionTestUtils.setField(service, "secretKey", "secret");
        ReflectionTestUtils.setField(service, "accessTokenExpiration", 60_000L);
        ReflectionTestUtils.setField(service, "refreshTokenExpiration", 60_000L);
    }

    @Test
    void issuedTokensIdentifyTheUser() {
        JwtResponseDTO tokens = service.grantAccess(user);
        assertThat(service.verifyAccessToken(tokens.getAccessToken()).userId()).isEqualTo("user-id");
        assertThat(service.verifyRefreshToken(tokens.getRefreshToken()).userId()).isEqualTo("user-id");
    }

    @Test
    void tokensIssuedTogetherAreDifferent() {
        assertThat(service.grantAccess(user).getAccessToken()).isNotEqualTo(service.grantAccess(user).getAccessToken());
    }

    @Test
    void rejectsExpiredAndRevokedTokens() {
        String token = service.grantAccess(user).getAccessToken();
        when(blacklist.existsByTokenHash(anyString())).thenReturn(true);
        assertThatThrownBy(() -> service.verifyAccessToken(token)).isInstanceOf(UnauthorizedException.class);

        ReflectionTestUtils.setField(service, "accessTokenExpiration", -60_000L);
        String expired = service.grantAccess(user).getAccessToken();
        assertThatThrownBy(() -> service.verifyAccessToken(expired)).isInstanceOf(JWTVerificationException.class);
    }

    @Test
    void readsOnlyBearerHeaders() {
        assertThat(JwtService.fromHeader("Bearer abc")).isEqualTo("abc");
        assertThatThrownBy(() -> JwtService.fromHeader("abc")).isInstanceOf(UnauthorizedException.class);
        assertThatThrownBy(() -> JwtService.fromHeader(null)).isInstanceOf(UnauthorizedException.class);
    }
}
