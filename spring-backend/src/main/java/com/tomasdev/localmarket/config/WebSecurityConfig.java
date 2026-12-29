package com.tomasdev.localmarket.config;

import com.tomasdev.localmarket.exceptions.CustomAccessDeniedHandler;
import com.tomasdev.localmarket.exceptions.AuthEntryPoint;
import com.tomasdev.localmarket.security.jwt.JwtAuthFilter;
import com.tomasdev.localmarket.security.Roles;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.security.servlet.PathRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Clase que configura lo relacionado a las peticiones HTTP
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class WebSecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final AuthEntryPoint authEntryPoint;
    private final CustomAccessDeniedHandler accessDeniedHandler;
    @Value("${spring.h2.console.enabled:false}")
    private boolean h2ConsoleEnabled;

    /**
     * Configura la seguridad de las peticiones HTTP
     */
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(sessionManagement -> sessionManagement.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(exception -> exception.accessDeniedHandler(accessDeniedHandler)
                                .authenticationEntryPoint(authEntryPoint))
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(requests -> {
                    if (h2ConsoleEnabled) {
                        requests.requestMatchers(PathRequest.toH2Console()).permitAll();
                    }
                    requests
                            .requestMatchers("/api/v1/auth/**", "/api/v1/home/**", "/error",
                                    "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").permitAll()
                            .requestMatchers("/api/v1/admin/**").hasRole(Roles.ADMIN)
                            .requestMatchers("/api/v1/users/**").hasAnyRole(Roles.USER, Roles.OWNER, Roles.ADMIN)
                            // Crear un shop convierte al usuario en OWNER, y solo puede tener uno
                            .requestMatchers(HttpMethod.POST, "/api/v1/shops").hasRole(Roles.USER)
                            .requestMatchers("/api/v1/shops/**").hasRole(Roles.OWNER)
                            .requestMatchers("/api/v1/professionals/**").hasAnyRole(Roles.USER, Roles.OWNER)
                            .anyRequest().denyAll();
                })
                .headers(headers -> headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin));

        return http.build();
    }
}