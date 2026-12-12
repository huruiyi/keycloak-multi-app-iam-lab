package demo.keycloak.ch08;

import java.util.*;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;
import static demo.keycloak.ch08.Management.*;

@Service
@Profile("center")
class PolicyEditor {
    private final JdbcClient db;
    private final JsonMapper mapper;
    PolicyEditor(JdbcClient db,JsonMapper mapper) {this.db=db; this.mapper=mapper;}

    record Policy(int id,String name,Integer tenant,String amount) {}

    Result edit(Change c) {
        if (c.op().startsWith("new")) {
            check(valid(c.name()));
            int id=create(c,c.op().equals("newPackage") ? null : c.tenant(),"HIDDEN");
            return new Result(id,c.name());
        }
        Policy p=db.sql("""
            select id,name,tenant,amount from sys_policy where id=? and app=? and (tenant=? or tenant is null)
            """).params(c.id(),c.app(),c.tenant()).query(Policy.class).optional().orElseThrow(Management::invalid);
        if (c.op().equals("copy")) {
            check(p.tenant!=null && valid(c.name()));
            int id=create(c,p.tenant,p.amount);
            db.sql("insert into sys_grant select ?,menu,action,scope,custom_org from sys_grant where policy=?")
                .params(id,p.id).update();
            db.sql("insert into sys_role_package select ?,package_id from sys_role_package where role_id=?")
                .params(id,p.id).update();
            return new Result(id,p.name+" → "+c.name());
        }
        check(c.grants()!=null && c.grants().size()<=50000 && c.ids()!=null && valid(c.name()));
        check(p.tenant!=null || (c.ids().isEmpty() && "HIDDEN".equals(c.amount())));
        var log=new StringBuilder(p.name);
        if (!p.name.equals(c.name())) log.append(" → ").append(c.name());
        if (!p.amount.equals(c.amount())) log.append(" · 金额 ").append(p.amount).append(" → ").append(c.amount());
        db.sql("update sys_policy set name=?,amount=? where id=?").params(c.name().strip(),c.amount(),c.id()).update();
        var prev=db.sql("select package_id from sys_role_package where role_id=? order by package_id")
                .param(p.id).query(Integer.class).list();
        if (!prev.equals(c.ids().stream().sorted().toList())) {
            log.append(" · 权限包 ").append(prev).append(" → ").append(c.ids());
            db.sql("delete from sys_role_package where role_id=?").param(p.id).update();
            for(int id:c.ids()) {
                check(db.sql("insert into sys_role_package select ?,id from sys_policy where id=? and app=? and tenant is null")
                    .params(p.id,id,c.app()).update()==1);
            }
        }
        if (!c.grants().isEmpty()) apply(c,p,log);
        return new Result(p.id,log.toString());
    }

    private int create(Change c,Integer tenant,String amount) {
        return db.sql("insert into sys_policy(app,tenant,name,amount) values(?,?,?,?) returning id")
            .params(c.app(),tenant,c.name().strip(),amount).query(Integer.class).single();
    }

    // 整批校验后只更新差异项，空范围表示撤销。调用方持有版本行锁。
    private void apply(Change c, Policy p, StringBuilder log) {
        db.sql("""
            create temporary table pending_grant (
                menu int,action text,scope text not null,custom_org int,primary key(menu,action)
            ) on commit drop
            """).update();
        db.sql("""
            insert into pending_grant
            select menu,action,scope,"customOrg" from jsonb_to_recordset(cast(? as jsonb))
                as x(menu int,action text,scope text,"customOrg" int)
            """).param(mapper.writeValueAsString(c.grants())).update();
        var diff=db.sql("""
            select m.name||' / '||a.label||'  '||coalesce(g.scope,'—')||coalesce('#'||g.custom_org,'')
                ||' → '||coalesce(nullif(x.scope,''),'—')||coalesce('#'||x.custom_org,'')
            from pending_grant x join sys_menu m on m.id=x.menu join sys_module b on m.module=b.id
            join sys_action a on a.code=x.action
            left join sys_grant g on g.policy=? and g.menu=x.menu and g.action=x.action
            where b.app=? and (x.custom_org is null or exists
                (select 1 from sys_org o where o.id=x.custom_org and o.tenant=?))
            order by m.id,a.position
            """).params(p.id,c.app(),p.tenant).query(String.class).list();
        check(diff.size()==c.grants().size());
        db.sql("""
            delete from sys_grant g using pending_grant x
            where g.policy=? and g.menu=x.menu and g.action=x.action and x.scope=''
            """).param(p.id).update();
        db.sql("""
            insert into sys_grant select ?,menu,action,scope,custom_org from pending_grant where scope<>''
            on conflict (policy,menu,action) do update set scope=excluded.scope,custom_org=excluded.custom_org
            """).param(p.id).update();
        log.append(" · ").append(diff.size()).append(" 项\n").append(String.join("\n",diff));
    }
}
