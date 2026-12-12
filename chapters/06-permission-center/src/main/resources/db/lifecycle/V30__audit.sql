create table audit_event (
    id bigint generated always as identity primary key,
    actor_subject text not null,
    target_subject text not null,
    action text not null,
    detail text not null,
    created_at timestamptz not null default now()
);
