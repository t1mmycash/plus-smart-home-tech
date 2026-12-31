package ru.yandex.practicum.gateway.security;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.userdetails.MapReactiveUserDetailsService;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;

import static org.springframework.http.HttpMethod.*;
import static org.springframework.security.config.Customizer.withDefaults;

@Configuration(proxyBeanMethods = false)
@EnableWebFluxSecurity
@EnableConfigurationProperties(GatewaySecurityProperties.class)
public class GatewaySecurityConfig {
    private static final String DOCS = "/{service:product-service|inventory-service|order-service}";
    private static final String[] CATALOG = {
            "/api/products/**", "/api/categories/**", "/api/inventory/**"
    };

    @Bean
    SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(withDefaults())
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .logout(ServerHttpSecurity.LogoutSpec::disable)
                .requestCache(ServerHttpSecurity.RequestCacheSpec::disable)
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .httpBasic(withDefaults())
                .authorizeExchange(rules -> rules
                        .pathMatchers(OPTIONS, "/**").permitAll()
                        .pathMatchers(GET, DOCS + "/swagger-ui.html", DOCS + "/swagger-ui/**",
                                DOCS + "/v3/api-docs", DOCS + "/v3/api-docs.yaml",
                                DOCS + "/v3/api-docs/swagger-config").permitAll()
                        .pathMatchers(GET, CATALOG).permitAll()
                        .pathMatchers(GET, "/api/orders").hasRole("ADMIN")
                        .pathMatchers(GET, "/api/orders/by-email", "/api/orders/{id:[0-9]+}").hasRole("USER")
                        .pathMatchers(POST, "/api/orders/**").hasRole("USER")
                        .pathMatchers(POST, CATALOG).hasRole("ADMIN")
                        .pathMatchers(PUT, CATALOG).hasRole("ADMIN")
                        .pathMatchers(PATCH, CATALOG).hasRole("ADMIN")
                        .pathMatchers(DELETE, CATALOG).hasRole("ADMIN")
                        .anyExchange().denyAll())
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    MapReactiveUserDetailsService users(GatewaySecurityProperties properties, PasswordEncoder encoder) {
        return new MapReactiveUserDetailsService(properties.users().stream()
                .map(account -> User.withUsername(account.username())
                        .password(encoder.encode(account.password()))
                        .roles(account.roles().toArray(String[]::new))
                        .build())
                .toList());
    }
}
