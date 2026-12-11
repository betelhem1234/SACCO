#!/usr/bin/env bash
# ==============================================================================
# SACCO Database Automated Backup Script
# ==============================================================================
set -euo pipefail

BACKUP_DIR="${BACKUP_DIR:-/var/backups/sacco}"
DB_CONTAINER="${DB_CONTAINER:-sacco-db}"
DB_NAME="${DB_NAME:-ngrx}"
DB_USER="${DB_USER:-postgres}"
RETENTION_DAYS="${RETENTION_DAYS:-14}"
TIMESTAMP=$(date +"%Y%m%d_%H%M%S")
BACKUP_FILE="${BACKUP_DIR}/sacco_db_${TIMESTAMP}.sql.gz"

mkdir -p "${BACKUP_DIR}"

echo "[$(date -Iseconds)] Starting backup of database '${DB_NAME}' from container '${DB_CONTAINER}'..."

# Dump and compress database
docker exec "${DB_CONTAINER}" pg_dump -U "${DB_USER}" -d "${DB_NAME}" | gzip -9 > "${BACKUP_FILE}"

echo "[$(date -Iseconds)] Backup successfully created at: ${BACKUP_FILE} ($(du -h "${BACKUP_FILE}" | cut -f1))"

# Prune old backups older than RETENTION_DAYS
echo "[$(date -Iseconds)] Cleaning backups older than ${RETENTION_DAYS} days..."
find "${BACKUP_DIR}" -name "sacco_db_*.sql.gz" -type f -mtime +"${RETENTION_DAYS}" -exec rm -f {} +

echo "[$(date -Iseconds)] Backup retention maintenance complete."
