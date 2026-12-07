package backend.demo.config;

import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final List<String> allowedOrigins;

    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter,
            @Value("${app.cors.allowed-origins:http://localhost:5173}") String allowedOriginsCsv) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.allowedOrigins = Arrays.stream(allowedOriginsCsv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(eh -> eh
                .authenticationEntryPoint((req, res, ex) -> {
                    res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    res.getWriter().write("{\"status\":401,\"error\":\"Unauthorized\",\"message\":\"Authentication required\"}");
                })
                .accessDeniedHandler((req, res, ex) -> {
                    res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    res.getWriter().write("{\"status\":403,\"error\":\"Forbidden\",\"message\":\"Admin role required\"}");
                })
            )
            .authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers(
                    "/error",
                    "/favicon.ico",
                    "/favicon.svg",
                    "/api/health",
                    "/api/auth/login",
                    "/api/auth/register",
                    "/api/auth/logout",
                    "/api/auth/forgot-password",
                    "/api/auth/reset-password",
                    "/api/auth/oauth",
                    "/api/media-assets/**",
                    "/api/playback/*/stream",
                    "/api/playback/*/tracks",
                    "/api/playback/*/subtitles.vtt",
                    "/api/episodes/*/subtitles.vtt",
                    "/api/support/pages/**",
                    "/api/support/faq",
                    "/api/support/contact",
                    "/api/payments/config",
                    "/api/payments/entitlements/**",
                    "/api/webhooks/razorpay",
                    "/h2-console/**"
                ).permitAll()
                .requestMatchers(HttpMethod.GET, "/api/games/history").authenticated()
                .requestMatchers(HttpMethod.GET, "/api/kids/profiles", "/api/kids/parental-controls").authenticated()
                .requestMatchers(HttpMethod.PUT, "/api/kids/parental-controls").authenticated()
                .requestMatchers(HttpMethod.POST, "/api/games/*/launch").permitAll()
                .requestMatchers(HttpMethod.GET,
                    "/api/catalog/**",
                    "/api/genres",
                    "/api/genres/*",
                    "/api/featured/**",
                    "/api/plans/**",
                    "/api/movies",
                    "/api/movies/genres",
                    "/api/movies/genre/*",
                    "/api/movies/*",
                    "/api/movies/*/details",
                    "/api/movies/*/audio-tracks",
                    "/api/movies/*/subtitles",
                    "/api/movies/*/stream",
                    "/api/series",
                    "/api/series/genres",
                    "/api/series/genre/*",
                    "/api/series/*",
                    "/api/series/*/seasons",
                    "/api/seasons/*/episodes",
                    "/api/games",
                    "/api/games/categories",
                    "/api/games/*",
                    "/api/live-tv",
                    "/api/live-tv/channels",
                    "/api/live-tv/channels/*",
                    "/api/live-tv/programs",
                    "/api/sports",
                    "/api/sports/categories",
                    "/api/sports/teams",
                    "/api/sports/tournaments",
                    "/api/sports/matches",
                    "/api/sports/matches/*",
                    "/api/sports/external-status",
                    "/api/kids",
                    "/api/kids/content"
                ).permitAll()
                .requestMatchers(
                    "/api/admin/**",
                    "/api/movies/**",
                    "/api/series/**",
                    "/api/seasons/**",
                    "/api/episodes/*/upload",
                    "/api/episodes/*/publish"
                ).hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/episodes/*").hasRole("ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/episodes/*").hasRole("ADMIN")
                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
