# 📄 Task Management System – Business Requirements Document (BRD)

**Version:** 2.0
**Status:** Updated — added Authorization, State Machine, 3-Phase Roadmap

---

# 1. Introduction

## 1.1 Purpose

This document defines the business and functional requirements for the **Task Management System**, helping users organize, track, and manage tasks within projects.

## 1.2 Scope

The system is delivered in **3 phases**, scaling progressively from single-user to collaboration and real-time:

- **Phase 1 (MVP):** Auth, Project/Task CRUD, Comment, Search/Filter/Pagination
- **Phase 2 (Collaboration):** Role Management, File Attachment, Email Notification
- **Phase 3 (Realtime & Integration):** WebSocket realtime, In-app notification, Webhook/Slack integration

## 1.3 Definitions

| Term | Description |
|---|---|
| User | A registered individual using the system |
| Project | A container for grouping related tasks |
| Task | A unit of work within a project |
| Comment | A message attached to a task |
| Member | A user added to a project with a specific role (Phase 2) |

---

# 2. Overall Description

## 2.1 Product Perspective

A web application built on a REST API (`/api/v1`), designed to scale from single-user (Phase 1) to multi-user collaboration (Phase 2–3).

## 2.2 User Roles

### Phase 1 — System-level
- **Standard User:** register, log in, CRUD on their own projects/tasks/comments

### Phase 2 — Project-level (new)
| Role | Permissions |
|---|---|
| **Owner** | Full permissions, including deleting the project and managing members |
| **Editor** | CRUD tasks & comments, cannot delete the project or manage members |
| **Viewer** | Read-only (view project, tasks, comments) |

> Authorization checks happen at the **service layer**: compare `user_id` (from the JWT `sub` claim) against the user's role in the project — not just blocked at the route middleware.

## 2.3 Assumptions

- Phase 1: each user owns their own projects; no sharing
- Phase 2 onward: a project can have multiple members with different roles
- A task always belongs to exactly one project

## 2.4 Constraints

- Ensure data isolation between users (Phase 1) and between unrelated projects (Phase 2+)
- The architecture must support extending to WebSocket/webhook in Phase 3 without a major rewrite

---

# 3. Functional Requirements — Phase 1 (Core MVP)

## 3.1 Authentication Module

### 3.1.1 User Registration
**Inputs:** Email, Password
**Validation:** Email must be unique; password minimum 8 characters
**Behavior:** Create a new user; password hashed (bcrypt/argon2)

### 3.1.2 User Login
**Inputs:** Email, Password
**Behavior:** Returns an **Access Token (JWT)** + **Refresh Token**

### 3.1.3 Token Policy (new — concrete decision)
| Token | Lifetime | Storage | Mechanism |
|---|---|---|---|
| Access Token | 15 minutes | Not stored server-side | JWT, contains `sub` (user_id), `exp` |
| Refresh Token | 7 days | Stored as a **hash** in DB | Rotated on every use (old token is revoked immediately once a new refresh token is issued) |

- Logout → revoke the current refresh token (delete/mark invalid in DB)
- If a rotated (already-used) refresh token is reused → treat as a compromise signal, revoke all tokens for that user

### 3.1.4 User Logout
Invalidate the corresponding refresh token.

---

## 3.2 Project Management Module

### 3.2.1 Create Project
**Inputs:** Name, Description (optional)
**Behavior:** Sets `owner_id` to the current user

### 3.2.2 View Projects
Returns the list of projects the user owns (Phase 1) or is a member of (Phase 2+)

### 3.2.3 Update Project
**Editable fields:** Name, Description
**Authorization:** Owner only (Phase 2+) / owner only (Phase 1)

### 3.2.4 Delete Project
Cascades deletion to all related tasks, comments, and attachments.
**Authorization:** Owner only

---

## 3.3 Task Management Module

### 3.3.1 Create Task
**Inputs:** Title, Description (optional), Priority, Project reference

### 3.3.2 View Tasks
Returns tasks for the selected project (paginated — see 3.5.3)

### 3.3.3 Update Task
**Editable fields:** Title, Description, Status, Priority

### 3.3.4 Delete Task

### 3.3.5 Task Status — State Machine (new, replaces the old requirement)

**Statuses:** `To Do`, `In Progress`, `Done`

**Transition rules (must be enforced on the backend, not just validated on the frontend):**

```
To Do  ──────────────▶ In Progress
  ▲                          │  ▲
  │                          ▼  │
  └────────────── (revert) ─┘   │
                             ▼
                           Done
                (Done → In Progress: "reopen" allowed)
```

| From | To | Allowed? |
|---|---|---|
| To Do | In Progress | ✅ |
| In Progress | To Do | ✅ (revert) |
| In Progress | Done | ✅ |
| Done | In Progress | ✅ (reopen) |
| To Do | Done | ❌ Direct skip not allowed |
| Done | To Do | ❌ Direct skip not allowed |

The status update API returns `422` for an invalid transition, with a message listing the allowed transitions.

---

## 3.4 Comment Module

### 3.4.1 Add Comment
**Inputs:** Content, Task reference
**Behavior:** `author_id` = current user

### 3.4.2 View Comments
Returns all comments for a task

### 3.4.3 Update Comment (new)
**Authorization:** Author only (`author_id` == current user)
**Editable field:** Content
Records `updated_at`; the frontend may show an "edited" label.

