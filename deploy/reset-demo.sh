#!/usr/bin/env bash
# Deletes all demo data. Runs every night from a systemd timer.
# DELETE keeps the id counters, unlike TRUNCATE, so an old token can never match a new user.
set -euo pipefail
cd "$(dirname "$0")"
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u"$MYSQL_USER" expense_splitter' <<'SQL'
START TRANSACTION;
DELETE FROM settlements;
DELETE FROM expense_shares;
DELETE FROM expenses;
DELETE FROM group_members;
DELETE FROM expense_groups;
DELETE FROM users;
COMMIT;
SQL
echo "Demo data deleted"
