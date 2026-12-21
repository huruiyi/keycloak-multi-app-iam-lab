package demo.keycloak.ch04;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
interface PermissionMapper {
    List<GrantRow> access(String subject, String app);

    record GrantRow(
            String code,
            String name,
            String permissionCode,
            String dataScope,
            String label,
            String href) {}

    List<Assignment> assignedRoles(String app);

    record Assignment(String subject, String code, String name) {}

    List<Permissions.Role> catalog(String app);

    int grant(String subject, String app, String role);

    int revoke(String subject, String app, String role);
}
