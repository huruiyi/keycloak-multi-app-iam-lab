-- In this chapter only the center administrator manages grants.
delete from sys_role_permission where permission_code = 'roles:manage';
