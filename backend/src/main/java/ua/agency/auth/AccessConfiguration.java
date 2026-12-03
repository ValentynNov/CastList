package ua.agency.auth;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class AccessConfiguration {
    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UserDetailsService accounts(JdbcClient db, PasswordEncoder encoder, @Value("${CASTLIST_MANAGER:manager}") String username,
                                       @Value("${CASTLIST_PASSWORD}") String password) {
        if (username.isBlank() || username.length() > 100 || password.isBlank()) {
            throw new IllegalArgumentException("Перевірте облікові дані менеджера.");
        }
        String managerHash = encoder.encode(password);
        return login -> {
            if (username.equals(login)) {
                return User.withUsername(username).password(managerHash).roles("MANAGER").build();
            }
            return db.sql("SELECT password_hash FROM models WHERE id = ? AND password_hash IS NOT NULL")
                    .param(ModelPortal.modelId(login)).query(String.class).optional()
                    .map(hash -> User.withUsername(login).password(hash).roles("MODEL").build())
                    .orElseThrow(() -> new UsernameNotFoundException("Невідомий обліковий запис."));
        };
    }

    @Bean
    SecurityFilterChain access(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(access -> access
                        .requestMatchers("/login.html", "/login.js", "/style.css", "/session/csrf", "/error").permitAll()
                        .requestMatchers("/", "/index.html", "/app.js", "/workflow.js", "/api/session").authenticated()
                        .requestMatchers("/api/me/**").hasRole("MODEL")
                        .anyRequest().hasRole("MANAGER"))
                .formLogin(form -> form.loginPage("/login.html").loginProcessingUrl("/login")
                        .defaultSuccessUrl("/", true).failureUrl("/login.html?error").permitAll())
                .logout(logout -> logout.logoutSuccessUrl("/login.html?logout"))
                .exceptionHandling(errors -> errors.authenticationEntryPoint((req, res, ex) -> {
                    if (req.getRequestURI().startsWith("/api/")) {
                        res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    } else {
                        res.sendRedirect("/login.html");
                    }
                })).build();
    }
}
