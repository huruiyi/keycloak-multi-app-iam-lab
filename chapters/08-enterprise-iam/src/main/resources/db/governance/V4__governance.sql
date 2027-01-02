-- Only loaded by the CH09–18 center. All grants reference the member's own tenant.
create table incompatible_role (
    first_id int references sys_policy, second_id int references sys_policy,
    primary key(first_id, second_id), check (first_id < second_id)
);
insert into incompatible_role
select least(a.id,b.id), greatest(a.id,b.id) from sys_policy a join sys_policy b
on a.tenant=b.tenant and a.app=b.app
where (a.name='采购专员' and b.name='采购审核员') or (a.name='行政专员' and b.name='行政审计');

create table access_case (
    id bigint generated always as identity primary key,
    tenant int not null, subject text not null, role_id int not null references sys_policy,
    kind text not null check(kind in ('TEMP','PROXY','REQUEST')),
    actor text not null references sys_user, reason text not null,
    state text not null check(state in ('FIRST','FINAL','ACTIVE','EXPIRED','REVOKED','REJECTED','WITHDRAWN')),
    seconds int not null check(seconds between 1 and 2592000),
    first_actor text references sys_user, final_actor text references sys_user,
    created_at timestamptz not null default now(), expires timestamptz,
    foreign key(subject,tenant) references sys_member
);
create unique index case_pending on access_case(tenant,subject,role_id) where state in ('FIRST','FINAL','ACTIVE');
create index expiry on access_case(expires) where state='ACTIVE';
create or replace view assigned_role as
select subject, tenant, role_id from sys_user_role
union select m.subject, m.tenant, p.role_id from sys_member m join sys_post_role p using(tenant,post)
union select c.subject,c.tenant,c.role_id from access_case c
where c.state='ACTIVE' and c.expires>statement_timestamp()
and (c.kind!='PROXY' or exists(select 1 from sys_user_role r where r.subject=c.actor and r.tenant=c.tenant and r.role_id=c.role_id));
create view role_conflict as
select a.tenant,a.subject,p.app,p.name first_role,q.name second_role
from assigned_role a join assigned_role b using (tenant,subject)
join incompatible_role c on a.role_id=c.first_id and b.role_id=c.second_id
join sys_policy p on p.id=c.first_id join sys_policy q on q.id=c.second_id;

create table review_plan(
    tenant int references sys_tenant, app text references sys_application, days int not null check(days between 1 and 365),
    due timestamptz not null, primary key(tenant,app)
);
create table review_item(
    id bigint generated always as identity primary key, subject text not null,tenant int not null,
    role_id int not null references sys_policy, opened timestamptz not null default now(),
    result text, reviewer text, reason text, closed timestamptz,
    foreign key(subject,tenant) references sys_member
);
create unique index open_review on review_item(subject,tenant,role_id) where closed is null;
create table connected_app(
    id bigint generated always as identity primary key, tenant int not null references sys_tenant,
    code text not null, name text not null, role_id int not null references sys_policy,
    enabled boolean not null default true, unique(tenant,code)
);
create table policy_history(
    id bigint generated always as identity primary key, policy int not null references sys_policy,
    revision bigint not null, actor text not null, created_at timestamptz not null default now(),
    name text not null, amount text not null, grants jsonb not null, packages jsonb not null
);
