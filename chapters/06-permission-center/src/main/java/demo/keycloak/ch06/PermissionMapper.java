package demo.keycloak.ch06;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
interface PermissionMapper {
    List<GrantRow> access(String subject, long tenant, String app);

    record GrantRow(
            String code,
            String name,
            String permissionCode,
            String dataScope,
            String label,
            String href) {}

    List<Permissions.Role> catalog(String app);

    int grant(String subject, long tenant, String app, String role);

    int revoke(String subject, long tenant, String app, String role);
}
