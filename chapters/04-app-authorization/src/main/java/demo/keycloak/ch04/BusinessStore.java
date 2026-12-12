package demo.keycloak.ch04;

import java.util.List;

import demo.keycloak.ch04.Permissions.Scope;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

@Repository
class BusinessStore {
    private static final String VISIBLE = """
            tenant_id = 0 and (:scope = 'TENANT' or (:scope = 'OWN' and owner_subject = :subject))
            """;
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

    List<BusinessRecord> records(String subject, Scope scope) {
        return scoped(jdbc.sql("""
                select id, tenant_id, org_id, title, status from business_record where
                """ + VISIBLE + " order by id"), subject, scope)
                .query(BusinessRecord.class).list();
    }

    boolean approve(long id, String subject, Scope scope) {
        int changed = scoped(jdbc.sql("""
                update business_record set status = 'APPROVED' where id = :id and status = 'OPEN' and
                """ + VISIBLE)
                        .param("id", id), subject, scope).update();
        if (changed > 0) {
            return true;
        }
        // 只在相同授权范围内判断重复审核，其他单据仍按不存在处理。
        boolean approved = scoped(jdbc.sql("""
                select exists(select 1 from business_record where id = :id and status = 'APPROVED' and
                """ + VISIBLE + ")").param("id", id), subject, scope).query(Boolean.class).single();
        if (!approved) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "业务单据不存在或不在授权数据范围内");
        }
        return false;
    }

    private JdbcClient.StatementSpec scoped(JdbcClient.StatementSpec query, String subject, Scope scope) {
        return query.param("subject", subject).param("scope", scope.name());
    }

    record Account(long id, String subject, String username, String realName, boolean enabled) {}

    record BusinessRecord(long id, long tenantId, long orgId, String title, String status) {}
}
