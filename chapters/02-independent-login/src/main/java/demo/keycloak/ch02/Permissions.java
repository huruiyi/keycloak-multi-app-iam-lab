package demo.keycloak.ch02;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

@Repository
class Permissions {
    static final String READ = "records:read";
    static final String APPROVE = "records:approve";
    private final JdbcClient jdbc;

    Permissions(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    Access access(String subject, String app) {
        Set<Role> roles = new LinkedHashSet<>();
        Map<String, Scope> permissions = new LinkedHashMap<>();
        Set<Menu> menus = new LinkedHashSet<>();
        jdbc.sql("""
                select r.code, r.name, p.permission_code, p.data_scope, m.label, m.href
                from sys_user_role g join sys_role r on r.app_code = g.app_code and r.code = g.role_code
                left join sys_role_permission p on p.app_code = r.app_code and p.role_code = r.code
                left join sys_menu m on m.permission_code = p.permission_code
                where g.subject = :subject and g.tenant_id = 0 and g.app_code = :app
                order by r.code, p.permission_code
                """).param("subject", subject).param("app", app)
                .query((rs, row) -> {
                    roles.add(new Role(rs.getString("code"), rs.getString("name")));
                    String permission = rs.getString("permission_code");
                    if (permission != null) {
                        var scope = Scope.valueOf(rs.getString("data_scope"));
                        permissions.merge(permission, scope, (previous, current) ->
                                previous.compareTo(current) >= 0 ? previous : current);
                    }
                    if (rs.getString("href") != null) {
                        menus.add(new Menu(permission, rs.getString("label"), rs.getString("href")));
                    }
                    return row;
                }).list();
        return new Access(List.copyOf(roles), Map.copyOf(permissions), List.copyOf(menus));
    }

    enum Scope { OWN, ORGANIZATION, TENANT }

    record Role(String code, String name) {}

    record Menu(String permission, String label, String href) {}

    record Access(List<Role> roles, Map<String, Scope> permissions, List<Menu> menus) {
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
