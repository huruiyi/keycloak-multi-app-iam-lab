package demo.keycloak.ch03;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

@Repository
class BusinessStore {
    private final JdbcClient jdbc;

    BusinessStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Account map(String subject, String username, String name) {
        jdbc.sql("""
                insert into sys_user (subject, username, real_name) values (:subject, :username, :name)
                on conflict (subject) do nothing
                """).param("subject", subject).param("username", username).param("name", name).update();
        return requireEnabled(subject);
    }

    Account requireEnabled(String subject) {
        return jdbc.sql("""
                select id, subject, username, real_name, enabled from sys_user where subject = :subject and enabled
                """).param("subject", subject).query(Account.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "应用账号未开通或已停用"));
    }

    List<Account> accounts() {
        return jdbc.sql("select id, subject, username, real_name, enabled from sys_user order by id")
                .query(Account.class).list();
    }

    void setEnabled(String subject, boolean enabled) {
        int changed = jdbc.sql("update sys_user set enabled = :enabled where subject = :subject")
                .param("enabled", enabled).param("subject", subject).update();
        if (changed == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "应用账号不存在");
        }
    }

    record Account(long id, String subject, String username, String realName, boolean enabled) {}
}
