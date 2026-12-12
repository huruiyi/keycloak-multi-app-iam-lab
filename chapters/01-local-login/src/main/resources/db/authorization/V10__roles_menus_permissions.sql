create table sys_role (
    app_code text not null,
    code text not null,
    name text not null,
    primary key (app_code, code)
);

create table sys_permission (code text primary key);

create table sys_role_permission (
    app_code text not null,
    role_code text not null,
    permission_code text not null references sys_permission (code),
    data_scope text not null check (data_scope in ('OWN', 'ORGANIZATION', 'TENANT')),
    primary key (app_code, role_code, permission_code),
    foreign key (app_code, role_code) references sys_role (app_code, code)
);

create table sys_menu (
    permission_code text primary key references sys_permission (code),
    label text not null,
    href text not null
);

create table sys_user_role (
    subject text not null,
    tenant_id bigint not null check (tenant_id >= 0),
    app_code text not null,
    role_code text not null,
    primary key (subject, tenant_id, app_code, role_code),
    foreign key (app_code, role_code) references sys_role (app_code, code)
);

insert into sys_permission values ('records:read'), ('records:approve'), ('roles:manage');
insert into sys_menu values
    ('records:read', '业务单据', '/#records'),
    ('roles:manage', '角色授权', '/admin/roles');

insert into sys_role
select app, role.code,
       case app when 'app-a' then '采购' when 'app-b' then '供应商' else '业务' end || role.name
from unnest(case when '${mode}' = 'center' then array['app-a', 'app-b'] else array['${app}'] end) as apps(app)
cross join (values ('manager', '管理员'), ('reviewer', '审核员'), ('viewer', '普通用户'),
                   ('access-admin', '授权管理员')) as role(code, name);

insert into sys_role_permission
select r.app_code, r.code, p.permission, p.scope
from sys_role r
join (values
    ('manager', 'records:read', 'TENANT'),
    ('manager', 'records:approve', 'TENANT'),
    ('manager', 'roles:manage', 'TENANT'),
    ('reviewer', 'records:read', 'ORGANIZATION'),
    ('reviewer', 'records:approve', 'ORGANIZATION'),
    ('viewer', 'records:read', 'OWN'),
    ('access-admin', 'roles:manage', 'TENANT')
) as p(role, permission, scope) on p.role = r.code
where '${mode}' <> 'local' or p.permission <> 'roles:manage';

-- The same identities receive different grants in each tenant and application.
insert into sys_user_role
select g.subject, g.tenant_id, r.app_code, r.code
from sys_role r
join (values
    ('app-a', 'manager',  '00000000-0000-4000-8000-000000000101', 0),
    ('app-b', 'viewer',   '00000000-0000-4000-8000-000000000101', 0),
    ('app-a', 'viewer',   '00000000-0000-4000-8000-000000000102', 0),
    ('app-b', 'manager',  '00000000-0000-4000-8000-000000000102', 0),
    ('app-a', 'manager',  '00000000-0000-4000-8000-000000000101', 1),
    ('app-b', 'viewer',   '00000000-0000-4000-8000-000000000101', 1),
    ('app-a', 'reviewer', '00000000-0000-4000-8000-000000000101', 2),
    ('app-b', 'manager',  '00000000-0000-4000-8000-000000000101', 2),
    ('app-a', 'viewer',   '00000000-0000-4000-8000-000000000102', 1),
    ('app-b', 'viewer',   '00000000-0000-4000-8000-000000000102', 1),
    ('app-a', 'viewer',   '00000000-0000-4000-8000-000000000102', 3),
    ('app-b', 'viewer',   '00000000-0000-4000-8000-000000000102', 3)
) as g(app, role, subject, tenant_id) on g.app = r.app_code and g.role = r.code
where (g.tenant_id = 0 and '${mode}' = 'rbac')
   or (g.tenant_id > 0 and '${mode}' in ('tenant', 'center'));
