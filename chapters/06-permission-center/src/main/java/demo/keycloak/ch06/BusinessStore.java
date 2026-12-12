package demo.keycloak.ch06;

import java.util.List;

import demo.keycloak.ch06.Permissions.Scope;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

@Repository
@Profile("!center")
class BusinessStore {
    private static final String VISIBLE = """
            tenant_id = :tenant and (:organization = 0 or org_id = :organization)
            and (:scope = 'TENANT' or (:scope = 'OWN' and owner_subject = :subject)
                or (:scope = 'ORGANIZATION' and org_id in (:memberOrgs)))
            """;
    private final JdbcClient jdbc;

    BusinessStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    List<BusinessRecord> records(long tenant, long organization, List<Long> memberOrgs, String subject, Scope scope) {
        return scoped(jdbc.sql("""
                select id, tenant_id, org_id, title, status from business_record where
                """ + VISIBLE + " order by id"), tenant, organization, memberOrgs, subject, scope)
                .query(BusinessRecord.class).list();
    }

    void approve(long id, long tenant, long organization, List<Long> memberOrgs, String subject, Scope scope) {
        int changed = scoped(jdbc.sql("update business_record set status = 'APPROVED' where id = :id and " + VISIBLE)
                        .param("id", id), tenant, organization, memberOrgs, subject, scope).update();
        if (changed == 0) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "业务单据不存在或不在授权数据范围内");
        }
    }

    private JdbcClient.StatementSpec scoped(JdbcClient.StatementSpec query, long tenant, long organization,
                                            List<Long> memberOrgs, String subject, Scope scope) {
        return query.param("tenant", tenant).param("organization", organization).param("subject", subject)
                .param("scope", scope.name()).param("memberOrgs", memberOrgs.isEmpty() ? List.of(-1L) : memberOrgs);
    }

    record BusinessRecord(long id, long tenantId, long orgId, String title, String status) {}
}
