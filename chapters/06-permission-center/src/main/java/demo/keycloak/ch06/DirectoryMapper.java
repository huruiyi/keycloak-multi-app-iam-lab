package demo.keycloak.ch06;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
interface DirectoryMapper {
    java.util.Optional<Directory.Profile> profile(String subject);

    List<Membership> tenants(long id);

    record Membership(
            long id,
            String tenantCode,
            String tenantName,
            Long orgId,
            Long parentId,
            String orgName,
            String orgType) {}
}
