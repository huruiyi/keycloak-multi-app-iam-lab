alter table sys_user add column password_hash text not null;
alter table sys_user add constraint local_username_unique unique (username);
