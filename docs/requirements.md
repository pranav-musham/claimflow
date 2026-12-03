# ClaimFlow — Product Requirements (MVP)

## Problem
Employees submit expenses via email + spreadsheets. Approvals get lost, Finance
can't see status, and there's no audit trail.

## Roles
- EMPLOYEE: creates and submits own claims
- MANAGER: everything an employee can do + approves/rejects claims of their direct reports
- ADMIN (Finance): marks approved claims as paid, manages expense categories and users

## Claim lifecycle
DRAFT → SUBMITTED → APPROVED → PAID
              ↘ REJECTED → (employee edits) → DRAFT

## Epics & User Stories

### Epic 1: Authentication
- CF-10: As a new employee, I want to register with my email and password so that I can access ClaimFlow.
- CF-11: As a user, I want to log in so that I can see my own data securely.

### Epic 2: Expense Claims
- CF-20: As an employee, I want to create a draft claim with a title and one or more line items (date, category, amount, description) so that I can record my expenses.
- CF-21: As an employee, I want to edit or delete a claim while it is in DRAFT so that I can fix mistakes.
- CF-22: As an employee, I want to submit a draft claim so that my manager can review it.
- CF-23: As an employee, I want to see a paginated list of my claims with their status and total so that I know where each one stands.
- CF-24 (stretch): As an employee, I want to attach a receipt image to a line item so that my claim has proof.

### Epic 3: Approvals
- CF-30: As a manager, I want to see claims submitted by my direct reports so that I can review them.
- CF-31: As a manager, I want to approve or reject a claim with a comment so that the employee knows the outcome.

### Epic 4: Finance & Admin
- CF-40: As an admin, I want to mark approved claims as paid so that the lifecycle is complete.
- CF-41: As an admin, I want to manage expense categories so that employees pick from a standard list.

## Non-functional requirements
- Passwords stored hashed, never plain text
- Users can only access data their role allows (enforced on the backend, not just hidden in the UI)
- Money stored with exact decimal precision
- Every status change is recorded (who, when, comment)
- API responses for lists are paginated