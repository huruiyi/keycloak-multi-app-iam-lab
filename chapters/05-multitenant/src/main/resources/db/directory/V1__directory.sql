create table sys_user (
    id bigint generated always as identity primary key,
    keycloak_user_id text not null unique,
    username text not null,
    real_name text not null,
    phone text,
    email text,
    status text not null default 'ACTIVE' check (status in ('ACTIVE', 'DISABLED', 'RETIRED')),
    administrator boolean not null default false
);
create table sys_tenant (
    id bigint primary key,
    tenant_code text not null unique,
    tenant_name text not null,
    status text not null default 'ACTIVE' check (status in ('ACTIVE', 'DISABLED')),
    expire_time timestamptz
);
create table sys_org (
    tenant_id bigint not null references sys_tenant (id),
    id bigint not null,
    parent_id bigint,
    org_name text not null,
    org_type text not null,
    primary key (tenant_id, id),
    foreign key (tenant_id, parent_id) references sys_org (tenant_id, id)
);
create table sys_user_tenant (
    user_id bigint not null references sys_user (id),
    tenant_id bigint not null references sys_tenant (id),
    primary key (user_id, tenant_id)
);
create table sys_user_org (
    user_id bigint not null,
    tenant_id bigint not null,
    org_id bigint not null,
    primary key (user_id, tenant_id, org_id),
    foreign key (user_id, tenant_id) references sys_user_tenant (user_id, tenant_id) on delete cascade,
    foreign key (tenant_id, org_id) references sys_org (tenant_id, id)
);

insert into sys_user (keycloak_user_id, username, real_name, email, administrator) values
    ('00000000-0000-4000-8000-000000000101', 'zhangsan', '张三', 'zhangsan@example.test', false),
    ('00000000-0000-4000-8000-000000000102', 'lisi', '李四', 'lisi@example.test', false),
    ('00000000-0000-4000-8000-000000000103', 'iam-admin', '用户中心管理员', 'iam-admin@example.test', true);
insert into sys_tenant (id, tenant_code, tenant_name) values
    (1, 'beichen', '北辰科技'), (2, 'haiyue', '海岳集团'), (3, 'yuanshan', '远山商贸');
insert into sys_org (tenant_id, id, parent_id, org_name, org_type) values
    (1, 10, null, '北辰总部', 'COMPANY'), (2, 20, null, '海岳总部', 'COMPANY'), (3, 30, null, '远山总部', 'COMPANY'),
    (1, 11, 10, '研发部', 'DEPARTMENT'), (1, 12, 10, '财务部', 'DEPARTMENT'),
    (2, 21, 20, '技术部', 'DEPARTMENT'), (2, 22, 20, '财务部', 'DEPARTMENT'),
    (3, 31, 30, '运营部', 'DEPARTMENT');
insert into sys_user_tenant (user_id, tenant_id)
select u.id, memberships.tenant_id from sys_user u
join (values ('zhangsan', 1), ('zhangsan', 2), ('lisi', 1), ('lisi', 3)) as memberships(username, tenant_id)
    on memberships.username = u.username;
insert into sys_user_org (user_id, tenant_id, org_id)
select u.id, memberships.tenant_id, memberships.org_id from sys_user u
join (values ('zhangsan', 1, 11), ('zhangsan', 1, 12), ('zhangsan', 2, 21), ('lisi', 1, 12), ('lisi', 3, 31))
    as memberships(username, tenant_id, org_id) on memberships.username = u.username;
grant select on sys_user, sys_tenant, sys_org, sys_user_tenant, sys_user_org to directory_reader;
