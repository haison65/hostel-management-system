package vn.qlpt.shared.web;

import jakarta.servlet.DispatcherType;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Closed by default (NFR-SEC-02): an endpoint that is not listed here belongs to owners. Whose data
 * it returns is decided in the queries (FR-AUTH-04).
 */
@Configuration
public class SecurityConfig {

  private static final String[] OPEN_PAGES = {
    "/actuator/health", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**"
  };

  private static final String[] OPEN_ENDPOINTS = {
    "/api/v1/auth/register",
    "/api/v1/auth/login",
    "/api/v1/auth/refresh",
    "/api/v1/auth/accept-invite",
    "/api/v1/auth/forgot-password",
    "/api/v1/auth/reset-password"
  };

  private static final String[] ANY_ROLE = {"/api/v1/me", "/api/v1/auth/logout"};

  @Bean
  SecurityFilterChain securityFilterChain(
      HttpSecurity http,
      @Qualifier("handlerExceptionResolver") HandlerExceptionResolver exceptionResolver)
      throws Exception {
    // Same error format as the controllers: GlobalExceptionHandler writes the body
    AuthenticationEntryPoint unauthenticated =
        (request, response, ex) -> exceptionResolver.resolveException(request, response, null, ex);
    AccessDeniedHandler wrongRole =
        (request, response, ex) -> exceptionResolver.resolveException(request, response, null, ex);

    // No CSRF token: only /auth reads a cookie, and SameSite=Strict keeps it from other sites
    return http.csrf(AbstractHttpConfigurer::disable)
        .cors(Customizer.withDefaults())
        .logout(AbstractHttpConfigurer::disable)
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth ->
            auth.dispatcherTypeMatchers(DispatcherType.ERROR)
                .permitAll()
                .requestMatchers(OPEN_PAGES)
                .permitAll()
                .requestMatchers(HttpMethod.POST, OPEN_ENDPOINTS)
                .permitAll()
                .requestMatchers(ANY_ROLE)
                .authenticated()
                .anyRequest()
                .hasRole("OWNER"))
        .oauth2ResourceServer(server ->
            server
                .jwt(jwt -> jwt.jwtAuthenticationConverter(roleFromToken()))
                .authenticationEntryPoint(unauthenticated)
                .accessDeniedHandler(wrongRole))
        .exceptionHandling(
            e -> e.authenticationEntryPoint(unauthenticated).accessDeniedHandler(wrongRole))
        .build();
  }

  private static JwtAuthenticationConverter roleFromToken() {
    JwtGrantedAuthoritiesConverter role = new JwtGrantedAuthoritiesConverter();
    role.setAuthoritiesClaimName("role");
    role.setAuthorityPrefix("ROLE_");
    JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
    converter.setJwtGrantedAuthoritiesConverter(role);
    return converter;
  }

  /** NFR-SEC-05: no other site may call the API from a browser. */
  @Bean
  CorsConfigurationSource corsConfigurationSource(@Value("${app.frontend-origin}") String origin) {
    CorsConfiguration frontend = new CorsConfiguration();
    frontend.setAllowedOrigins(List.of(origin));
    frontend.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
    frontend.setAllowedHeaders(List.of("*"));
    frontend.setAllowCredentials(true);
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/api/**", frontend);
    return source;
  }
}
