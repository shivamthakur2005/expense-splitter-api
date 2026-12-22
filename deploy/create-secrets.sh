#!/usr/bin/env bash
# Run once in AWS CloudShell. Creates random secrets in AWS without ever showing them.
set -euo pipefail
export AWS_REGION=${AWS_REGION:-ap-south-1}
for name in DB_PASSWORD JWT_SECRET; do
	if aws ssm get-parameter --name "/expense-splitter/$name" >/dev/null 2>&1; then
		echo "$name already exists, left unchanged"
	else
		aws ssm put-parameter --name "/expense-splitter/$name" --type SecureString \
			--value "$(openssl rand -hex 32)" >/dev/null
		echo "$name created"
	fi
done
