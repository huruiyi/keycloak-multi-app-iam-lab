package demo.keycloak.ch06;

import java.time.OffsetDateTime;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import demo.keycloak.ch06.Directory.Profile;
import demo.keycloak.ch06.Permissions.Scope;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.server.ResponseStatusException;

@Controller
@org.springframework.context.annotation.Profile("center")
class LifecycleController {
    private final JdbcClient jdbc;
    private final Directory directory;
    private final Permissions permissions;
    private final KeycloakAdmin keycloak;
    private final TransactionTemplate transaction;

    LifecycleController(JdbcClient jdbc, Directory directory, Permissions permissions, KeycloakAdmin keycloak,
                        TransactionTemplate transaction) {
        this.jdbc = jdbc;
        this.directory = directory;
        this.permissions = permissions;
        this.keycloak = keycloak;
        this.transaction = transaction;
    }

    @GetMapping("/admin")
    String dashboard(Authentication authentication, Model model) {
        String actor = requireAdmin(authentication);
        var accounts = jdbc.sql("""
                select id, keycloak_user_id, username, real_name, email, phone, status, administrator
                from sys_user order by id
                """).query(Profile.class).list();
        model.addAttribute("accounts", accounts);
        var users = accounts.stream().collect(Collectors.toMap(Profile::keycloakUserId, Profile::username));
        model.addAttribute("operator", users.get(actor));
        model.addAttribute("usernames", users);
        model.addAttribute("targets", accounts.stream()
                .filter(account -> !account.administrator() && !account.status().equals("RETIRED")).toList());
        model.addAttribute("tenants", jdbc.sql("select id, tenant_name as name from sys_tenant order by id")
                .query(TenantOption.class).list());
        model.addAttribute("organizations", jdbc.sql("""
                select tenant_id, id, org_name as name from sys_org order by tenant_id, id
                """).query(OrganizationOption.class).list());
        var memberships = jdbc.sql("""
                select u.keycloak_user_id as subject, u.username, t.tenant_name, t.id as tenant_id,
                       string_agg(o.org_name, '、' order by o.id) as organizations
                from sys_user_tenant m join sys_user u on u.id = m.user_id join sys_tenant t on t.id = m.tenant_id
                left join sys_user_org a on a.user_id = m.user_id and a.tenant_id = m.tenant_id
                left join sys_org o on o.tenant_id = a.tenant_id and o.id = a.org_id
                group by u.id, t.id order by u.id, t.id
                """).query(Membership.class).list();
        model.addAttribute("memberships", memberships);
        model.addAttribute("userTenants", memberships.stream().collect(Collectors.groupingBy(
                Membership::subject, Collectors.mapping(Membership::tenantName, Collectors.toList()))));
        model.addAttribute("grants", jdbc.sql("""
                select g.subject, u.username, g.tenant_id, t.tenant_name, g.app_code, g.role_code, r.name as role_name,
                       reading.data_scope as read_scope, approval.data_scope as approve_scope
                from sys_user_role g
                join sys_user u on u.keycloak_user_id = g.subject
                join sys_tenant t on t.id = g.tenant_id
                join sys_role r on r.app_code = g.app_code and r.code = g.role_code
                left join sys_role_permission reading on reading.app_code = r.app_code
                    and reading.role_code = r.code and reading.permission_code = 'records:read'
                left join sys_role_permission approval on approval.app_code = r.app_code
                    and approval.role_code = r.code and approval.permission_code = 'records:approve'
                order by u.id, g.tenant_id, g.app_code, g.role_code
                """).query(Grant.class).list());
        model.addAttribute("rolesByApp", Map.of("app-a", permissions.catalog("app-a"),
                "app-b", permissions.catalog("app-b")));
        model.addAttribute("events", jdbc.sql("""
                select actor_subject, target_subject, action, detail, created_at
                from audit_event order by id desc limit 50
                """).query(Event.class).list());
        return "lifecycle";
    }

