# ClaimFlow ER Diagram

```mermaid
erDiagram
    USERS ||--o{ USERS : "manages"
    USERS ||--o{ CLAIMS : "submits"
    CLAIMS ||--o{ CLAIM_LINE_ITEMS : "contains"
    EXPENSE_CATEGORIES ||--o{ CLAIM_LINE_ITEMS : "classifies"
    CLAIMS ||--o{ CLAIM_STATUS_HISTORY : "records"
    USERS ||--o{ CLAIM_STATUS_HISTORY : "performs"

    USERS {
        bigint id PK
        varchar email UK
        varchar password_hash
        varchar full_name
        varchar role
        bigint manager_id FK
    }
    CLAIMS {
        bigint id PK
        bigint employee_id FK
        varchar title
        varchar status
        timestamptz submitted_at
        bigint version
    }
    CLAIM_LINE_ITEMS {
        bigint id PK
        bigint claim_id FK
        bigint category_id FK
        date expense_date
        numeric amount
    }
    EXPENSE_CATEGORIES {
        bigint id PK
        varchar name UK
        boolean active
    }
    CLAIM_STATUS_HISTORY {
        bigint id PK
        bigint claim_id FK
        varchar from_status
        varchar to_status
        bigint changed_by FK
        varchar comment
    }
```