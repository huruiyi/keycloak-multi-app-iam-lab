package demo.keycloak.ch05;

import java.util.List;

interface DirectoryMapper {
    java.util.Optional<Directory.Profile> profile(String subject);

    List<Membership> tenants(long id);

    List<Directory.Member> members(long tenant);

    record Membership(
            long id,
            String tenantCode,
            String tenantName,
            Long orgId,
            Long parentId,
            String orgName,
            String orgType) {}
}