### 3.4.4 Delete Comment (new)
**Authorization:** Author only (Phase 2+: the project Owner may also delete comments that violate rules)

---

## 3.5 Search & Filtering

### 3.5.1 Search Tasks
Search by `title` (case-insensitive, partial match)

### 3.5.2 Filter Tasks
Filter by `status`, `priority`

### 3.5.3 Pagination (new — modeled on Jira)

Offset-based, similar to Jira's `GET /search`:

**Request params:**
- `startAt` (default: 0)
- `maxResults` (default: 20, max: 100)

**Response shape:**
```json
{
  "startAt": 0,
  "maxResults": 20,
  "total": 57,
  "isLast": false,
  "items": [ /* tasks */ ]
}
```

---

# 4. Functional Requirements — Phase 2 (Collaboration)

## 4.1 Role Management
- Add/remove members to a project, assign a role (`Owner` / `Editor` / `Viewer`)
- Only the Owner can add/remove members or change roles
- Every project must always have at least one Owner

## 4.2 File Attachment
- Attachments live at the **Task** level
- **Limits:** max 10MB/file, max 5 files/task
- **Allowed formats:** `.jpg`, `.png`, `.pdf`, `.docx`
- **Storage:** S3-compatible object storage (AWS S3 or self-hosted MinIO)
- Deleting a task cascades to delete related attachments (including from storage)

## 4.3 Notification (Email)
Trigger an email when:
- A user is assigned to a task (requires adding an `assignee_id` field to the Task entity)
- A task's status changes
- A new comment is posted on a task the user is watching/assigned to

**Infrastructure:** SMTP or AWS SES. Push notifications are deferred to Phase 3.

---

# 5. Functional Requirements — Phase 3 (Realtime & Integration)

## 5.1 Real-time Collaboration
- Channel: WebSocket (Socket.io or equivalent)
- Scope: live updates when a **task status changes** or a **new comment** is posted in the open project
- **Out of scope:** collaborative editing (multiple users editing the same field simultaneously) — beyond v1

## 5.2 In-app Push Notification
- Reuses the WebSocket infrastructure from 5.1
- No mobile push (APNs/FCM) at this stage

## 5.3 Third-party Integration (Webhook)
- Build a shared **outbound webhook layer** (not hard-coded for one service)
- First integration: **Slack** — post a message when a task moves to `Done` or gets a new comment
- The architecture should allow adding Discord/Google Calendar later without touching core logic

---

# 6. Non-Functional Requirements

## 6.1 Performance
- Response time < 2s under normal conditions

## 6.2 Security
- JWT authentication required for every protected endpoint
- Authorization checks (ownership/role) at the service layer, not just at the route
- Refresh tokens stored as hashes, rotated on every use
- Sensitive data (passwords) hashed with bcrypt/argon2

## 6.3 API Design (new)
- REST API, versioned via prefix: `/api/v1`
- Rate limiting: **100 requests/minute/user** (token bucket); exceeding it returns HTTP `429`

## 6.4 Usability
- Intuitive interface, low learning curve

## 6.5 Reliability
- Data integrity must be maintained; no data loss on failure

## 6.6 Scalability
- Architecture must support growth in users/tasks without a major rewrite
- Phase 3 modules (WebSocket, webhook) must be cleanly separated to scale independently from the core API

---

# 7. User Flow (High-Level)

## 7.1 Authentication Flow
1. User registers
2. User logs in → receives access token + refresh token
3. Access token expires (15 min) → frontend automatically calls the refresh endpoint with the refresh token
4. Refresh token expires (7 days) → user must log in again

## 7.2 Task Management Flow
1. User creates a project
2. (Phase 2) User invites members, assigns roles
3. User creates tasks within the project
4. User updates status following the state machine (3.3.5)
5. (Phase 2) Assignee receives an email when assigned a task
6. (Phase 3) Other members see real-time updates via WebSocket

---

# 8. Roadmap — 3 Phases

| Phase | Key Content | Goal |
|---|---|---|
| **Phase 1 — Core MVP** | Auth (JWT + refresh token), Project/Task CRUD, Task state machine, Comment CRUD, Jira-style Search/Filter/Pagination, REST versioning + rate limiting | A single user manages their own projects/tasks |
| **Phase 2 — Collaboration** | Role Management (Owner/Editor/Viewer), File Attachment (S3), Email Notification | Multiple people collaborate on one project |
| **Phase 3 — Realtime & Integration** | WebSocket realtime (task/comment), in-app push notification, outbound webhook layer + Slack integration | Near real-time experience, external system connectivity |

---

# 9. Out of Scope (reviewed)

The following items **have been moved into the roadmap** (no longer out of scope): Advanced role management, File attachments, Notifications, Real-time collaboration, Third-party integrations (see Section 9).

**Still out of scope for all 3 phases:**
- Collaborative editing (multiple users editing the same field simultaneously — Google Docs style)
- Mobile push notifications (APNs/FCM)
- Multi-tenant / white-label
- Billing & subscription

---

# 10. Success Criteria

**Phase 1:** Full CRUD on projects/tasks/comments; auth works reliably with refresh token rotation; task status transitions follow the state machine.

**Phase 2:** Members can be invited to a project with the correct role; file attachments upload/download reliably; email notifications fire on the correct triggers.

**Phase 3:** Real-time updates display correctly for all online members; Slack receives notifications for the correct events.