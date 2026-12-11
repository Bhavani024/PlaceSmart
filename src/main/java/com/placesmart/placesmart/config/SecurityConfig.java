package com.placesmart.placesmart.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(a -> a
                .requestMatchers("/", "/login", "/register", "/register/**", "/forgot-password", "/reset-password", "/css/**", "/error").permitAll()  
                .requestMatchers("/admin/**").hasRole("ADMIN")
                .requestMatchers("/college/**").hasRole("COLLEGE_ADMIN")
                .requestMatchers("/student/**").hasRole("STUDENT")
                .requestMatchers("/recruiter/**").hasRole("RECRUITER")
                .anyRequest().authenticated())
            .formLogin(f -> f
                .loginPage("/login")
                .successHandler((req, res, auth) -> {
                    String role = auth.getAuthorities().iterator().next().getAuthority();
                    String target = switch (role) {
                        case "ROLE_ADMIN" -> "/admin/dashboard";
                        case "ROLE_COLLEGE_ADMIN" -> "/college/dashboard";
                        case "ROLE_RECRUITER" -> "/recruiter/dashboard";
                        default -> "/student/dashboard";
                    };
                    res.sendRedirect(req.getContextPath() + target);
                })
                .permitAll())
            .logout(l -> l.logoutSuccessUrl("/login?logout").permitAll());
        return http.build();
    }
}
