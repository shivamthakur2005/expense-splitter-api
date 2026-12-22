# Expense Splitter API

A website and REST API for sharing group expenses: add what each person paid, see who owes whom, and get a short list of payments that settles the group.

**Stack:** Java 21, Spring Boot 4, Spring Security (JWT), Spring Data JPA, MySQL 8.4, Flyway, JUnit 5, Testcontainers, Docker, GitHub Actions. The website is plain HTML, CSS and JavaScript.

## Features

- Website for phone and desktop, with light and dark mode
- Register and log in with BCrypt-hashed passwords and JWT access tokens
- Login is blocked for up to 15 minutes after 5 wrong passwords
- Private groups: only members can see or change a group's data
- Equal, exact and percentage splits that always add up to the last paisa
- Net balances, plus settle-up suggestions of at most *n − 1* payments for *n* people
- Interactive API docs with Swagger UI

## Run it

You need Docker.

```bash
cp .env.example .env    # then fill in DB_PASSWORD and JWT_SECRET
docker compose up --build
```

Open <http://localhost:8080> to use the website.

To try the API directly, open <http://localhost:8080/swagger-ui.html>, register, log in, and paste the `accessToken` into **Authorize**.

To run the app outside Docker (needs Java 21):

```bash
docker compose up -d mysql
./mvnw spring-boot:run      # Windows: .\mvnw.cmd spring-boot:run
```

## Endpoints

| Method | Path | What it does |
|---|---|---|
| POST | `/api/auth/register` | Create an account |
| POST | `/api/auth/login` | Get an access token |
| POST, GET | `/api/groups` | Create a group, list your groups |
| GET | `/api/groups/{id}` | Group details and members |
| POST | `/api/groups/{id}/members` | Add a registered user by email |
| POST, GET | `/api/groups/{id}/expenses` | Add an expense, list expenses (`page`, `size`) |
| DELETE | `/api/groups/{id}/expenses/{expenseId}` | Delete an expense you added or paid for |
| GET | `/api/groups/{id}/balances` | Each member's net balance |
| GET | `/api/groups/{id}/settle-up` | Suggested payments |
| POST, GET | `/api/groups/{id}/settlements` | Record a payment, list the 50 newest payments |

Example expense:

```json
{
  "description": "Hotel",
  "amount": 200.00,
  "paidByUserId": 1,
  "splitType": "PERCENTAGE",
  "participants": [
    { "userId": 1, "value": 50 },
    { "userId": 2, "value": 25 },
    { "userId": 3, "value": 25 }
  ]
}
```

Errors use the standard `application/problem+json` format.

## Architecture

```mermaid
flowchart LR
    Browser[Website] -->|JWT| Security[Spring Security]
    Security --> Controllers
    Controllers --> Services
    Services --> Split[Split strategies]
    Services --> Settle[Settle-up calculator]
    Services --> Repositories
    Repositories --> MySQL[(MySQL)]
    Flyway -->|creates tables| MySQL
```

```mermaid
erDiagram
    users ||--o{ group_members : joins
    expense_groups ||--o{ group_members : has
    expense_groups ||--o{ expenses : has
    expenses ||--o{ expense_shares : "is split into"
    users ||--o{ expense_shares : owes
    expense_groups ||--o{ settlements : has
    users ||--o{ settlements : "pays or receives"
```

## Design decisions

- **Money is `BigDecimal` and `DECIMAL(12,2)`.** `double` cannot store values like 0.1 exactly. Leftover paise are handed out one by one, so ₹100 split three ways is 33.34 + 33.33 + 33.33.
- **Settle-up is greedy.** Two heaps match the biggest debtor with the biggest creditor, in O(n log n) time. This needs at most *n − 1* payments, but not always the true minimum, which is NP-hard to find.
- **Recording a payment locks the group row.** Without the lock, two identical requests arriving together could both pass the balance check.
- **Balances are calculated, not stored.** They come from four `SUM` queries, so they can't drift from the underlying expenses.
- **Expense lists avoid the N+1 problem.** Payers are joined and shares load in batches. A test checks that listing 12 expenses takes no more queries than listing 2.
- **The website keeps its token in `sessionStorage`,** so it is gone when the tab closes. A Content Security Policy allows only this site's own scripts, and names are always inserted as text, not HTML.

## Tests

```bash
./mvnw test      # unit tests only
./mvnw verify    # unit tests + API tests against real MySQL (needs Docker)
```

`verify` also writes a coverage report to `target/site/jacoco/index.html`.

## Deployment

Terraform creates one AWS server, and GitHub Actions deploys every push to `main` that passes the tests. See [DEPLOY.md](DEPLOY.md).

## Not included yet

- Refresh tokens or logout: a token works until it expires, 2 hours by default
- Login limits shared between servers: counts are in memory, per email and IP address
- Removing a member from a group
- Multiple currencies
