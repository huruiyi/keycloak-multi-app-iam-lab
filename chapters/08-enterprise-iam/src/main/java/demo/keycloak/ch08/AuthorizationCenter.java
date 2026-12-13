package demo.keycloak.ch08;

import java.util.*;
import java.time.Duration;
import demo.keycloak.ch08.Decision.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

@RestController
@Profile("center")
class AuthorizationCenter {
    private static final Logger LOG = LoggerFactory.getLogger(AuthorizationCenter.class);
    private final JdbcClient db;
    private final StringRedisTemplate redis;
    private final JsonMapper mapper;

    AuthorizationCenter(JdbcClient db, StringRedisTemplate redis, JsonMapper mapper) {
        this.db = db;
        this.redis = redis;
        this.mapper = mapper;
    }

    @GetMapping("/internal/context")
    Decision context(@AuthenticationPrincipal Jwt token, @RequestParam(required=false) Integer tenantId) {
        return decide(token.getSubject(), token.getClaimAsString("azp"), tenantId);
    }

    Decision decide(String subject, String app, Integer selected) {
        var member = db.sql("""
            select u.username, u.name, m.tenant, m.org, v.revision
            from sys_user u join sys_member m using(subject) cross join sys_version v
            where u.subject=:sub and (:tenant=0 or m.tenant=:tenant) order by m.tenant limit 1
            """).param("sub",subject).param("tenant",selected==null ? 0 : selected)
                .query(Member.class).optional().orElseThrow(() ->
                    new ResponseStatusException(HttpStatus.FORBIDDEN,"当前用户不属于该租户"));
        // 数据库中的版本随授权事务一起提交。Redis 不可用时仍从当前数据库计算。
        String key = "iam08:" + member.revision + ":" + app + ":" + member.tenant + ":" + subject;
        try {
            String cached = redis.opsForValue().get(key);
            if (cached != null) return mapper.readValue(cached,Decision.class);
        } catch (RuntimeException ex) {
            LOG.warn("权限缓存读取失败，回源数据库 {}", ex.getClass().getSimpleName());
        }
        var result = load(member,subject,app);
        try {
            redis.opsForValue().set(key,mapper.writeValueAsString(result),Duration.ofMinutes(4));
        } catch (RuntimeException ex) {
            LOG.warn("权限缓存写入失败 {}",ex.getClass().getSimpleName());
        }
        return result;
    }

    private Decision load(Member user, String subject, String app) {
        var tenants = db.sql("""
            select t.id,t.name from sys_tenant t join sys_member m on t.id=m.tenant
            where m.subject=:s order by t.id
            """).param("s",subject).query(Choice.class).list();
        var departments = db.sql("select id,name from sys_org where tenant=:t order by id")
                .param("t",user.tenant).query(Choice.class).list();
        var subtree = db.sql("""
            with recursive tree(id) as (select cast(:org as int) union
            select o.id from sys_org o join tree t on t.id=o.parent where o.tenant=:tenant)
            select id from tree
            """).param("org",user.org).param("tenant",user.tenant).query(Integer.class).list();
        var roles = db.sql("""
            select p.name from assigned_role a join sys_policy p on p.id=a.role_id and p.tenant=a.tenant
            where a.tenant=:t and a.subject=:s and p.app=:app order by p.id
            """).param("s",subject).param("t",user.tenant).param("app",app).query(String.class).list();
        Map<String,List<Rule>> rules = new LinkedHashMap<>();
        Map<String,Menu> menus = new LinkedHashMap<>();
        db.sql("""
            select m.code,m.name,b.name as module,b.code as module_code,m.folder,g.action,g.scope,g.custom_org,p.amount,
                   case when p.id=src.id then p.name else p.name || ' / ' || src.name end as source
            from assigned_role a join sys_policy p on p.id=a.role_id and p.tenant=a.tenant
            join effective_grant g on g.role_id=p.id join sys_policy src on src.id=g.source_id and src.app=p.app
            join sys_menu m on m.id=g.menu and m.enabled join sys_module b on b.id=m.module and b.app=p.app
            join sys_tenant_module tm on tm.module=b.id and tm.tenant=a.tenant
            where a.tenant=:t and a.subject=:s and p.app=:app order by b.sort_order,b.id,m.sort_order,m.id,p.id
            """).param("t",user.tenant).param("s",subject).param("app",app).query((rs,row)->{
                String code = rs.getString("code"), action = rs.getString("action");
                if ("read".equals(action)) menus.put(code,new Menu(code,rs.getString("name"),
                        rs.getString("module"),rs.getString("module_code"),rs.getString("folder")));
                rules.computeIfAbsent(code+":"+action,k->new ArrayList<>()).add(new Rule(
                        rs.getString("scope"),rs.getObject("custom_org", Integer.class),
                        rs.getString("amount"),rs.getString("source")));
                return row;
            }).list();
        return new Decision(subject,user.username,user.name,app,user.tenant,user.org,tenants,departments,
                subtree,roles,List.copyOf(menus.values()),rules,user.revision);
    }

    private record Member(String username,String name,int tenant,int org,long revision) {}
}
