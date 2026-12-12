package demo.keycloak.ch02;

import demo.keycloak.ch02.DemoApplication.Settings;
import jakarta.servlet.DispatcherType;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.jdbc.core.simple.JdbcClient;

@Configuration(proxyBeanMethods = false)
class SecurityConfig {
    @Bean
    SecurityFilterChain localSecurity(HttpSecurity http) {
        return http.authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/login", "/app.css").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(errors -> errors.accessDeniedHandler((request, response, denied) -> {
                    // 会话已结束时，旧页再次退出无需登录。换号后的旧表单仍须拒绝。
                    if (denied instanceof CsrfException && "POST".equals(request.getMethod())
                            && "/logout".equals(request.getServletPath())
                            && SecurityContextHolder.getContext().getAuthentication() == null) {
                        response.sendRedirect(request.getContextPath() + "/login?logout");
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
    UserDetailsService localUsers(JdbcClient jdbc) {
        return username -> jdbc.sql("""
                select username, password_hash, enabled from sys_user where username = :username
                """).param("username", username).query((rs, row) ->
                User.withUsername(rs.getString("username"))
                        .password(rs.getString("password_hash"))
                        .disabled(!rs.getBoolean("enabled"))
                        .authorities("LOCAL_USER").build())
                .optional().orElseThrow(() -> new UsernameNotFoundException(username));
    }

    @Bean
    ApplicationRunner seedLocalUser(JdbcClient jdbc, Settings settings, PasswordEncoder passwordEncoder) {
        return args -> {
            jdbc.sql("""
                    insert into sys_user (subject, username, real_name, password_hash)
                    values (:user, :user, :name, :hash) on conflict (subject) do nothing
                    """)
                    .param("user", settings.seedUser()).param("name", settings.seedUser())
                    .param("hash", passwordEncoder.encode(settings.seedPassword())).update();
            jdbc.sql("""
                    insert into sys_user_role (subject, tenant_id, app_code, role_code)
                    values (:user, 0, :app, 'manager') on conflict do nothing
                    """)
                    .param("user", settings.seedUser()).param("app", settings.appCode()).update();
        };
    }
}
