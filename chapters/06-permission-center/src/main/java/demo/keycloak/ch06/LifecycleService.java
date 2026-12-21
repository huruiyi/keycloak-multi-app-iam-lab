package demo.keycloak.ch06;

import demo.keycloak.ch06.Directory.Profile;
import demo.keycloak.ch06.Permissions.Scope;

import org.springframework.transaction.support.TransactionTemplate;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@org.springframework.stereotype.Service
@org.springframework.context.annotation.Profile("center")
class LifecycleService {
    private final LifecycleMapper mapper;
    private final Directory directory;
    private final Permissions permissions;
    private final KeycloakAdmin keycloak;
    private final TransactionTemplate transaction;

    LifecycleService(
            LifecycleMapper mapper,
            Directory directory,
            Permissions permissions,
            KeycloakAdmin keycloak,
            TransactionTemplate transaction) {
        this.mapper = mapper;
        this.directory = directory;
        this.permissions = permissions;
        this.keycloak = keycloak;
        this.transaction = transaction;
    }

    Map<String, Object> dashboard(String actor) {
        Map<String, Object> model = new java.util.LinkedHashMap<>();
        requireAdmin(actor);
        var accounts = mapper.accounts();
        model.put("accounts", accounts);
        var users =
                accounts.stream()
                        .collect(Collectors.toMap(Profile::keycloakUserId, Profile::username));
        model.put("operator", users.get(actor));
        model.put("usernames", users);
        model.put(
                "targets",
                accounts.stream()
                        .filter(
                                account ->
                                        !account.administrator()
                                                && !account.status().equals("RETIRED"))
                        .toList());
        model.put("tenants", mapper.tenants());
        model.put("organizations", mapper.organizations());
        var memberships = mapper.memberships();
        model.put("memberships", memberships);
        model.put(
                "userTenants",
                memberships.stream()
                        .collect(
                                Collectors.groupingBy(
                                        Membership::subject,
                                        Collectors.mapping(
                                                Membership::tenantName, Collectors.toList()))));
        model.put("grants", mapper.grants());
        model.put(
                "rolesByApp",
                Map.of(
                        "app-a",
                        permissions.catalog("app-a"),
                        "app-b",
                        permissions.catalog("app-b")));
        model.put("events", mapper.events());
        return model;
    }

    String create(String actor, String username, String realName, String email) {
        requireAdmin(actor);
        String subject = keycloak.create(required(username), required(realName), required(email));
        try {
            transaction.executeWithoutResult(
                    status -> {
                        mapper.createAccount(
                                subject, username.trim(), realName.trim(), email.trim());
                        audit(actor, subject, "CREATE", username.trim());
                    });
        } catch (RuntimeException error) {
            try {
                keycloak.removeUnprovisioned(subject);
            } catch (RuntimeException compensationError) {
                error.addSuppressed(compensationError);
            }
            throw error;
        }
        return subject;
    }

    synchronized void profile(
            String actor, String target, String realName, String email, String phone) {
        requireAdmin(actor);
        managed(target, false);
        keycloak.update(target, Map.of("lastName", required(realName), "email", required(email)));
        transaction.executeWithoutResult(
                status -> {
                    mapper.updateProfile(realName.trim(), email.trim(), phone.trim(), target);
                    audit(actor, target, "UPDATE_PROFILE", "");
                });
    }

    synchronized void setStatus(String actor, String target, String action) {
        requireAdmin(actor);
        if (!Set.of("ACTIVE", "DISABLED", "RETIRED").contains(action)) {
            throw new BusinessException(BusinessException.Kind.INVALID, "无效的账号状态");
        }
        Profile profile = managed(target, action.equals("RETIRED"));
        boolean enable = action.equals("ACTIVE");
        if (enable) {
            keycloak.update(target, Map.of("enabled", true));
        }
        transaction.executeWithoutResult(
                status -> {
                    mapper.updateStatus(profile.id(), action);
                    if (action.equals("RETIRED")) {
                        mapper.clearRoles(target);
                        mapper.clearTenants(profile.id());
                    }
                    audit(actor, target, action, "");
                });
        if (!enable) {
            keycloak.update(target, Map.of("enabled", false));
            revoke(actor, target);
        }
    }

    synchronized void password(String actor, String target, String password) {
        requireAdmin(actor);
        managed(target, false);
        if (password.isBlank() || password.length() > 100) {
            throw new BusinessException(BusinessException.Kind.INVALID, "临时密码不能为空，最多 100 个字符");
        }
        keycloak.resetPassword(target, password);
        audit(actor, target, "RESET_PASSWORD", "");
        revoke(actor, target);
    }

    void sessions(String actor, String target) {
        requireAdmin(actor);
        managed(target, true);
        revoke(actor, target);
    }

