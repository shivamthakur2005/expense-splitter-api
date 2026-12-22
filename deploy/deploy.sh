#!/usr/bin/env bash
# Runs on the server as root: deploy.sh <image tag>
# Starts the new version, and goes back to the previous one if it is not healthy.
set -euo pipefail
umask 077
cd "$(dirname "$0")"

tag=$1
# shellcheck source=/dev/null
source ./config.env # REGION, REPOSITORY_URL, DOMAIN

secret() {
	aws ssm get-parameter --region "$REGION" --name "/expense-splitter/$1" --with-decryption \
		--query Parameter.Value --output text
}

start() {
	sed -i '/^APP_IMAGE=/d' .env
	echo "APP_IMAGE=$REPOSITORY_URL:$1" >>.env
	docker compose up -d --remove-orphans
}

healthy() {
	for _ in $(seq 1 60); do
		if curl -fsS -m 3 -o /dev/null http://127.0.0.1:8080/actuator/health 2>/dev/null; then
			return 0
		fi
		sleep 3
	done
	return 1
}

db_password=$(secret DB_PASSWORD)
jwt_secret=$(secret JWT_SECRET)
printf 'DOMAIN=%s\nDB_PASSWORD=%s\nJWT_SECRET=%s\n' "$DOMAIN" "$db_password" "$jwt_secret" >.env

aws ecr get-login-password --region "$REGION" |
	docker login --username AWS --password-stdin "${REPOSITORY_URL%%/*}"
docker pull -q "$REPOSITORY_URL:$tag"

if start "$tag" && healthy; then
	echo "$tag" >current-tag
	# The Caddyfile is a mounted file, so changes to it need a restart
	docker compose restart caddy
	docker image prune -af >/dev/null
	echo "Deployed $tag"
	exit 0
fi

echo "Version $tag is not healthy. Last log lines:"
docker compose logs --tail 40 app || true
if [ -f current-tag ]; then
	previous=$(cat current-tag)
	echo "Going back to $previous"
	start "$previous"
	healthy && echo "Previous version is running again"
fi
exit 1
