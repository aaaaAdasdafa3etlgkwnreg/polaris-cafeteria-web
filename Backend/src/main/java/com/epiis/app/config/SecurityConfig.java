package com.epiis.app.config;

import java.util.Arrays;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import jakarta.servlet.http.HttpServletResponse;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, authException) ->
                    response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "No autorizado"))
            )
            .authorizeHttpRequests(authz -> authz
                // Preflight CORS
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                // Autenticación pública (empleados y clientes)
                .requestMatchers("/api/auth/**").permitAll()
                .requestMatchers("/api/cliente/**").permitAll()
                .requestMatchers(HttpMethod.POST, "/empleado/login").permitAll()

                // Recursos estáticos públicos
                .requestMatchers(HttpMethod.GET, "/img/**", "/error").permitAll()

                // Catálogo público (solo lectura)
                .requestMatchers(HttpMethod.GET,
                        "/producto", "/producto/**",
                        "/api/producto", "/api/producto/**",
                        "/categoria", "/categoria/**",
                        "/api/categoria", "/api/categoria/**",
                        "/acompanamiento", "/acompanamiento/**",
                        "/producto-acompanamiento/**"
                ).permitAll()

                // Módulo predictivo público para sugerencias de carrito
                .requestMatchers(HttpMethod.GET, "/api/recomendaciones/carrito/**").permitAll()

                // Flujo de pedidos del cliente (creación, consulta por código/cliente y solicitud de cancelación)
                .requestMatchers(HttpMethod.POST,
                        "/pedido", "/pedido/insert",
                        "/api/pedido", "/api/pedido/insert",
                        "/pedidoItem/insert/**"
                ).permitAll()
                .requestMatchers(HttpMethod.GET,
                        "/pedido/estado/**", "/api/pedido/estado/**",
                        "/pedido/cliente/**", "/api/pedido/cliente/**",
                        "/pedido/detalle/**", "/api/pedido/detalle/**",
                        "/pedidoItem/pedido/**"
                ).permitAll()
                .requestMatchers(HttpMethod.PUT,
                        "/pedido/*/solicitar-cancelacion",
                        "/api/pedido/*/solicitar-cancelacion"
                ).permitAll()

                // Endpoints administrativos y sensibles protegidos por JWT
                .requestMatchers("/empleado/**").authenticated()
                .requestMatchers("/estadisticas/**").authenticated()
                .requestMatchers("/reportes/**").authenticated()
                .requestMatchers("/api/recomendaciones/prevision-insumos/**").authenticated()
                .requestMatchers(HttpMethod.GET, "/pedido/getall", "/api/pedido/getall", "/pedidoItem/getall").authenticated()
                .requestMatchers(HttpMethod.POST, "/producto/**", "/api/producto/**", "/categoria/**", "/api/categoria/**", "/acompanamiento/**", "/producto-acompanamiento/**", "/pedido/**", "/api/pedido/**").authenticated()
                .requestMatchers(HttpMethod.PUT, "/producto/**", "/api/producto/**", "/categoria/**", "/api/categoria/**", "/acompanamiento/**", "/producto-acompanamiento/**", "/pedido/**", "/api/pedido/**", "/pedidoItem/**").authenticated()
                .requestMatchers(HttpMethod.DELETE, "/producto/**", "/api/producto/**", "/categoria/**", "/api/categoria/**", "/acompanamiento/**", "/producto-acompanamiento/**", "/pedido/**", "/api/pedido/**", "/pedidoItem/**").authenticated()

                .anyRequest().authenticated()
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(Arrays.asList(
            "https://polaris-frontend.netlify.app",
            "http://localhost:4200",
            "http://localhost:3000"
        ));
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        configuration.setAllowedHeaders(Arrays.asList("*"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
