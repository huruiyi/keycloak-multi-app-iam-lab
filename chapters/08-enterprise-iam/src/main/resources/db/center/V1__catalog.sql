create table sys_application(code text primary key, name text not null);
insert into sys_application values ('erp','ERP 业务平台'),('oa','OA 协同办公'),('center','统一权限中心');
create table sys_tenant(id int primary key, name text not null);
insert into sys_tenant values (1,'北辰科技'),(2,'海岳集团'),(3,'远山商贸');

create table sys_module(
    id int primary key, app text not null references sys_application, code text unique not null, name text not null
);
insert into sys_module values
 (1,'erp','purchase','采购管理'), (2,'erp','stock','库存管理'), (3,'erp','sales','销售管理'),
 (4,'erp','finance','财务管理'), (5,'erp','production','生产管理'), (6,'erp','quality','质量管理'),
 (7,'erp','supplier','供应商管理'), (8,'erp','contract','合同管理'), (9,'erp','asset','资产管理'),
 (10,'erp','logistics','物流管理'), (11,'erp','plan','计划管理'), (12,'erp','project','项目管理'),
 (13,'erp','cost','成本管理'), (14,'erp','budget','预算管理'), (15,'erp','equipment','设备管理'),
 (16,'erp','retail','零售管理'), (17,'erp','settle','结算管理'), (18,'erp','customer','客户管理'),
 (19,'erp','service','售后管理'), (20,'erp','data','主数据管理'),
 (21,'oa','office','行政办公'), (22,'oa','hr','人事管理'), (23,'oa','attendance','考勤管理'),
 (24,'oa','meeting','会议管理'), (25,'oa','travel','差旅管理'), (26,'oa','document','公文管理'),
 (27,'oa','archive','档案管理'), (28,'oa','train','培训管理'), (29,'oa','vehicle','车辆管理'),
 (30,'oa','facility','后勤管理');
create table sys_tenant_module(
    tenant int references sys_tenant, module int references sys_module, primary key(tenant,module)
);
insert into sys_tenant_module select t.id,m.id from sys_tenant t cross join sys_module m
where t.id<>3 or m.id not in (4,12,14,28);

create table sys_menu(
    id int generated always as identity primary key,
    module int not null references sys_module,
    folder text not null, name text not null,
    code text not null unique, sort_order int not null, enabled boolean not null default true,
    unique(module,folder,name)
);
-- 20 × 34 + 10 × 32 个实际可授权的业务入口。权限码与展示路径独立。
insert into sys_menu(module,folder,name,code,sort_order)
select m.id,
    case when n<=10 then '业务办理' when n<=18 then '基础资料' when n<=26 then '流程管理' else '统计分析' end,
    case when m.id=1 and n<=10 then (array['采购订单','采购申请','采购入库','采购退货','采购询价','采购合同','采购对账','采购付款','采购计划','采购变更'])[n]
         when m.id=2 and n<=4 then (array['入库单','出库单','库存盘点','仓库调拨'])[n]
         when m.id=21 and n<=4 then (array['费用报销','用品领用','用印申请','访客登记'])[n]
         else regexp_replace(m.name,'管理$','') || (array['登记','申请','执行单','退回单','核算单','协议','对账单','付款单','计划单','变更单',
             '类型','分组','分类目录','标签','关联单位','模板','字典','负责人',
             '初审','复核','签收','交接','异常登记','作废申请','归档','回访',
             '日报','月报','明细表','汇总表','趋势分析','进度表','季度报告','年度报告'])[n] end,
    m.code || ':' || case when m.id=2 and n=1 then 'receipt' when m.id=21 and n=1 then 'expense'
          else (array['order','request','execute','return','quote','contract','reconcile','payment','plan','change',
             'type','group','category','tag','partner','template','dictionary','owner',
             'review','verify','sign','transfer','exception','cancel','archive','visit',
             'daily','monthly','detail','summary','trend','progress','quarter','annual'])[n] end,
    n*10
