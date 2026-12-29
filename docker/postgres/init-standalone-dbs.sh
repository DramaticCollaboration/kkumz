#!/usr/bin/env bash
set -euo pipefail

# Standalone Kkumz + SyncShop Multi-DB Initializer (PostgreSQL 18.6 pgvector)
# Initializes both `kkumz` and `sync_shop` databases using the 6-file SSOT SQL scripts.

SHOP_USER="${SHOP_DB_USER:-mall}"
SHOP_PASS="${SHOP_DB_PASSWORD:-mall}"
DEV_ADMIN_USER="${LOCAL_DEV_DB_USER:-syncadmin}"
DEV_ADMIN_PASS="${LOCAL_DEV_DB_PASSWORD:-syncpass}"
SEED_DEV="${SEED_DEV_SAMPLES:-true}"

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "postgres" <<-EOSQL
  DO \$\$
  BEGIN
    IF NOT EXISTS (SELECT FROM pg_catalog.pg_roles WHERE rolname = '${SHOP_USER}') THEN
      CREATE ROLE ${SHOP_USER} WITH LOGIN PASSWORD '${SHOP_PASS}' SUPERUSER;
    END IF;
    IF NOT EXISTS (SELECT FROM pg_catalog.pg_roles WHERE rolname = '${DEV_ADMIN_USER}') THEN
      CREATE ROLE ${DEV_ADMIN_USER} WITH LOGIN PASSWORD '${DEV_ADMIN_PASS}' SUPERUSER;
    END IF;
  END
  \$\$;
EOSQL

ensure_db() {
  local db_name="$1"
  local owner="$2"
  local exists
  exists=$(psql -U "$POSTGRES_USER" -d postgres -tAc "SELECT 1 FROM pg_database WHERE datname='${db_name}'")
  if [ "$exists" != "1" ]; then
    psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d postgres -c "CREATE DATABASE ${db_name} OWNER ${owner};"
  fi
}

run_six_file_ssot() {
  local db_name="$1"
  local script_dir="$2"
  local run_user="$3"

  if [ ! -d "$script_dir" ]; then
    echo "[init-standalone-dbs] Skipping ${db_name}: ${script_dir} not mounted"
    return 0
  fi

  local files=(
    "00_extensions.sql"
    "01_schema_system.sql"
    "02_schema_domain.sql"
    "03_seed_system.sql"
    "04_seed_domain.sql"
  )
  if [ "$SEED_DEV" = "true" ]; then
    files+=("05_sample_dev.sql")
  fi

  for f in "${files[@]}"; do
    if [ -f "${script_dir}/${f}" ]; then
      echo "[init-standalone-dbs] Executing ${db_name} <- ${f}"
      psql -v ON_ERROR_STOP=1 --username "$run_user" --dbname "$db_name" -f "${script_dir}/${f}"
    fi
  done
}

ensure_db "kkumz" "$POSTGRES_USER"
ensure_db "sync_shop" "$SHOP_USER"

run_six_file_ssot "kkumz" "/scripts/kkumz" "$POSTGRES_USER"
run_six_file_ssot "sync_shop" "/scripts/syncshop" "$SHOP_USER"

echo "[init-standalone-dbs] Kkumz + SyncShop databases initialized successfully."
