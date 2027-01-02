package demo.keycloak.ch08;

import static demo.keycloak.ch08.Decision.Menu;
import static demo.keycloak.ch08.Decision.Rule;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.oauth2.jwt.Jwt;

import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@org.springframework.stereotype.Service
@Profile("center")
class AuthorizationCenter {
    private static final Logger LOG = LoggerFactory.getLogger(AuthorizationCenter.class);
    private final AuthorizationMapper db;
    private final StringRedisTemplate redis;
    private final JsonMapper mapper;

    AuthorizationCenter(AuthorizationMapper db, StringRedisTemplate redis, JsonMapper mapper) {
        this.db = db;
        this.redis = redis;
        this.mapper = mapper;
    }

    Decision context(Jwt token, Integer tenantId) {
        return decide(token.getSubject(), token.getClaimAsString("azp"), tenantId);
    }

    @org.springframework.beans.factory.annotation.Value("${demo.stage:8}")
    private int stage;

    Decision fresh(String subject, String app, int tenant) {
        return load(db.member(subject, tenant).orElseThrow(Management::invalid), subject, app);
    }

    Decision decide(String subject, String app, Integer selected) {
        var member =
                db.member(subject, selected == null ? 0 : selected)
                        .orElseThrow(
                                () ->
                                        new BusinessException(
                                                BusinessException.Kind.DENIED, "当前用户不属于该租户"));
        // Expiry is checked by PostgreSQL even before the reaper runs.
        if (stage >= 12) return load(member, subject, app);
        // 数据库中的版本随授权事务一起提交。Redis 不可用时仍从当前数据库计算。
        String key = "iam08:" + member.revision + ":" + app + ":" + member.tenant + ":" + subject;
        try {
            String cached = redis.opsForValue().get(key);
            if (cached != null) {
                return mapper.readValue(cached, Decision.class);
            }
        } catch (RuntimeException ex) {
            LOG.warn("权限缓存读取失败，回源数据库 {}", ex.getClass().getSimpleName());
        }
        var result = load(member, subject, app);
        try {
            redis.opsForValue().set(key, mapper.writeValueAsString(result), Duration.ofMinutes(4));
        } catch (RuntimeException ex) {
            LOG.warn("权限缓存写入失败 {}", ex.getClass().getSimpleName());
        }
        return result;
    }

    private Decision load(Member user, String subject, String app) {
        var tenants = db.tenants(subject);
        var departments = db.departments(user.tenant);
        var subtree = db.subtree(user.org, user.tenant);
        var roles = db.roles(subject, user.tenant, app);
        Map<String, List<Rule>> rules = new LinkedHashMap<>();
        Map<String, Menu> menus = new LinkedHashMap<>();
        for (var row : db.rules(user.tenant, subject, app)) {
            String code = row.code(), action = row.action();
            if ("read".equals(action)) {
                menus.put(
                        code,
                        new Menu(code, row.name(), row.module(), row.moduleCode(), row.folder()));
            }
            rules.computeIfAbsent(code + ":" + action, k -> new ArrayList<>())
                    .add(
                            new Rule(
                                    row.scope(), row.customOrg(),
                                    row.amount(), row.source()));
        }
        return new Decision(
                subject,
                user.username,
                user.name,
                app,
                user.tenant,
                user.org,
                tenants,
                departments,
                subtree,
                roles,
                List.copyOf(menus.values()),
                rules,
                user.revision);
    }

    record Member(String username, String name, int tenant, int org, long revision) {}
}
