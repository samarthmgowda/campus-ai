package com.campusconnect.campus_ai.service;

import com.campusconnect.campus_ai.entity.User;
import com.campusconnect.campus_ai.entity.enums.UserRole;
import com.campusconnect.campus_ai.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * Prototype compatibility filter: reads the X-Demo-User header and authenticates
 * as that user without requiring a JWT token.
 *
 * This allows the old prototype flow (used in Thunder Client, manual testing)
 * to work alongside the new JWT-based auth. It runs BEFORE JwtAuthFilter so
 * a valid JWT takes precedence if both are present.
 *
 * ONLY active when the "dev" profile is active — removed in production.
 */
@Component
@Profile("dev")
@Order(50) // Runs before JwtAuthFilter (100)
public class DemoUserFilter extends OncePerRequestFilter {

    private final UserRepository userRepository;

    public DemoUserFilter(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {

        // Check if SecurityContext already has authentication (from JwtAuthFilter)
        if (SecurityContextHolder.getContext().getAuthentication() != null
                && SecurityContextHolder.getContext().getAuthentication().isAuthenticated()) {
            filterChain.doFilter(request, response);
            return;
        }

        String demoUserHeader = request.getHeader("X-Demo-User");
        if (demoUserHeader != null && !demoUserHeader.isBlank()) {
            try {
                Long userId = Long.valueOf(demoUserHeader.trim());
                Optional<User> userOpt = userRepository.findById(userId);
                if (userOpt.isPresent()) {
                    User user = userOpt.get();
                    if (user.isEnabled()) {
                        CurrentUser principal = new CurrentUser(
                                user.getId(),
                                user.getProfileId(),
                                user.getRole(),
                                user.getEmail()
                        );
                        var auth = new UsernamePasswordAuthenticationToken(
                                principal,
                                null,
                                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))
                        );
                        SecurityContextHolder.getContext().setAuthentication(auth);
                    }
                }
            } catch (NumberFormatException ignored) {
                // Invalid header value - let it fall through to normal auth
            }
        }

        filterChain.doFilter(request, response);
    }
}