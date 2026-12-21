package demo.keycloak.ch02;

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
}
