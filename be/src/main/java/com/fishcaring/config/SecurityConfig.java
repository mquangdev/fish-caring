package com.fishcaring.config;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.ObjectMapper;

/** Stateless security: Bearer JWT (HS256) for every route except the public auth routes and health. */
@Configuration
public class SecurityConfig {

    /** Routes anyone may call without a token. */
    private static final String[] PUBLIC_POST_PATHS = {
            "/api/auth/register", "/api/auth/login", "/api/auth/forgot-password", "/api/auth/reset-password"};

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   RestAuthenticationEntryPoint entryPoint,
                                                   RestAccessDeniedHandler accessDeniedHandler,
                                                   ObjectMapper objectMapper,
                                                   @Value("${app.rate-limit.enabled:true}") boolean rateLimitEnabled,
                                                   @Value("${app.rate-limit.max-attempts:20}") int maxAttempts,
                                                   @Value("${app.rate-limit.window-minutes:15}") int windowMinutes)
            throws Exception {
        if (rateLimitEnabled) {
            http.addFilterBefore(new AuthRateLimitFilter(objectMapper, maxAttempts,
                    Duration.ofMinutes(windowMinutes), System::nanoTime), BearerTokenAuthenticationFilter.class);
        }
        http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .oauth2ResourceServer(o -> o
                        .bearerTokenResolver(publicRoutesIgnoreTokens())
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler)
                        .jwt(Customizer.withDefaults()))
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(HttpMethod.POST, PUBLIC_POST_PATHS).permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .anyRequest().authenticated());
        return http.build();
    }

    /**
     * These routes are public, so an old or expired token a client still sends must not make
     * them fail with 401: the Authorization header is ignored on them.
     */
    private static BearerTokenResolver publicRoutesIgnoreTokens() {
        DefaultBearerTokenResolver delegate = new DefaultBearerTokenResolver();
        return request -> {
            String path = request.getRequestURI();
            boolean publicRoute = HttpMethod.POST.matches(request.getMethod())
                    && Arrays.asList(PUBLIC_POST_PATHS).contains(path);
            return publicRoute ? null : delegate.resolve(request);
        };
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(AppProperties props) {
        CorsConfiguration config = new CorsConfiguration();
        // one origin, or several separated by commas (localhost and a phone on the same Wi-Fi in development)
        config.setAllowedOrigins(Arrays.stream(props.corsAllowedOrigin().split(","))
                .map(String::trim)
                .filter(origin -> !origin.isEmpty())
                .toList());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
