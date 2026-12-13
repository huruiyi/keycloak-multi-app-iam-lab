package demo.keycloak.ch08;

import java.util.*;
import java.util.stream.Collectors;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/admin")
@Profile("center")
class Management {
    private final JdbcClient db;
    private final AuthorizationCenter center;
    private final PolicyEditor editor;

    Management(JdbcClient db, AuthorizationCenter center, PolicyEditor editor) {
        this.db=db;
        this.center=center;
        this.editor=editor;
    }

    private String admin(Authentication auth) {
        return db.sql("select username from sys_user where subject=:sub and admin")
            .param("sub",auth.getName()).query(String.class).optional().orElseThrow(()->
                new ResponseStatusException(HttpStatus.FORBIDDEN,"仅权限管理员可使用此工作台，请切换为 iam-admin。"));
    }

    private List<Map<String,Object>> rows(String sql, Object... args) {
        return db.sql(sql).params(args).query().listOfRows();
    }

    @GetMapping("/model")
    @Transactional(readOnly=true, isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    Map<String,Object> model(Authentication auth,@RequestParam String app,@RequestParam int tenant) {
        admin(auth);
        var out = new LinkedHashMap<String,Object>();
        out.put("revision",db.sql("select revision from sys_version").query(Long.class).single());
        out.put("tenants",rows("select * from sys_tenant order by id"));
        out.put("orgs",rows("select id,name,parent from sys_org where tenant=? order by id",tenant));
        out.put("modules",rows("""
            select b.id,b.code,b.name,t.module is not null as enabled from sys_module b
            left join sys_tenant_module t on b.id=t.module and t.tenant=? where b.app=? order by b.sort_order,b.id
            """,tenant,app));
        out.put("menus",rows("""
            select m.id,m.module,m.folder,m.name,m.code,m.sort_order,m.enabled from sys_menu m
            join sys_module b on b.id=m.module where b.app=? order by b.sort_order,b.id,m.sort_order,m.id
            """,app));
        out.put("actions",rows("select * from sys_action order by position"));
        out.put("policies",rows("""
            select p.id,p.tenant,p.name,p.amount,(select count(*) from sys_grant g where g.policy=p.id) as grants,
              (select count(*) from assigned_role a where a.role_id=p.id) as members,
              (select count(*) from sys_role_package rp where rp.package_id=p.id) as refs
            from sys_policy p where app=? and (tenant=? or tenant is null) order by id
            """,app,tenant));
        out.put("users",rows("""
            select u.subject,u.name,u.username,m.org,m.post from sys_member m join sys_user u using(subject)
            where m.tenant=? order by u.subject
            """,tenant));
        out.put("bindings",rows("""
            select a.subject,a.role_id from sys_user_role a join sys_policy p on p.id=a.role_id
            where a.tenant=? and p.app=?
            """,tenant,app));
        out.put("posts",rows("""
            select a.post,a.role_id from sys_post_role a join sys_policy p on p.id=a.role_id
            where a.tenant=? and p.app=?
            """,tenant,app));
        return out;
    }

    @GetMapping("/policy")
    @Transactional(readOnly=true,isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    Map<String,Object> policy(Authentication auth,@RequestParam int id) {
        admin(auth);
        return Map.of("revision",db.sql("select revision from sys_version").query(Long.class).single(),
            "grants",rows("select menu,action,scope,custom_org from sys_grant where policy=? order by menu,action",id),
            "packages",rows("select package_id from sys_role_package where role_id=?",id),
            "inherited",rows("""
                select g.menu,g.action,g.scope,g.source_id from effective_grant g
                where g.role_id=? and g.source_id<>g.role_id
                """,id),
            "affected",rows("""
                select t.name tenant,p.name role,count(a.subject) members from sys_role_package rp
                join sys_policy p on p.id=rp.role_id join sys_tenant t on t.id=p.tenant
                left join assigned_role a on a.role_id=p.id where rp.package_id=? group by t.id,p.id
                """,id));
    }

    @GetMapping("/usage")
    List<Map<String,Object>> usage(Authentication auth,@RequestParam int tenant,@RequestParam int menu,
                                    @RequestParam String action) {
        admin(auth);
        return rows("""
            select p.name role,s.name source,g.scope,
              string_agg(distinct u.name,'、' order by u.name) users
            from effective_grant g join sys_policy p on p.id=g.role_id join sys_policy s on s.id=g.source_id
            left join assigned_role a on a.role_id=p.id left join sys_user u on a.subject=u.subject
            where p.tenant=? and g.menu=? and g.action=? group by p.id,s.id,g.scope order by p.id
            """,tenant,menu,action);
    }

    @GetMapping("/effective")
    Decision effective(Authentication auth,@RequestParam String subject,@RequestParam String app,@RequestParam int tenant) {
        admin(auth);
        return center.decide(subject,app,tenant);
    }

    @GetMapping("/events")
    List<Map<String,Object>> events(Authentication auth,@RequestParam String app,@RequestParam int tenant,
                                    @RequestParam(defaultValue="") String q,@RequestParam(defaultValue="0") int page) {
        admin(auth);
        return rows("""
            select revision,actor,tenant,action,detail,created_at from audit_event
            where app=? and (tenant=? or tenant is null) and (actor||action||detail) ilike ?
            order by revision desc limit 21 offset ?
            """,app,tenant,"%"+q+"%",Math.max(page,0)*20);
    }

    record Grant(int menu,String action,String scope,Integer customOrg) {}
    record Menu(int id,int module,String name,String folder,String code,int sortOrder,boolean enabled) {}
    record Change(String op,String app,int tenant,long revision,Integer id,String name,String code,String amount,
                  List<Grant> grants,List<Integer> ids,List<Menu> menus,String subject,String post,Boolean enabled) {}
    record Result(int id,String detail) {}

    @Transactional
    @PostMapping("/change")
    Result change(Authentication auth,@RequestBody Change c) {
        String actor=admin(auth);
        check(c.op!=null && ("erp".equals(c.app)||"oa".equals(c.app)) && c.tenant>0 && c.tenant<=3);
        long current=db.sql("select revision from sys_version for update").query(Long.class).single();
        if (c.revision!=current) throw new ResponseStatusException(HttpStatus.CONFLICT,
            "其他页面已更新配置，请刷新后核对变更。");
        boolean global=false;
        String action;
        Result result;
        switch(c.op) {
            case "save","copy","newRole","newPackage" -> {
                action=switch(c.op) {
                    case "save" -> "修改授权";
                    case "copy" -> "复制角色";
                    case "newPackage" -> "新建权限包";
                    default -> "新建角色";
                };
                check(c.op.startsWith("new") || c.id!=null);
                result=editor.edit(c);
                global=db.sql("select tenant is null from sys_policy where id=?").param(result.id).query(Boolean.class).single();
            }
            case "assign","post" -> {
                action=c.op.equals("post") ? "岗位授权" : "用户授权";
                result=assign(c);
            }
            case "saveModule" -> {
                check(valid(c.name) && c.id!=null);
                global=true;
                if (c.id==0) {
                    check(c.code!=null && c.code.matches("[a-z][a-z0-9_-]{0,39}"));
                    action="新增模块";
                    int id=db.sql("insert into sys_module(id,app,code,name) select max(id)+1,?,?,? from sys_module returning id")
                            .params(c.app,c.code,c.name.strip()).query(Integer.class).single();
                    db.sql("insert into sys_tenant_module values(?,?)").params(c.tenant,id).update();
                    result=new Result(id,c.name+" · "+c.code);
                } else {
                    action="修改模块";
                    String old=module(c.id,c.app);
                    db.sql("update sys_module set name=? where id=?").params(c.name.strip(),c.id).update();
                    result=new Result(c.id,old+" → "+c.name);
                }
            }
            case "module" -> {
                check(c.id!=null && c.enabled!=null);
                action=c.enabled ? "开通模块" : "关闭模块";
                String name=module(c.id,c.app);
                db.sql(c.enabled ? "insert into sys_tenant_module values (?,?) on conflict do nothing"
                    : "delete from sys_tenant_module where tenant=? and module=?").params(c.tenant,c.id).update();
                result=new Result(c.id,name);
            }
            case "menus" -> {
                action="维护菜单";
                global=true;
                result=saveMenus(c);
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"未知操作");
        }
        db.sql("update sys_version set revision=revision+1").update();
        db.sql("insert into audit_event(revision,actor,tenant,app,action,detail) values(?,?,?,?,?,?)")
            .params(current+1,actor,global ? null : c.tenant,c.app,action,result.detail).update();
        return result;
    }

    private Result assign(Change c) {
        boolean post=c.op.equals("post");
        String key=post ? c.post : c.subject;
        String target=db.sql("""
            select distinct case when :post then m.post else u.name||' ('||u.username||')' end
            from sys_member m join sys_user u using(subject)
            where m.tenant=:t and (case when :post then m.post else u.subject end)=:key
            """).param("post",post).param("key",key).param("t",c.tenant).query(String.class)
            .optional().orElseThrow(Management::invalid);
        check(c.ids!=null);
        var choices=db.sql("select id,name from sys_policy where tenant=? and app=? order by id")
                .params(c.tenant,c.app).query(Option.class).list();
        var selected=choices.stream().filter(r->c.ids.contains(r.id)).toList();
        check(selected.size()==c.ids.size());
        String table=post ? "sys_post_role" : "sys_user_role";
        String field=post ? "post" : "subject";
        String where=" where tenant=? and "+field+"=? and role_id in (select id from sys_policy where app=?)";
        var old=db.sql("select role_id from "+table+where).params(c.tenant,key,c.app).query(Integer.class).list();
        db.sql("delete from "+table+where).params(c.tenant,key,c.app).update();
        for (Option r:selected) {
            db.sql("insert into "+table+"(tenant,"+field+",role_id) values(?,?,?)").params(c.tenant,key,r.id).update();
        }
        return new Result(0,target+" · "+names(choices.stream().filter(r->old.contains(r.id)).toList())+" → "+names(selected));
    }

    record Option(int id,String name) {}
    private String names(List<Option> opts) {
        return opts.isEmpty() ? "无" : opts.stream().map(Option::name).collect(Collectors.joining("、"));
    }
    private String module(int id,String app) {
        return db.sql("select name from sys_module where id=? and app=?").params(id,app)
                .query(String.class).optional().orElseThrow(Management::invalid);
    }

    private Result saveMenus(Change c) {
        check(c.menus!=null && !c.menus.isEmpty() && c.menus.size()<=2000);
        List<String> changes=new ArrayList<>();
        for(Menu m:c.menus) {
            String label=module(m.module,c.app);
            check(valid(m.name)&&valid(m.folder)&&m.code!=null&&m.code.matches("[a-z][a-z0-9_-]{0,39}:[a-z][a-z0-9_-]{0,39}"));
            if (m.id==0) {
                db.sql("insert into sys_menu(module,name,folder,code,sort_order,enabled) values(?,?,?,?,?,?)")
                    .params(m.module,m.name.strip(),m.folder.strip(),m.code,m.sortOrder,m.enabled).update();
            } else {
                // 编码用于接口映射及业务数据关联，移动或改名时不变。
                check(db.sql("""
                    update sys_menu set module=?,name=?,folder=?,sort_order=?,enabled=?
                    where id=? and code=? and module in (select id from sys_module where app=?)
                    """).params(m.module,m.name.strip(),m.folder.strip(),m.sortOrder,m.enabled,m.id,m.code,c.app).update()==1);
            }
            changes.add(label+"/"+m.folder+"/"+m.name+" · "+(m.enabled?"启用":"停用"));
        }
        return new Result(0,String.join("，",changes));
    }

    static boolean valid(String s) {return s!=null && !s.isBlank() && s.length()<=48;}
    static void check(boolean condition) { if(!condition) throw invalid(); }
    static ResponseStatusException invalid(){
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,"配置项无效，请核对租户、应用和授权范围。");
    }
}
