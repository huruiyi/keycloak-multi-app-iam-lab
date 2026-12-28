-- This script only runs on the new PostgreSQL laboratory volume.
CREATE DATABASE keycloak_lab OWNER reglab;
CREATE SCHEMA app_a;
CREATE SCHEMA app_b;
SET search_path TO app_a;
\ir /lab-schema/create-db1-users-table.sql
SET search_path TO app_b;
\ir /lab-schema/create-db2-users-table.sql
RESET search_path;
