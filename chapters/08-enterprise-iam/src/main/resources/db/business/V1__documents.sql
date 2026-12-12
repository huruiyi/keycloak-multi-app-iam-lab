create table document (
 id bigint generated always as identity primary key, tenant int not null, org int not null,
 resource text not null, subject text not null, author text not null, title text not null,
 amount numeric(15,2) not null default 0, status text not null default 'OPEN' check(status in ('OPEN','APPROVED','REJECTED')),
 reviewer text, updated_at timestamptz default now(), version int not null default 1
);
create index document_list on document(tenant,resource,id desc);
insert into document(tenant,org,resource,subject,author,title,amount)
select t,t+delta,code,'00000000-0000-4000-8000-00000000010'||person,
       case person when 1 then '张三' else '李四' end, title,price
from generate_series(1,3) t cross join (values
 ('erp','purchase:order',3,1,'生产线配套零件采购',32500),
 ('erp','purchase:order',6,2,'财务部办公设备采购',12480),
 ('erp','purchase:order',12,2,'业务组耗材补充',2680),
 ('erp','purchase:order',3,2,'园区设备更新申请',5600),
 ('erp','stock:receipt',3,1,'华东仓入库单',14300),
 ('erp','stock:receipt',6,2,'备用电源入库',3500),
 ('oa','office:expense',3,1,'客户现场差旅报销',1350),
 ('oa','office:expense',3,2,'联合采购会议费用',850),
 ('oa','office:expense',6,2,'发票寄送费用',120)
) as sample(app,code,delta,person,title,price) where app='${app}';
