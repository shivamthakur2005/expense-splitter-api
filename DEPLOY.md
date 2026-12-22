# Deploying to AWS

One EC2 server in Mumbai runs the app, MySQL and Caddy (HTTPS). Every push to `main` deploys by itself once the tests pass.

```mermaid
flowchart LR
    Push[Push to main] --> Tests[GitHub Actions tests]
    Tests --> ECR[(Image registry)]
    Tests -->|one allowed command| Server
    ECR --> Server
    Browser -->|HTTPS| Caddy
    subgraph Server[EC2 server]
        Caddy --> App --> MySQL[(MySQL)]
    end
    Secrets[SSM Parameter Store] --> Server
```

## Before you start

- **Account:** a new AWS account gets free credits. Turn on MFA for the root user first.
- **Cost:** the server, its disk and its public IP address use up credits while they exist. Check the [AWS calculator](https://calculator.aws) for current prices.
- **Domain:** a free name from [DuckDNS](https://www.duckdns.org), or your own.

Run the commands below in **AWS CloudShell** (the terminal icon in the AWS console, region *Mumbai*). It is already signed in, so no AWS keys are needed on your computer.

## 1. Prepare

Install Terraform by following the *Amazon Linux* steps on [the Terraform download page](https://developer.hashicorp.com/terraform/install), then:

```bash
git clone https://github.com/shivamthakur2005/expense-splitter-api.git
cd expense-splitter-api

# Private bucket for Terraform's records
BUCKET="expense-splitter-tf-$(aws sts get-caller-identity --query Account --output text)"
aws s3 mb "s3://$BUCKET" --region ap-south-1
aws s3api put-bucket-versioning --bucket "$BUCKET" --versioning-configuration Status=Enabled

cd infra
cp terraform.tfvars.example terraform.tfvars
nano terraform.tfvars                     # your domain and email

export TF_DATA_DIR=/tmp/terraform         # CloudShell's home folder is small
terraform init -backend-config="bucket=$BUCKET"
```

## 2. Budget alerts first

```bash
terraform apply -target=aws_budgets_budget.monthly
```

AWS will email at $10, $25 and $50 of usage in a month, counted before credits.

## 3. Secrets and server

```bash
bash ../deploy/create-secrets.sh          # random values, never shown
terraform apply                           # read the plan, then type yes
```

Point your domain at the `server_ip` that Terraform prints.

## 4. Connect GitHub

In the GitHub repository, open **Settings → Secrets and variables → Actions → Variables** and add the five values from `github_variables`. None of them is secret.

Then open **Actions → CI**, choose the latest run on `main`, and select **Re-run all jobs**. When it finishes, open `https://<your domain>`.

## Day to day

| Task | How |
|---|---|
| Deploy | Push to `main`. If the new version is not healthy, the previous one is started again |
| Open a shell on the server | EC2 console → the server → **Connect** → **Session Manager** |
| See app logs | On the server: `cd /opt/expense-splitter && sudo docker compose logs app` |
| Demo data | Deleted every night at 03:30 India time |
| Change a secret | JWT: update it in Parameter Store and deploy again. Database password: change it in MySQL too |

If a deployment says the server is still being set up, wait a few minutes and re-run it.

## Turn everything off

```bash
cd expense-splitter-api/infra
terraform destroy
aws ssm delete-parameters --names /expense-splitter/DB_PASSWORD /expense-splitter/JWT_SECRET
```

This deletes the server and its data for good and stops its charges. The small Terraform bucket stays until you delete it.
