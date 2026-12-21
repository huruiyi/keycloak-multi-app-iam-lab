package demo.keycloak.ch06;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@Profile("center")
class Permissions {
    private final PermissionMapper mapper;

    Permissions(PermissionMapper mapper) {
        this.mapper = mapper;
    }

    static final String READ = "records:read";
    static final String APPROVE = "records:approve";

    Access access(String subject, long tenantId, String app) {
        Set<Role> roles = new LinkedHashSet<>();
        Map<String, Scope> permissions = new LinkedHashMap<>();
        Set<Menu> menus = new LinkedHashSet<>();
        for (var row : mapper.access(subject, tenantId, app)) {
            roles.add(new Role(row.code(), row.name()));
            String permission = row.permissionCode();
            var scope = Scope.valueOf(row.dataScope());
            permissions.merge(
                    permission,
                    scope,
                    (previous, current) -> previous.compareTo(current) >= 0 ? previous : current);
            if (row.href() != null) {
                menus.add(new Menu(permission, row.label(), row.href()));
            }
        }
        return new Access(List.copyOf(roles), Map.copyOf(permissions), List.copyOf(menus));
    }

    List<Role> catalog(String app) {
        return mapper.catalog(app);
    }

    boolean change(String subject, long tenantId, String app, String role, boolean grant) {
        // 旧数据中可能有已失去全部权限的角色，仍允许管理员撤销已有分配。
        if (grant && catalog(app).stream().noneMatch(entry -> entry.code().equals(role))) {
            throw new BusinessException(BusinessException.Kind.INVALID, "该角色不存在或在所选应用中没有权限");
        }
        return (grant
                        ? mapper.grant(subject, tenantId, app, role)
                        : mapper.revoke(subject, tenantId, app, role))
                > 0;
    }

    enum Scope {
        OWN("仅本人"),
        ORGANIZATION("所属组织"),
        TENANT("整个租户");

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
                throw new BusinessException(BusinessException.Kind.DENIED, "当前角色没有该权限");
            }
            return scope;
        }
    }
}
