package com.tomasdev.localmarket.security.jwt;

import com.auth0.jwt.exceptions.JWTVerificationException;
import com.tomasdev.localmarket.exceptions.UnauthorizedException;
import com.tomasdev.localmarket.security.AuthenticatedUser;
import com.tomasdev.localmarket.users.User;
import com.tomasdev.localmarket.users.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.io.IOException;
import java.util.List;

@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final HandlerExceptionResolver resolver;

    // Los endpoints de autenticación validan sus propios tokens (el de refresco no es válido aquí)
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().startsWith(request.getContextPath() + "/api/v1/auth/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);

        // Si no hay jwt, dejamos pasar para validar endpoints publicos
        if (header == null) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            authenticate(JwtService.fromHeader(header));
        } catch (UnauthorizedException | JWTVerificationException e) {
            resolver.resolveException(request, response, null, e);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private void authenticate(String jwt) {
        VerifiedToken token = jwtService.verifyAccessToken(jwt);
        User user = userRepository.findById(token.userId())
                .filter(token::isValidFor)
                .orElseThrow(() -> new UnauthorizedException("La sesión ya no es válida."));

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(
                AuthenticatedUser.from(user), null, List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole()))));
        SecurityContextHolder.setContext(context);
    }
}
