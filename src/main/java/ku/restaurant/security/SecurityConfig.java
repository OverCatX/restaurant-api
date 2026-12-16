package ku.restaurant.security;

import ku.restaurant.service.CustomUserDetailsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authorization.AuthorizationEventPublisher;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.authorization.event.AuthorizationDeniedEvent;
import org.springframework.security.authorization.event.AuthorizationGrantedEvent;
import org.springframework.security.core.Authentication;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.security.web.header.writers.StaticHeadersWriter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import java.util.function.Supplier;

@Configuration
public class SecurityConfig {

    // Lab 8: "__Host-" prefix => cookie must be Secure, Path=/ and have no Domain
    public static final String AUTH_COOKIE_NAME = "__Host-token";

    private final UnauthorizedEntryPointJwt unauthorizedHandler;
    private final CustomAccessDeniedHandler accessDeniedHandler;

    @Autowired
    public SecurityConfig(UnauthorizedEntryPointJwt unauthorizedHandler,
                          CustomAccessDeniedHandler accessDeniedHandler) {
        this.unauthorizedHandler = unauthorizedHandler;
        this.accessDeniedHandler = accessDeniedHandler;
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration authenticationConfiguration) throws Exception {
        return authenticationConfiguration.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtUtil jwtUtil,
            CustomUserDetailsService userDetailsService,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver handlerExceptionResolver)
            throws Exception {

        // Lab 8: read the JWT from the HttpOnly cookie. Exceptions go to GlobalExceptionHandler.
        JwtCookieAuthFilter jwtCookieAuthFilter =
                new JwtCookieAuthFilter(jwtUtil, userDetailsService, handlerExceptionResolver);

        http
            .cors(Customizer.withDefaults())

            // CSRF protection is not needed: the API is stateless and the auth cookie is
            // SameSite=Strict, so browsers never send it on cross-site requests
            .csrf(csrf -> csrf.disable())

            // Set session management to stateless
            .sessionManagement(sessionMnt ->
                    sessionMnt.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

            // 401 for unauthenticated, 403 for authenticated but not allowed
            .exceptionHandling(exceptionHandling -> exceptionHandling
                    .authenticationEntryPoint(unauthorizedHandler)
                    .accessDeniedHandler(accessDeniedHandler))

            // Lab 8 (V): secure HTTP response headers
            .headers(headers -> headers
                    .contentSecurityPolicy(csp ->
                            csp.policyDirectives("default-src 'none'; frame-ancestors 'none'"))
                    .frameOptions(frame -> frame.deny())
                    .httpStrictTransportSecurity(hsts -> hsts
                            .includeSubDomains(true)
                            .maxAgeInSeconds(31536000))
                    .referrerPolicy(referrer ->
                            referrer.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                    .addHeaderWriter(new StaticHeadersWriter("Permissions-Policy",
                            "camera=(), microphone=(), geolocation=()"))
                    .addHeaderWriter(new StaticHeadersWriter("Cache-Control", "no-store")))

            // Set permissions on endpoints (Lab 3: RBAC)
            .authorizeHttpRequests(authorizeRequests -> authorizeRequests
                    // Our public endpoints
                    .requestMatchers("/api/auth/**").permitAll()

                    // Role-based endpoints
                    .requestMatchers(HttpMethod.GET, "/api/restaurants/**")
                        .hasAnyAuthority("ROLE_USER", "ROLE_ADMIN")
                    .requestMatchers(HttpMethod.POST, "/api/restaurants")
                        .hasAuthority("ROLE_ADMIN")
                    .requestMatchers(HttpMethod.PUT, "/api/restaurants")
                        .hasAuthority("ROLE_ADMIN")
                    // "/**" so that DELETE /api/restaurants/{id} is admin-only too
                    .requestMatchers(HttpMethod.DELETE, "/api/restaurants/**")
                        .hasAuthority("ROLE_ADMIN")

                    .requestMatchers("/admin/**").hasAuthority("ROLE_ADMIN")

                    // All other endpoints require authentication
                    .anyRequest().authenticated()
            );

        // Add the JWT cookie filter
        http.addFilterBefore(jwtCookieAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        // Argon2id - recommended values are at least 19 MiB memory, 2 iterations, 1 parallelism
        return Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }

    // Publishes AuthorizationGrantedEvent / AuthorizationDeniedEvent so that access control
    // decisions are logged by AuthorizationEventListener (Lab 5 homework)
    // (Spring's own SpringAuthorizationEventPublisher only emits "denied" events.)
    @Bean
    public AuthorizationEventPublisher authorizationEventPublisher(
            ApplicationEventPublisher applicationEventPublisher) {
        return new AuthorizationEventPublisher() {
            @Override
            public <T> void publishAuthorizationEvent(Supplier<Authentication> authentication,
                                                      T object, AuthorizationResult result) {
                if (result == null)
                    return;
                if (result.isGranted())
                    applicationEventPublisher.publishEvent(
                            new AuthorizationGrantedEvent<>(authentication, object, result));
                else
                    applicationEventPublisher.publishEvent(
                            new AuthorizationDeniedEvent<>(authentication, object, result));
            }
        };
    }

    // Only for the H2 console in the test profile
    @Bean
    @Profile("test")
    public WebSecurityCustomizer webSecurityCustomizer() {
        return (web) -> web.ignoring().requestMatchers("/h2-console/**");
    }
}
