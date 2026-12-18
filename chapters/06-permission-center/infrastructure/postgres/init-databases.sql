\getenv database_list DEMO_DATABASES
create role directory_reader login password 'db-directory-reader-dev';

select format('create role %I login password %L', db, 'db-' || db || '-dev')
from unnest(string_to_array(:'database_list', ' ')) as entry(db)
\gexec
select format('create database %I owner %I', db, db)
from unnest(string_to_array(:'database_list', ' ')) as entry(db)
\gexec
select format('revoke connect on database %I from public', db)
from unnest(string_to_array(:'database_list', ' ')) as entry(db)
\gexec
select 'grant connect on database directory to directory_reader'
where 'directory' = any(string_to_array(:'database_list', ' '))
\gexec