    synchronized String membership(
            String actor,
            String target,
            long tenant,
            long organization,
            boolean grant,
            boolean confirmed) {
        requireAdmin(actor);
        Profile profile = managed(target, false);
        if (!grant && organization == 0 && !confirmed) {
            throw new BusinessException(BusinessException.Kind.INVALID, "请先确认移除整个租户");
        }
        boolean exists = mapper.organizationExists(tenant, organization);
        if (!exists) {
            throw new BusinessException(BusinessException.Kind.INVALID, "租户或组织不存在");
        }
        boolean changed =
                transaction.execute(
                        status -> {
                            int affected = 0;
                            if (grant) {
                                affected = mapper.addTenant(profile.id(), tenant);
                            }
                            if (organization != 0) {
                                affected +=
                                        grant
                                                ? mapper.addOrganization(
                                                        profile.id(), tenant, organization)
                                                : mapper.removeOrganization(
                                                        profile.id(), tenant, organization);
                            } else if (!grant) {
                                affected = mapper.removeTenantRoles(target, tenant);
                                affected += mapper.removeTenant(profile.id(), tenant);
                            }
                            if (affected > 0) {
                                audit(
                                        actor,
                                        target,
                                        grant ? "ADD_MEMBERSHIP" : "REMOVE_MEMBERSHIP",
                                        tenant + "/" + organization);
                            }
                            return affected > 0;
                        });
        String scope = organization == 0 ? "租户" : "组织";
        String message = grant ? "已加入" + scope : "已从" + scope + "移除";
        if (!changed) {
            message = grant ? "该用户已加入此" + scope : "该用户不属于此" + scope;
        }
        return message;
    }

    synchronized String authorization(
            String actor, String target, long tenant, String app, String role, boolean grant) {
        requireAdmin(actor);
        Profile profile = managed(target, false);
        if ((!app.equals("app-a") && !app.equals("app-b"))
                || !mapper.isMember(profile.id(), tenant)) {
            throw new BusinessException(
                    BusinessException.Kind.INVALID, "用户须属于该租户，应用须为 App A 或 App B");
        }
        boolean changed =
                transaction.execute(
                        status -> {
                            boolean updated = permissions.change(target, tenant, app, role, grant);
                            if (updated) {
                                audit(
                                        actor,
                                        target,
                                        grant ? "GRANT_ROLE" : "REVOKE_ROLE",
                                        tenant + "/" + app + "/" + role);
                            }
                            return updated;
                        });
        String result = grant ? "已授予角色" : "已撤销角色";
        if (!changed) {
            result = grant ? "该用户已拥有此角色" : "该角色已撤销";
        }
        return result;
    }

    private void requireAdmin(String subject) {
        if (!directory.activeProfile(subject).administrator()) {
            throw new BusinessException(BusinessException.Kind.DENIED, "需要用户中心管理员权限");
        }
    }

    private Profile managed(String subject, boolean allowRetired) {
        var profile =
                mapper.profile(subject)
                        .orElseThrow(
                                () ->
                                        new BusinessException(
                                                BusinessException.Kind.MISSING, "用户不存在"));
        if (profile.administrator() || (!allowRetired && profile.status().equals("RETIRED"))) {
            throw new BusinessException(BusinessException.Kind.DENIED, "无法通过此操作管理该账号");
        }
        return profile;
    }

    private String required(String value) {
        String text = value.trim();
        if (text.isEmpty() || text.length() > 254) {
            throw new BusinessException(BusinessException.Kind.INVALID, "字段须为 1 到 254 个字符");
        }
        return text;
    }

    private void revoke(String actor, String target) {
        keycloak.logout(target);
        audit(actor, target, "REVOKE_SESSIONS", "");
    }

    private void audit(String actor, String target, String action, String detail) {
        mapper.audit(actor, target, action, detail);
    }

    record TenantOption(long id, String name) {}

    record OrganizationOption(long tenantId, long id, String name) {}

    record Membership(
            String subject,
            String username,
            String tenantName,
            long tenantId,
            String organizations) {}

    record Grant(
            String subject,
            String username,
            long tenantId,
            String tenantName,
            String appCode,
            String roleCode,
            String roleName,
            Scope readScope,
            Scope approveScope) {}

    record Event(
            String actorSubject,
            String targetSubject,
            String action,
            String detail,
            OffsetDateTime createdAt) {
        public String getLabel() {
            return switch (action) {
                case "CREATE" -> "创建用户";
                case "UPDATE_PROFILE" -> "编辑资料";
                case "ACTIVE" -> "启用账号";
                case "DISABLED" -> "禁用账号";
                case "RETIRED" -> "离职归档";
                case "RESET_PASSWORD" -> "重置密码";
                case "REVOKE_SESSIONS" -> "清除 SSO 会话";
                case "ADD_MEMBERSHIP" -> "加入租户或组织";
                case "REMOVE_MEMBERSHIP" -> "移出租户或组织";
                case "GRANT_ROLE" -> "授予角色";
                case "REVOKE_ROLE" -> "撤销角色";
                default -> action;
            };
        }
    }
}
