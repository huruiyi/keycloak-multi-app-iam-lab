package demo.keycloak.ch06;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
interface LifecycleMapper {
    int addOrganization(long user, long tenant, long org);

    int removeOrganization(long user, long tenant, long org);

    List<Directory.Profile> accounts();

    List<LifecycleService.TenantOption> tenants();

    List<LifecycleService.OrganizationOption> organizations();

    List<LifecycleService.Membership> memberships();

    List<LifecycleService.Grant> grants();

    List<LifecycleService.Event> events();

    int createAccount(String subject, String username, String name, String email);

    int updateProfile(String name, String email, String phone, String id);

    int updateStatus(long id, String status);

    int clearRoles(String id);

    int clearTenants(long id);

    boolean organizationExists(long tenant, long org);

    int addTenant(long user, long tenant);

    int removeTenantRoles(String user, long tenant);

    int removeTenant(long user, long tenant);

    boolean isMember(long user, long tenant);

    java.util.Optional<Directory.Profile> profile(String subject);

    int audit(String actor, String target, String action, String detail);
}