from sys_module m cross join lateral generate_series(1,case when m.app='erp' then 34 else 32 end) n
order by m.id,n;

create table sys_action (
    code text primary key, label text not null, method text not null, suffix text not null, position int not null unique
);
insert into sys_action values
 ('read','查看','GET','',1), ('create','新增','POST','',2), ('update','编辑','PUT','/{id}',3),
 ('delete','删除','DELETE','/{id}',4), ('approve','审核','POST','/{id}/approve',5),
 ('reject','驳回','POST','/{id}/reject',6), ('import','导入','POST','/import',7), ('export','导出','GET','/export',8);
-- 通过实际业务路由模板派生权限与接口目录，避免单独维护八千条 URL。
create view sys_permission as
select m.id menu, m.code || ':' || a.code code, a.code action, a.label, a.method,
       '/api/documents/' || m.code || a.suffix path
from sys_menu m cross join sys_action a;

create table sys_org(
    id int primary key, tenant int not null references sys_tenant, name text not null,
    parent int references sys_org, unique(tenant,id)
);
insert into sys_org
select n, (n-1)%3+1,
    case when n<=3 then '总部' when n<=6 then '采购部' when n<=9 then '财务部'
         when n<=12 then '仓储部' else '业务' || ((n-13)/3+1) || '组' end,
    case when n<=3 then null when n<=12 then (n-1)%3+1 else 4+(n-13)%9 end
from generate_series(1,100) n;
create table sys_user(
    subject text primary key, username text not null unique, name text not null, admin boolean not null default false
);
insert into sys_user values
 ('00000000-0000-4000-8000-000000000101','zhangsan','张三',false),
 ('00000000-0000-4000-8000-000000000102','lisi','李四',false),
 ('00000000-0000-4000-8000-000000000103','iam-admin','权限管理员',true);
-- 其余为演示批量授权与用户检索的目录成员，不创建可登录的 Keycloak 凭据。
insert into sys_user select 'staff-'||n, 'staff'||n, '员工 '||n, false from generate_series(1001,1197) n;
create table sys_member(
    subject text references sys_user, tenant int, org int not null, post text not null,
    primary key(subject,tenant), foreign key(tenant,org) references sys_org(tenant,id)
);
insert into sys_member select subject, t.id, t.id + case username when 'zhangsan' then 3 when 'lisi' then 6 else 0 end,
    case username when 'zhangsan' then '业务主管' when 'lisi' then '业务专员' else '平台管理员' end
    from sys_user cross join sys_tenant t where username in ('zhangsan','lisi','iam-admin');
insert into sys_member select 'staff-'||n,(n-1)%3+1,13+(n-1)%87,
    (array['业务专员','部门助理','财务专员','仓库专员'])[1+n%4] from generate_series(1001,1197) n;

-- 角色属于租户和应用，权限包是同一应用可复用的模板。
create table sys_policy (
    id int generated always as identity primary key, app text not null references sys_application,
    tenant int references sys_tenant, name text not null,
    amount text not null default 'HIDDEN' check(amount in ('HIDDEN','VIEW','EDIT')),
    unique nulls not distinct(app,tenant,name)
);
create table sys_grant (
    policy int references sys_policy, menu int references sys_menu, action text references sys_action,
    scope text not null check(scope in ('OWN','DEPT','TREE','TENANT','CUSTOM')), custom_org int references sys_org,
    check ((scope='CUSTOM')=(custom_org is not null)),
    primary key(policy,menu,action)
);
create index grant_menu on sys_grant(menu,action);
create table sys_role_package(role_id int references sys_policy, package_id int references sys_policy, primary key(role_id,package_id));
create table sys_user_role(
    subject text, tenant int, role_id int references sys_policy, primary key(subject,tenant,role_id),
    foreign key(subject,tenant) references sys_member
);
create table sys_post_role(
    tenant int references sys_tenant, post text, role_id int references sys_policy,
    primary key(tenant,post,role_id)
);
create view assigned_role as
select subject, tenant, role_id from sys_user_role
union select m.subject, m.tenant, p.role_id from sys_member m join sys_post_role p using(tenant,post);
create view effective_grant as
select p.id role_id, p.id source_id, g.menu, g.action, g.scope, g.custom_org
from sys_policy p join sys_grant g on p.id=g.policy where p.tenant is not null
union all
select rp.role_id, rp.package_id, g.menu, g.action, g.scope, g.custom_org
from sys_role_package rp join sys_grant g on rp.package_id=g.policy;

