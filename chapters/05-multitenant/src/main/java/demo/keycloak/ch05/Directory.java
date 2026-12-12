package demo.keycloak.ch05;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;

import demo.keycloak.ch05.DemoApplication.Settings;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

@Repository
class Directory {
    private final JdbcClient jdbc;

    Directory(Settings settings) {
        this.jdbc = JdbcClient.create(new DriverManagerDataSource(settings.directoryUrl(),
                "directory_reader", settings.directoryPassword()));
    }

    Profile activeProfile(String subject) {
        return jdbc.sql("""
                select id, keycloak_user_id, username, real_name, email, phone, status, administrator
                from sys_user where keycloak_user_id = :subject and status = 'ACTIVE'
                """).param("subject", subject).query(Profile.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "业务账号未开通或已停用"));
    }

    UserContext context(String subject) {
        Profile profile = activeProfile(subject);
        Map<Long, Tenant> tenants = new LinkedHashMap<>();
        jdbc.sql("""
                select t.id, t.tenant_code, t.tenant_name, o.id as org_id, o.parent_id, o.org_name, o.org_type
                from sys_user_tenant m
                join sys_tenant t on t.id = m.tenant_id
                left join sys_user_org a on a.tenant_id = m.tenant_id and a.user_id = m.user_id
                left join sys_org o on o.tenant_id = a.tenant_id and o.id = a.org_id
                where m.user_id = :id and t.status = 'ACTIVE'
                    and (t.expire_time is null or t.expire_time > now())
                order by t.id, o.id
                """).param("id", profile.id()).query((rs, row) -> {
            long tenantId = rs.getLong("id");
            Tenant tenant = tenants.get(tenantId);
            if (tenant == null) {
                tenant = new Tenant(tenantId, rs.getString("tenant_code"), rs.getString("tenant_name"),
                        new ArrayList<>());
                tenants.put(tenantId, tenant);
            }
            Long orgId = rs.getObject("org_id", Long.class);
            if (orgId != null) {
                tenant.organizations().add(new Organization(orgId, rs.getObject("parent_id", Long.class),
                        rs.getString("org_name"), rs.getString("org_type")));
            }
            return tenantId;
        }).list();
        return new UserContext(profile, List.copyOf(tenants.values()));
    }

    void requireMember(String subject, long tenantId) {
        context(subject).requireTenant(tenantId);
    }

    List<Member> members(long tenantId) {
        return jdbc.sql("""
                select u.keycloak_user_id as subject, u.username
                from sys_user_tenant m join sys_user u on u.id = m.user_id
                where m.tenant_id = :tenant and u.status = 'ACTIVE' order by u.username
                """).param("tenant", tenantId).query(Member.class).list();
    }

    record Member(String subject, String username) {}

    record Profile(long id, String keycloakUserId, String username, String realName, String email,
                   String phone, String status, boolean administrator) {}

    record Organization(long id, Long parentId, String name, String type) {}

    record Tenant(long id, String code, String name, List<Organization> organizations) {}

    record UserContext(Profile profile, List<Tenant> tenants) {
        Tenant tenant(long tenantId) {
            return tenants.stream().filter(tenant -> tenant.id() == tenantId).findFirst().orElse(null);
        }

        Tenant requireTenant(long tenantId) {
            Tenant tenant = tenant(tenantId);
            if (tenant == null) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "没有该租户的访问权限");
            }
            return tenant;
        }
    }
}
