create table business_record (
    id bigint generated always as identity primary key,
    tenant_id bigint not null,
    org_id bigint not null,
    owner_subject text not null,
    title text not null,
    status text not null default 'OPEN' check (status in ('OPEN', 'APPROVED'))
);
create index business_record_tenant on business_record (tenant_id, id);

insert into business_record (tenant_id, org_id, owner_subject, title)
select data.tenant_id, data.org_id, data.owner,
       (case '${app}' when 'app-a' then '采购单' when 'app-b' then '供应商申请' else '业务单据' end)
       || ' · ' || data.label
from (values
    (0, 0, '00000000-0000-4000-8000-000000000101', '张三'),
    (0, 0, '00000000-0000-4000-8000-000000000102', '李四'),
    (1, 11, '00000000-0000-4000-8000-000000000101', '北辰研发部'),
    (1, 12, '00000000-0000-4000-8000-000000000102', '北辰财务部'),
    (2, 21, '00000000-0000-4000-8000-000000000101', '海岳技术部'),
    (2, 22, '00000000-0000-4000-8000-000000000101', '海岳财务部'),
    (3, 31, '00000000-0000-4000-8000-000000000102', '远山运营部')
) as data(tenant_id, org_id, owner, label)
where (data.tenant_id = 0 and '${mode}' in ('local', 'rbac'))
   or (data.tenant_id > 0 and '${mode}' in ('tenant', 'central-app'));
