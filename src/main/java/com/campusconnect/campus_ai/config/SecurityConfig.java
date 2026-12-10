
package com.campusconnect.campus_ai.config;

import com.campusconnect.campus_ai.repository.UserRepository;
import com.campusconnect.campus_ai.service.DemoUserFilter;
import com.campusconnect.campus_ai.service.JwtAuthFilter;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;
import java.util.List;
import java.util.Set;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;
    private final DemoUserFilter demoUserFilter;

    public SecurityConfig(
            JwtAuthFilter jwtAuthFilter,
            @org.springframework.beans.factory.annotation.Autowired(required = false) DemoUserFilter demoUserFilter) {

        this.jwtAuthFilter = jwtAuthFilter;
        this.demoUserFilter = demoUserFilter;
    }

    private static final Set<String> SPA_PAGE_PATHS = Set.of(
            "/", "/home", "/chat", "/chat/full", "/search", "/reviews",
            "/roadmaps", "/referrals", "/documents", "/projects", "/events",
            "/community", "/messages", "/notifications", "/mentorship",
            "/recruiter", "/admin", "/analytics", "/profile", "/settings",
            "/login", "/dashboard", "/dashboard/alumni",
            "/dashboard/recruiter", "/skills-graph", "/eval",
            "/connect", "/team-requests", "/placement-training"
    );

    private static boolean isSpaPageLoad(HttpServletRequest request) {

        if (!"GET".equalsIgnoreCase(request.getMethod())) {
            return false;
        }

        String accept = request.getHeader("Accept");

        if (accept == null || !accept.contains("text/html")) {
            return false;
        }

        String path = request.getRequestURI();

        return SPA_PAGE_PATHS.contains(path)
                || path.startsWith("/events/")
                || path.startsWith("/profiles/");
    }

    private static void writeJson(
            HttpServletResponse response,
            int status,
            String message) throws IOException {

        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");

        response.getWriter().write(
                "{\"status\":" + status
                        + ",\"error\":\"" +
                        HttpStatus.valueOf(status).getReasonPhrase()
                        + "\",\"message\":\"" + message + "\"}"
        );
    }

    @Bean
    public AuthenticationEntryPoint authenticationEntryPoint() {

        return (request, response, authException) ->
                writeJson(
                        response,
                        HttpServletResponse.SC_UNAUTHORIZED,
                        "Not signed in. Please sign in again."
                );
    }

    @Bean
    public AccessDeniedHandler accessDeniedHandler() {

        return (request, response, accessDeniedException) ->
                writeJson(
                        response,
                        HttpServletResponse.SC_FORBIDDEN,
                        "Your account does not have access to this area."
                );
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        http
            .csrf(AbstractHttpConfigurer::disable)

            .sessionManagement(session ->
                    session.sessionCreationPolicy(
                            SessionCreationPolicy.STATELESS
                    )
            )

            .exceptionHandling(exception ->
                    exception
                            .authenticationEntryPoint(authenticationEntryPoint())
                            .accessDeniedHandler(accessDeniedHandler())
            )

            .authorizeHttpRequests(auth -> auth

                .requestMatchers("/auth/**").permitAll()

                .requestMatchers("/health").permitAll()

                .requestMatchers("/demo/users").permitAll()

                .requestMatchers(
                        "/", "/index.html", "/favicon.svg",
                        "/favicon.ico", "/*.png", "/*.svg",
                        "/assets/**", "/static/**"
                ).permitAll()

                .requestMatchers(SecurityConfig::isSpaPageLoad).permitAll()

                .requestMatchers("/admin/**").hasRole("ADMIN")

                .requestMatchers("/documents/**").hasRole("ADMIN")

                .requestMatchers("/events/admin/**").hasRole("ADMIN")

                .requestMatchers("/reports/**")
                        .hasAnyRole("ADMIN", "STUDENT")

                .requestMatchers("/eval/**").hasRole("ADMIN")

                .requestMatchers("/evaluation/**").hasRole("ADMIN")

                .requestMatchers("/submissions/**").hasRole("ADMIN")

                .requestMatchers("/analytics/**").hasRole("ADMIN")

                .anyRequest().authenticated()
            )

            .addFilterBefore(
                    jwtAuthFilter,
                    UsernamePasswordAuthenticationFilter.class
            );

        if (demoUserFilter != null) {
            http.addFilterBefore(
                    demoUserFilter,
                    JwtAuthFilter.class
            );
        }

        // CORS for frontend (Vite dev server on 5173)
        http.cors(cors -> cors.configurationSource(corsConfigurationSource()));

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of("http://localhost:5173", "http://127.0.0.1:5173"));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
