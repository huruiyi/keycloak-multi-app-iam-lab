package demo.keycloak.ch05;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
class Directory {
    private final DirectoryMapper mapper;

    Directory(DirectoryMapper mapper) {
        this.mapper = mapper;
    }

    Profile activeProfile(String subject) {
        return mapper.profile(subject)
                .orElseThrow(
                        () -> new BusinessException(BusinessException.Kind.DENIED, "业务账号未开通或已停用"));
    }

    UserContext context(String subject) {
        Profile profile = activeProfile(subject);
        Map<Long, Tenant> tenants = new LinkedHashMap<>();
        for (var row : mapper.tenants(profile.id())) {
            long tenantId = row.id();
            Tenant tenant = tenants.get(tenantId);
            if (tenant == null) {
                tenant =
                        new Tenant(tenantId, row.tenantCode(), row.tenantName(), new ArrayList<>());
                tenants.put(tenantId, tenant);
            }
            Long orgId = row.orgId();
            if (orgId != null) {
                tenant.organizations()
                        .add(new Organization(orgId, row.parentId(), row.orgName(), row.orgType()));
            }
        }
        return new UserContext(profile, List.copyOf(tenants.values()));
    }

    void requireMember(String subject, long tenantId) {
        context(subject).requireTenant(tenantId);
    }

    List<Member> members(long tenantId) {
        return mapper.members(tenantId);
    }

    record Member(String subject, String username) {}

    record Profile(
            long id,
            String keycloakUserId,
            String username,
            String realName,
            String email,
            String phone,
            String status,
            boolean administrator) {}

    record Organization(long id, Long parentId, String name, String type) {}

    record Tenant(long id, String code, String name, List<Organization> organizations) {}

    record UserContext(Profile profile, List<Tenant> tenants) {
        Tenant tenant(long tenantId) {
            return tenants.stream()
                    .filter(tenant -> tenant.id() == tenantId)
                    .findFirst()
                    .orElse(null);
        }

        Tenant requireTenant(long tenantId) {
            Tenant tenant = tenant(tenantId);
            if (tenant == null) {
                throw new BusinessException(BusinessException.Kind.DENIED, "没有该租户的访问权限");
            }
            return tenant;
        }
    }
}