insert into sys_policy(app,tenant,name,amount)
select a.app,t.id,
 case when a.app='erp' then (array['采购主管','采购专员','库存管理员','采购审核员','销售主管','财务主管','采购审计','业务查询员','数据管理员','运营经理'])[n]
      else (array['行政主管','行政专员','人事主管','差旅专员','部门经理','综合助理','行政审计'])[n] end,
 case when n in (1,2,3,5,6) then 'EDIT' when n in (4,7) then 'VIEW' else 'HIDDEN' end
from sys_tenant t cross join (values ('erp'),('oa')) a(app)
cross join lateral generate_series(1,case when a.app='erp' then 10 when t.id=3 then 6 else 7 end) n
order by t.id,a.app,n;
insert into sys_policy(app,name) select app,name||' · 查询包' from sys_module order by id;
insert into sys_grant select 50+m.module,m.id,'read','DEPT',null from sys_menu m;
insert into sys_role_package
select p.id,case when p.app='oa' then 71 when p.name='库存管理员' then 52 else 51 end
from sys_policy p where p.tenant is not null and p.name in ('采购主管','行政主管','库存管理员');

insert into sys_grant
select p.id,m.id,a.code,
 case when p.name in ('采购专员','行政专员') then 'OWN'
      when p.name in ('采购主管','行政主管','库存管理员') and a.code in ('approve','reject') then 'TREE'
      when p.name in ('采购审核员','采购主管','行政主管','库存管理员') then 'DEPT' else 'TENANT' end,null
from sys_policy p join sys_module b on b.app=p.app
join sys_menu m on m.module=b.id cross join sys_action a
where p.tenant is not null and m.sort_order<=100 and
 case p.name
   when '采购主管' then b.id in (1,2) and (a.code in ('read','create','update','approve') or
       (m.sort_order<=50 and a.code in ('reject','export')) or (m.sort_order=10 and a.code in ('import','delete')))
   when '采购专员' then b.id=1 and a.code in ('read','create','update')
   when '库存管理员' then b.id=2
   when '采购审核员' then b.id=1 and a.code in ('read','approve','reject')
   when '行政主管' then b.id=21 and a.code<>'delete'
   when '行政专员' then b.id=21 and a.code in ('read','create','update')
   else a.code='read' and b.id=case p.name when '销售主管' then 3 when '财务主管' then 4
       when '人事主管' then 22 when '差旅专员' then 25 else case p.app when 'erp' then 1 else 21 end end end;
-- 主管的读范围覆盖可审核部门树。
update sys_grant g set scope='TREE' from sys_policy p where p.id=g.policy and g.action='read'
and p.name in ('采购主管','库存管理员','行政主管');

insert into sys_user_role select m.subject,m.tenant,p.id from sys_member m join sys_user u using(subject)
join sys_policy p on p.tenant=m.tenant
where case u.username
 when 'zhangsan' then p.name in ('行政主管',case m.tenant when 1 then '采购主管' else '采购专员' end)
 when 'lisi' then p.name in ('行政专员','采购专员')
 when 'iam-admin' then p.name in ('采购主管','库存管理员','行政主管')
 else false end;
insert into sys_post_role select tenant,'部门助理',id from sys_policy where name='行政专员';

create table sys_version(id int primary key check(id=1), revision bigint not null);
insert into sys_version values(1,1);
create table audit_event(
    revision bigint primary key, actor text not null, tenant int, app text not null,
    action text not null, detail text not null, created_at timestamptz default now()
);
