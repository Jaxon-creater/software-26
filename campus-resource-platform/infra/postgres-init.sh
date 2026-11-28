#!/bin/sh
set -eu
# 仅在全新 PostgreSQL 数据卷中执行；迁移账号拥有结构，运行账号只有业务数据权限。
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres --set=app_password="$DB_PASSWORD_D" --set=migrator_password="$MIGRATOR_PASSWORD_D" <<'SQL'
CREATE ROLE campus_d_migrator LOGIN PASSWORD :'migrator_password';
CREATE ROLE campus_d_app LOGIN PASSWORD :'app_password';
CREATE DATABASE campus_d OWNER campus_d_migrator;
\connect campus_d
REVOKE CONNECT ON DATABASE campus_d FROM PUBLIC;
GRANT CONNECT ON DATABASE campus_d TO campus_d_app;
GRANT USAGE ON SCHEMA public TO campus_d_app;
ALTER DEFAULT PRIVILEGES FOR ROLE campus_d_migrator IN SCHEMA public GRANT SELECT,INSERT,UPDATE,DELETE ON TABLES TO campus_d_app;
ALTER DEFAULT PRIVILEGES FOR ROLE campus_d_migrator IN SCHEMA public GRANT USAGE,SELECT ON SEQUENCES TO campus_d_app;
SQL
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres --set=app_password="$DB_PASSWORD_M1" --set=migrator_password="$MIGRATOR_PASSWORD_M1" <<'SQL'
CREATE ROLE campus_m1_migrator LOGIN PASSWORD :'migrator_password';
CREATE ROLE campus_m1_app LOGIN PASSWORD :'app_password';
CREATE DATABASE campus_m1 OWNER campus_m1_migrator;
\connect campus_m1
REVOKE CONNECT ON DATABASE campus_m1 FROM PUBLIC;
GRANT CONNECT ON DATABASE campus_m1 TO campus_m1_app;
GRANT USAGE ON SCHEMA public TO campus_m1_app;
ALTER DEFAULT PRIVILEGES FOR ROLE campus_m1_migrator IN SCHEMA public GRANT SELECT,INSERT,UPDATE,DELETE ON TABLES TO campus_m1_app;
ALTER DEFAULT PRIVILEGES FOR ROLE campus_m1_migrator IN SCHEMA public GRANT USAGE,SELECT ON SEQUENCES TO campus_m1_app;
SQL
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres --set=app_password="$DB_PASSWORD_M2" --set=migrator_password="$MIGRATOR_PASSWORD_M2" <<'SQL'
CREATE ROLE campus_m2_migrator LOGIN PASSWORD :'migrator_password';
CREATE ROLE campus_m2_app LOGIN PASSWORD :'app_password';
CREATE DATABASE campus_m2 OWNER campus_m2_migrator;
\connect campus_m2
REVOKE CONNECT ON DATABASE campus_m2 FROM PUBLIC;
GRANT CONNECT ON DATABASE campus_m2 TO campus_m2_app;
GRANT USAGE ON SCHEMA public TO campus_m2_app;
ALTER DEFAULT PRIVILEGES FOR ROLE campus_m2_migrator IN SCHEMA public GRANT SELECT,INSERT,UPDATE,DELETE ON TABLES TO campus_m2_app;
ALTER DEFAULT PRIVILEGES FOR ROLE campus_m2_migrator IN SCHEMA public GRANT USAGE,SELECT ON SEQUENCES TO campus_m2_app;
SQL
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres --set=app_password="$DB_PASSWORD_M3" --set=migrator_password="$MIGRATOR_PASSWORD_M3" <<'SQL'
CREATE ROLE campus_m3_migrator LOGIN PASSWORD :'migrator_password';
CREATE ROLE campus_m3_app LOGIN PASSWORD :'app_password';
CREATE DATABASE campus_m3 OWNER campus_m3_migrator;
\connect campus_m3
REVOKE CONNECT ON DATABASE campus_m3 FROM PUBLIC;
GRANT CONNECT ON DATABASE campus_m3 TO campus_m3_app;
GRANT USAGE ON SCHEMA public TO campus_m3_app;
ALTER DEFAULT PRIVILEGES FOR ROLE campus_m3_migrator IN SCHEMA public GRANT SELECT,INSERT,UPDATE,DELETE ON TABLES TO campus_m3_app;
ALTER DEFAULT PRIVILEGES FOR ROLE campus_m3_migrator IN SCHEMA public GRANT USAGE,SELECT ON SEQUENCES TO campus_m3_app;
SQL
