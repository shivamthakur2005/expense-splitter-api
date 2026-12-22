output "server_ip" {
  description = "Point the domain at this address"
  value       = aws_eip.server.public_ip
}

output "github_variables" {
  description = "Add these in GitHub: Settings, Secrets and variables, Actions, Variables. None of them is secret."
  value = {
    AWS_REGION     = var.region
    AWS_ROLE_ARN   = aws_iam_role.github.arn
    ECR_REPOSITORY = aws_ecr_repository.app.repository_url
    INSTANCE_ID    = aws_instance.server.id
    DOMAIN         = var.domain
  }
}
