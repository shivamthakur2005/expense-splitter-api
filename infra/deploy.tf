data "aws_caller_identity" "current" {}

resource "aws_ecr_repository" "app" {
  name                 = "expense-splitter-api"
  image_tag_mutability = "IMMUTABLE"
  force_delete         = true
  image_scanning_configuration {
    scan_on_push = true
  }
}

resource "aws_ecr_lifecycle_policy" "app" {
  repository = aws_ecr_repository.app.name
  policy = jsonencode({
    rules = [{
      rulePriority = 1
      description  = "Keep the last 5 images"
      selection    = { tagStatus = "any", countType = "imageCountMoreThan", countNumber = 5 }
      action       = { type = "expire" }
    }]
  })
}

locals {
  deploy_files = ["compose.yml", "Caddyfile", "deploy.sh", "reset-demo.sh"]
  config       = <<-EOT
    REGION=${var.region}
    REPOSITORY_URL=${aws_ecr_repository.app.repository_url}
    DOMAIN=${var.domain}
  EOT
}

# The only command GitHub can run on the server. It writes the files from deploy/ and starts one image tag.
resource "aws_ssm_document" "deploy" {
  name            = "expense-splitter-deploy"
  document_type   = "Command"
  document_format = "JSON"
  content = jsonencode({
    schemaVersion = "2.2"
    description   = "Deploy one version of the expense splitter"
    parameters = {
      ImageTag = {
        type           = "String"
        description    = "Full Git commit id"
        allowedPattern = "^[0-9a-f]{40}$"
      }
    }
    mainSteps = [{
      action = "aws:runShellScript"
      name   = "deploy"
      inputs = {
        timeoutSeconds = "900"
        runCommand = concat(
          [
            "set -eu",
            "test -f /var/lib/expense-splitter-ready || { echo 'The server is still being set up'; exit 1; }",
            "mkdir -p /opt/expense-splitter && cd /opt/expense-splitter",
          ],
          [for name in local.deploy_files :
            "echo ${base64encode(replace(file("${path.module}/../deploy/${name}"), "\r\n", "\n"))} | base64 -d > ${name}"
          ],
          [
            "echo ${base64encode(local.config)} | base64 -d > config.env",
            "bash deploy.sh '{{ ImageTag }}'",
          ],
        )
      }
    }]
  })
}

# GitHub signs in with a short-lived token, so no AWS keys are stored in GitHub.
resource "aws_iam_openid_connect_provider" "github" {
  url            = "https://token.actions.githubusercontent.com"
  client_id_list = ["sts.amazonaws.com"]
}

resource "aws_iam_role" "github" {
  name = "expense-splitter-github-deploy"
  assume_role_policy = jsonencode({
    Version = "2012-10-17"
    Statement = [{
      Effect    = "Allow"
      Action    = "sts:AssumeRoleWithWebIdentity"
      Principal = { Federated = aws_iam_openid_connect_provider.github.arn }
      Condition = {
        StringEquals = {
          "token.actions.githubusercontent.com:aud" = "sts.amazonaws.com"
          "token.actions.githubusercontent.com:sub" = var.github_subject
        }
      }
    }]
  })
}

resource "aws_iam_role_policy" "github" {
  name = "deploy"
  role = aws_iam_role.github.id
  policy = jsonencode({
    Version = "2012-10-17"
    Statement = [
      {
        Sid      = "SignInToRegistry"
        Effect   = "Allow"
        Action   = "ecr:GetAuthorizationToken"
        Resource = "*"
      },
      {
        Sid    = "PushImage"
        Effect = "Allow"
        Action = [
          "ecr:BatchCheckLayerAvailability",
          "ecr:BatchGetImage",
          "ecr:CompleteLayerUpload",
          "ecr:GetDownloadUrlForLayer",
          "ecr:InitiateLayerUpload",
          "ecr:PutImage",
          "ecr:UploadLayerPart",
        ]
        Resource = aws_ecr_repository.app.arn
      },
      {
        Sid    = "RunDeployCommandOnly"
        Effect = "Allow"
        Action = "ssm:SendCommand"
        Resource = [
          aws_ssm_document.deploy.arn,
          "arn:aws:ec2:${var.region}:${data.aws_caller_identity.current.account_id}:instance/${aws_instance.server.id}",
        ]
      },
      {
        Sid      = "ReadDeployResult"
        Effect   = "Allow"
        Action   = "ssm:GetCommandInvocation"
        Resource = "*"
      },
    ]
  })
}
