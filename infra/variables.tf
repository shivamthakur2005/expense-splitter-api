variable "region" {
  description = "AWS region. ap-south-1 is Mumbai."
  type        = string
  default     = "ap-south-1"
}

variable "domain" {
  description = "Web address of the app, for example my-app.duckdns.org"
  type        = string
  validation {
    condition     = can(regex("^[a-z0-9-]+(\\.[a-z0-9-]+)+$", var.domain))
    error_message = "Use a plain domain name, without https:// or a slash."
  }
}

variable "alert_email" {
  description = "Where AWS sends budget alerts"
  type        = string
}

variable "instance_type" {
  description = "t3.small has 2 GB of memory"
  type        = string
  default     = "t3.small"
}

variable "github_subject" {
  description = <<-EOT
    Only this repository's main branch may deploy. Repositories created after 15 July 2026 have numeric
    owner and repository ids in the token's subject.
  EOT
  type        = string
  default     = "repo:shivamthakur2005@152768848/expense-splitter-api@1507076698:ref:refs/heads/main"
}
