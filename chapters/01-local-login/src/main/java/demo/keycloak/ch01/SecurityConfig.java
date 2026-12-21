package demo.keycloak.ch01;

import demo.keycloak.ch01.DemoApplication.Settings;

import jakarta.servlet.DispatcherType;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfException;

@Configuration(proxyBeanMethods = false)
class SecurityConfig {
    @Bean
    SecurityFilterChain localSecurity(HttpSecurity http) {
        return http.authorizeHttpRequests(
                        auth ->
                                auth.dispatcherTypeMatchers(DispatcherType.ERROR)
                                        .permitAll()
                                        .requestMatchers("/login", "/app.css")
                                        .permitAll()
                                        .anyRequest()
                                        .authenticated())
                .exceptionHandling(
                        errors ->
                                errors.accessDeniedHandler(
                                        (request, response, denied) -> {
                                            // 会话已结束时，旧页再次退出无需登录。换号后的旧表单仍须拒绝。
                                            if (denied instanceof CsrfException
                                                    && "POST".equals(request.getMethod())
                                                    && "/logout".equals(request.getServletPath())
                                                    && SecurityContextHolder.getContext()
                                                                    .getAuthentication()
                                                            == null) {
                                                response.sendRedirect(
                                                        request.getContextPath() + "/login?logout");
                                                return;
                                            }
                                            response.sendError(403);
                                        }))
                .formLogin(login -> login.loginPage("/login"))
                .logout(logout -> logout.logoutSuccessUrl("/login?logout"))
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService localUsers(LocalAccounts accounts) {
        return accounts::load;
    }

    @Bean
    ApplicationRunner seedLocalUser(
            LocalAccounts accounts, Settings settings, PasswordEncoder passwordEncoder) {
        return args ->
                accounts.seed(
                        settings.seedUser(),
                        passwordEncoder.encode(settings.seedPassword()),
                        settings.appCode());
    }
}
