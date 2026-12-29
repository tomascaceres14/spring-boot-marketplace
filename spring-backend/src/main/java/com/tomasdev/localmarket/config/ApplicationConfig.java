package com.tomasdev.localmarket.config;

import com.tomasdev.localmarket.security.jwt.JwtAuthFilter;
import com.tomasdev.localmarket.security.jwt.JwtService;
import com.tomasdev.localmarket.users.UserRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Clase de configuración para la creación de Beans a utilizar
 */
@Configuration
public class ApplicationConfig {

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final HandlerExceptionResolver resolver;

    public ApplicationConfig(JwtService jwtService, UserRepository userRepository, @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.resolver = resolver;
    }

    /**
     * Bean de Password Encoder para inyeccion
     * @return Implemetación BCryptPasswordEncoder
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Bean de JwtAuthFilter para inyeccion
     * @return Implementación JwtAuthFilter
     */
    @Bean
    public JwtAuthFilter jwtAuthFilter() {
        return new JwtAuthFilter(jwtService, userRepository, resolver);
    }

    /**
     * Evita que Spring Boot registre el filtro también fuera de la cadena de seguridad
     */
    @Bean
    public FilterRegistrationBean<JwtAuthFilter> jwtAuthFilterRegistration(JwtAuthFilter jwtAuthFilter) {
        FilterRegistrationBean<JwtAuthFilter> registration = new FilterRegistrationBean<>(jwtAuthFilter);
        registration.setEnabled(false);
        return registration;
    }
}