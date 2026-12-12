-- 第 04 章每个应用只有一个业务范围（tenant_id = 0），审核员可以处理本应用的全部单据。
update sys_role_permission
set data_scope = 'TENANT'
where role_code = 'reviewer' and permission_code in ('records:read', 'records:approve')
  and data_scope = 'ORGANIZATION';
