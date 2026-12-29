create table sys_user (
    id bigint generated always as identity primary key,
    subject text not null unique,
    username text not null,
    real_name text not null,
    enabled boolean not null default true,
    created_at timestamptz not null default now()
);