    @PostMapping("/admin/create")
    String create(Authentication authentication, @RequestParam String username, @RequestParam String realName,
                  @RequestParam String email, RedirectAttributes redirect) {
        String actor = requireAdmin(authentication);
        String subject = keycloak.create(required(username), required(realName), required(email));
        try {
            transaction.executeWithoutResult(status -> {
                jdbc.sql("""
                        insert into sys_user (keycloak_user_id, username, real_name, email, status)
                        values (:subject, :username, :name, :email, 'DISABLED')
                        """).param("subject", subject).param("username", username.trim())
                        .param("name", realName.trim()).param("email", email.trim()).update();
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
        return userPage(redirect, subject, "账号已创建，请设置临时密码并分配租户和角色");
    }

    @PostMapping("/admin/profile")
    synchronized String profile(Authentication authentication, @RequestParam String target, @RequestParam String realName,
                                @RequestParam String email, @RequestParam(defaultValue = "") String phone,
                                RedirectAttributes redirect) {
        String actor = requireAdmin(authentication);
        managed(target, false);
        keycloak.update(target, Map.of("lastName", required(realName), "email", required(email)));
        transaction.executeWithoutResult(status -> {
            jdbc.sql("update sys_user set real_name = :name, email = :email, phone = :phone where keycloak_user_id = :id")
                    .param("name", realName.trim()).param("email", email.trim()).param("phone", phone.trim())
                    .param("id", target).update();
            audit(actor, target, "UPDATE_PROFILE", "");
        });
        return userPage(redirect, target, "用户资料已保存");
    }

    @PostMapping("/admin/status")
    synchronized String setStatus(Authentication authentication, @RequestParam String target, @RequestParam String action,
                                  RedirectAttributes redirect) {
        String actor = requireAdmin(authentication);
        if (!Set.of("ACTIVE", "DISABLED", "RETIRED").contains(action)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "无效的账号状态");
        }
        Profile profile = managed(target, action.equals("RETIRED"));
        boolean enable = action.equals("ACTIVE");
        if (enable) {
            keycloak.update(target, Map.of("enabled", true));
        }
        transaction.executeWithoutResult(status -> {
            jdbc.sql("update sys_user set status = :status where id = :id")
                    .param("id", profile.id()).param("status", action).update();
            if (action.equals("RETIRED")) {
                jdbc.sql("delete from sys_user_role where subject = :id").param("id", target).update();
                jdbc.sql("delete from sys_user_tenant where user_id = :id").param("id", profile.id()).update();
            }
            audit(actor, target, action, "");
        });
        if (!enable) {
            keycloak.update(target, Map.of("enabled", false));
            revoke(actor, target);
        }
        return userPage(redirect, target, "账号状态已更新");
    }

    @PostMapping("/admin/password")
    synchronized String password(Authentication authentication, @RequestParam String target,
                                 @RequestParam String password, RedirectAttributes redirect) {
        String actor = requireAdmin(authentication);
        managed(target, false);
        if (password.isBlank() || password.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "临时密码不能为空，最多 100 个字符");
        }
        keycloak.resetPassword(target, password);
        audit(actor, target, "RESET_PASSWORD", "");
        revoke(actor, target);
        return userPage(redirect, target, "已设置临时密码并清除登录会话");
    }

    @PostMapping("/admin/sessions")
    String sessions(Authentication authentication, @RequestParam String target, RedirectAttributes redirect) {
        String actor = requireAdmin(authentication);
        managed(target, true);
        revoke(actor, target);
        return userPage(redirect, target, "已清除该用户的 SSO 会话");
    }

    private String userPage(RedirectAttributes redirect, String target, String message) {
        redirect.addFlashAttribute("selectedUser", target);
        redirect.addFlashAttribute("message", message);
        return "redirect:/admin";
    }

    @PostMapping("/admin/membership")
    synchronized String membership(Authentication authentication, @RequestParam String target, @RequestParam long tenant,
                                   @RequestParam long organization, @RequestParam boolean grant,
                                   @RequestParam(defaultValue = "false") boolean confirmed,
                                   RedirectAttributes redirect) {
        String actor = requireAdmin(authentication);
        Profile profile = managed(target, false);
        if (!grant && organization == 0 && !confirmed) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请先确认移除整个租户");
        }
        boolean exists = jdbc.sql("""
                select exists(select 1 from sys_tenant t where t.id = :tenant
                   and (:org = 0 or exists (select 1 from sys_org o where o.tenant_id = t.id and o.id = :org)))
                """).param("tenant", tenant).param("org", organization).query(Boolean.class).single();
        if (!exists) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "租户或组织不存在");
        }
        boolean changed = transaction.execute(status -> {
            int affected = 0;
            if (grant) {
                affected = jdbc.sql("insert into sys_user_tenant values (:user, :tenant) on conflict do nothing")
                        .param("user", profile.id()).param("tenant", tenant).update();
            }
            if (organization != 0) {
                String sql = grant ? "insert into sys_user_org values (:user, :tenant, :org) on conflict do nothing"
                        : "delete from sys_user_org where user_id = :user and tenant_id = :tenant and org_id = :org";
                affected += jdbc.sql(sql).param("user", profile.id()).param("tenant", tenant).param("org", organization).update();
            } else if (!grant) {
                affected = jdbc.sql("delete from sys_user_role where subject = :user and tenant_id = :tenant")
                        .param("user", target).param("tenant", tenant).update();
                affected += jdbc.sql("delete from sys_user_tenant where user_id = :user and tenant_id = :tenant")
                        .param("user", profile.id()).param("tenant", tenant).update();
            }
            if (affected > 0) {
                audit(actor, target, grant ? "ADD_MEMBERSHIP" : "REMOVE_MEMBERSHIP", tenant + "/" + organization);
            }
            return affected > 0;
        });
        String scope = organization == 0 ? "租户" : "组织";
        String message = grant ? "已加入" + scope : "已从" + scope + "移除";
        if (!changed) {
            message = grant ? "该用户已加入此" + scope : "该用户不属于此" + scope;
        }
        redirect.addFlashAttribute("message", message);
        redirect.addFlashAttribute("selectedUser", target);
        redirect.addFlashAttribute("selectedTenant", tenant);
        return "redirect:/admin#membership";
    }

    @PostMapping("/admin/authorization")
    synchronized String authorization(Authentication authentication, @RequestParam String target, @RequestParam long tenant,
                                      @RequestParam String app, @RequestParam String role, @RequestParam boolean grant,
                                      RedirectAttributes redirect) {
        String actor = requireAdmin(authentication);
        Profile profile = managed(target, false);
        if ((!app.equals("app-a") && !app.equals("app-b")) || !jdbc.sql("""
                select exists(select 1 from sys_user_tenant where user_id = :user and tenant_id = :tenant)
                """).param("user", profile.id()).param("tenant", tenant).query(Boolean.class).single()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "用户须属于该租户，应用须为 App A 或 App B");
        }
        boolean changed = transaction.execute(status -> {
            boolean updated = permissions.change(target, tenant, app, role, grant);
            if (updated) {
                audit(actor, target, grant ? "GRANT_ROLE" : "REVOKE_ROLE", tenant + "/" + app + "/" + role);
            }
            return updated;
        });
        redirect.addFlashAttribute("selectedUser", target);
        redirect.addFlashAttribute("selectedTenant", tenant);
        redirect.addFlashAttribute("selectedApp", app);
        String result = grant ? "已授予角色" : "已撤销角色";
        if (!changed) {
            result = grant ? "该用户已拥有此角色" : "该角色已撤销";
        }
        redirect.addFlashAttribute("message", result);
        return "redirect:/admin#authorization";
    }

    private String requireAdmin(Authentication authentication) {
        String subject = authentication.getName();
        if (!directory.activeProfile(subject).administrator()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "需要用户中心管理员权限");
        }
        return subject;
    }

    private Profile managed(String subject, boolean allowRetired) {
        var profile = jdbc.sql("""
                select id, keycloak_user_id, username, real_name, email, phone, status, administrator
                from sys_user where keycloak_user_id = :subject
                """).param("subject", subject).query(Profile.class).optional()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "用户不存在"));
        if (profile.administrator() || (!allowRetired && profile.status().equals("RETIRED"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无法通过此操作管理该账号");
        }
        return profile;
    }

    private String required(String value) {
        String text = value.trim();
        if (text.isEmpty() || text.length() > 254) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "字段须为 1 到 254 个字符");
        }
        return text;
    }

    private void revoke(String actor, String target) {
        keycloak.logout(target);
        audit(actor, target, "REVOKE_SESSIONS", "");
    }

    private void audit(String actor, String target, String action, String detail) {
        jdbc.sql("insert into audit_event (actor_subject, target_subject, action, detail) values (:actor, :target, :action, :detail)")
                .param("actor", actor).param("target", target).param("action", action).param("detail", detail).update();
    }

    record TenantOption(long id, String name) {}

    record OrganizationOption(long tenantId, long id, String name) {}

    record Membership(String subject, String username, String tenantName, long tenantId, String organizations) {}

    record Grant(String subject, String username, long tenantId, String tenantName, String appCode,
                 String roleCode, String roleName, Scope readScope, Scope approveScope) {}

    record Event(String actorSubject, String targetSubject, String action, String detail, OffsetDateTime createdAt) {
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
