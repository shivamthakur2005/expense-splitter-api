resource "aws_budgets_budget" "monthly" {
  name         = "expense-splitter-monthly"
  budget_type  = "COST"
  limit_amount = "50"
  limit_unit   = "USD"
  time_unit    = "MONTHLY"

  # Count usage before credits. Otherwise the cost shows as $0 until the credits are gone.
  cost_types {
    include_credit = false
  }

  dynamic "notification" {
    for_each = [10, 25, 50]
    content {
      comparison_operator        = "GREATER_THAN"
      threshold                  = notification.value
      threshold_type             = "ABSOLUTE_VALUE"
      notification_type          = "ACTUAL"
      subscriber_email_addresses = [var.alert_email]
    }
  }
}
