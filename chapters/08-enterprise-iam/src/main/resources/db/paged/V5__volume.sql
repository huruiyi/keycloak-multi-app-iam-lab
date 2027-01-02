-- Deliberately split the dataset between owners, organizations and tenants.
insert into document(tenant,org,resource,subject,author,title,amount,details)
select t,case when n%2=0 then t+3 else t+6 end,
 case when '${app}'='erp' then 'purchase:order' else 'office:expense' end,
 '00000000-0000-4000-8000-00000000010'||(1+n%2),
 case when n%2=0 then '张三' else '李四' end,
 '分页实验-'||lpad(n::text,6,'0'),n,
 (select details from document where tenant=1 and resource=case when '${app}'='erp' then 'purchase:order' else 'office:expense' end order by id limit 1)
from generate_series(1,3) t cross join generate_series(1,20000) n;
create index document_by_owner on document(tenant,resource,subject,id desc);
create index document_by_org on document(tenant,resource,org,id desc);
analyze document;
