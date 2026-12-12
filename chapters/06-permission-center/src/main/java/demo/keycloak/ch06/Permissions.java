package demo.keycloak.ch06;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

@Repository
@Profile("center")
class Permissions {
    static final String READ = "records:read";
    static final String APPROVE = "records:approve";
    private final JdbcClient jdbc;

    Permissions(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Access access(String subject, long tenantId, String app) {
        Set<Role> roles = new LinkedHashSet<>();
        Map<String, Scope> permissions = new LinkedHashMap<>();
        Set<Menu> menus = new LinkedHashSet<>();
        jdbc.sql("""
                select r.code, r.name, p.permission_code, p.data_scope, m.label, m.href
                from sys_user_role g join sys_role r on r.app_code = g.app_code and r.code = g.role_code
                join sys_role_permission p on p.app_code = r.app_code and p.role_code = r.code
                left join sys_menu m on m.permission_code = p.permission_code
                where g.subject = :subject and g.tenant_id = :tenant and g.app_code = :app
                order by r.code, p.permission_code
                """).param("subject", subject).param("tenant", tenantId).param("app", app)
                .query((rs, row) -> {
                    roles.add(new Role(rs.getString("code"), rs.getString("name")));
                    String permission = rs.getString("permission_code");
                    var scope = Scope.valueOf(rs.getString("data_scope"));
                    permissions.merge(permission, scope, (previous, current) ->
                            previous.compareTo(current) >= 0 ? previous : current);
                    if (rs.getString("href") != null) {
                        menus.add(new Menu(permission, rs.getString("label"), rs.getString("href")));
                    }
                    return row;
                }).list();
        return new Access(List.copyOf(roles), Map.copyOf(permissions), List.copyOf(menus));
    }

    List<Role> catalog(String app) {
        return jdbc.sql("""
                select r.code, r.name from sys_role r
                where r.app_code = :app and exists (
                    select 1 from sys_role_permission p where p.app_code = r.app_code and p.role_code = r.code
                ) order by r.code
                """).param("app", app).query(Role.class).list();
    }

    boolean change(String subject, long tenantId, String app, String role, boolean grant) {
        // 旧数据中可能有已失去全部权限的角色，仍允许管理员撤销已有分配。
        if (grant && catalog(app).stream().noneMatch(entry -> entry.code().equals(role))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "该角色不存在或在所选应用中没有权限");
        }
        String sql = grant ? """
                insert into sys_user_role (subject, tenant_id, app_code, role_code)
                values (:subject, :tenant, :app, :role) on conflict do nothing
                """ : """
                delete from sys_user_role where subject = :subject and tenant_id = :tenant
                    and app_code = :app and role_code = :role
                """;
        return jdbc.sql(sql).param("subject", subject).param("tenant", tenantId).param("app", app)
                .param("role", role).update() > 0;
    }

    enum Scope {
        OWN("仅本人"), ORGANIZATION("所属组织"), TENANT("整个租户");

        private final String label;

        Scope(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    record Role(String code, String name) {}

    record Menu(String permission, String label, String href) {}

    record Access(List<Role> roles, Map<String, Scope> permissions, List<Menu> menus) {
        static final Access EMPTY = new Access(List.of(), Map.of(), List.of());

        boolean allows(String permission) {
            return permissions.containsKey(permission);
        }

        Scope require(String permission) {
            Scope scope = permissions.get(permission);
            if (scope == null) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "当前角色没有该权限");
            }
            return scope;
        }
    }
}
