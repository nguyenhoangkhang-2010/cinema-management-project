package com.example.project_web_cinema.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.web.session.HttpSessionEventPublisher;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    // Khóa ký cookie remember-me: đặt app.security.remember-me-key trong application.properties.
    // Nếu không đặt, dùng khóa ngẫu nhiên (cookie "ghi nhớ" sẽ mất hiệu lực sau mỗi lần khởi động lại).
    @Value("${app.security.remember-me-key:#{T(java.util.UUID).randomUUID().toString()}}")
    private String rememberMeKey;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // Danh sách phiên đăng nhập: dùng để đăng xuất ngay tài khoản bị khóa
    @Bean
    public SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    @Bean
    public HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                // 1. CSRF ĐƯỢC BẬT (mặc định của Spring Security).
                // Form dùng th:action tự chèn token; JS gửi token qua /js/csrf.js (postTo, csrfHeaders).

                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/", "/register", "/login", "/css/**", "/js/**", "/images/**").permitAll()
                        .requestMatchers("/admin/**").hasRole("Admin")
                        .anyRequest().authenticated())

                .formLogin(login -> login
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .successHandler((request, response, authentication) -> {
                            var authorities = authentication.getAuthorities();
                            boolean isAdmin = authorities.stream()
                                    .anyMatch(a -> a.getAuthority().equals("ROLE_Admin"));

                            if (isAdmin) {
                                response.sendRedirect("/admin/movies");
                            } else {
                                response.sendRedirect("/");
                            }
                        })
                        // Tài khoản bị khóa báo riêng, sai mật khẩu báo chung
                        .failureHandler((request, response, exception) -> response.sendRedirect(
                                exception instanceof DisabledException ? "/login?locked" : "/login?error"))
                        .permitAll())

                // 2. CẤU HÌNH SESSION: Ép hệ thống luôn duy trì và bám sát Session Id lưu trên trình duyệt người dùng
                .sessionManagement(session -> session
                        .sessionFixation(sessionFixation -> sessionFixation.newSession())
                        .maximumSessions(1)
                        .sessionRegistry(sessionRegistry())
                        .expiredUrl("/login?expired")
                )

                // 3. BẬT TÍNH NĂNG GHI NHỚ TÀI KHOẢN (Đã đồng bộ với Checkbox name="remember-me" trong file login.html của bạn)
                .rememberMe(remember -> remember
                        .rememberMeParameter("remember-me")
                        .tokenValiditySeconds(86400 * 7)
                        .key(rememberMeKey)
                )

                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout")
                        .invalidateHttpSession(true)
                        .clearAuthentication(true)
                        .deleteCookies("JSESSIONID", "remember-me")
                        .permitAll());

        return http.build();
    }
}