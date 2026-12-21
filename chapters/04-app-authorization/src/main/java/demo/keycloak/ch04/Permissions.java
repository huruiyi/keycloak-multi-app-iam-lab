package demo.keycloak.ch04;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
class Permissions {
    private final PermissionMapper mapper;

    Permissions(PermissionMapper mapper) {
        this.mapper = mapper;
    }

    static final String READ = "records:read";
    static final String APPROVE = "records:approve";
    static final String MANAGE_ROLES = "roles:manage";

    Access access(String subject, String app) {
        Set<Role> roles = new LinkedHashSet<>();
        Map<String, Scope> permissions = new LinkedHashMap<>();
        Set<Menu> menus = new LinkedHashSet<>();
        for (var row : mapper.access(subject, app)) {
            roles.add(new Role(row.code(), row.name()));
            String permission = row.permissionCode();
            if (permission != null) {
                var scope = Scope.valueOf(row.dataScope());
                permissions.merge(
                        permission,
                        scope,
                        (previous, current) ->
                                previous.compareTo(current) >= 0 ? previous : current);
            }
            if (row.href() != null) {
                menus.add(new Menu(permission, row.label(), row.href()));
            }
        }
        return new Access(List.copyOf(roles), Map.copyOf(permissions), List.copyOf(menus));
    }

    Map<String, List<Role>> assignedRoles(String app) {
        Map<String, List<Role>> roles = new LinkedHashMap<>();
        for (var row : mapper.assignedRoles(app)) {
            roles.computeIfAbsent(row.subject(), key -> new ArrayList<>())
                    .add(new Role(row.code(), row.name()));
        }
        return roles;
    }

    List<Role> catalog(String app) {
        return mapper.catalog(app);
    }

    boolean change(String subject, String app, String role, boolean grant) {
        if (catalog(app).stream().noneMatch(entry -> entry.code().equals(role))) {
            throw new BusinessException(BusinessException.Kind.INVALID, "所选应用没有该角色");
        }
        return (grant ? mapper.grant(subject, app, role) : mapper.revoke(subject, app, role)) > 0;
    }

    enum Scope {
        OWN,
        ORGANIZATION,
        TENANT
    }

    record Role(String code, String name) {}

    record Menu(String permission, String label, String href) {}

    record Access(List<Role> roles, Map<String, Scope> permissions, List<Menu> menus) {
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
