
# FoodWise Authentication Entity & API Contract

**Version:** 1.0  
**Scope:** User Registration & User Login Only  
**Audience:** Backend Engineers & Frontend Engineers  

---

## 1. Purpose & Scope

This document is the shared, implementation-independent contract for the **FoodWise Authentication Module**. It covers **only**:

1. **User Registration** (`POST /api/auth/register`) — registers a new Organization and its initial User in a single request.
2. **User Login** (`POST /api/auth/login`) — authenticates an existing User and returns a JWT access token.

All other application features and modules are outside the scope of this contract.

---

## 2. Entity Definitions

### 2.1 `User` Entity

| Field | Data Type | Required / Optional | Constraints | Purpose |
| :--- | :--- | :--- | :--- | :--- |
| `id` | Integer (`64-bit`) | Required (System-generated) | Primary key, unique | Uniquely identifies the user account. |
| `organizationId` | Integer (`64-bit`) | Required | Foreign key referencing `Organization.id`, non-null | Links the user to their organization. |
| `fullName` | String | Required | 2–100 characters after trimming | Full display name of the user. |
| `email` | String | Required | Valid email format, max 254 characters, unique, normalized (trimmed & lowercase) | Primary login identifier for the user. |
| `passwordHash` | String | Required (Internal only) | Non-null; never exposed in API responses | Stores the securely hashed password. |
| `createdAt` | Timestamp (ISO 8601 UTC) | Required (System-generated) | Immutable, UTC | Records when the user account was created. |
| `updatedAt` | Timestamp (ISO 8601 UTC) | Required (System-generated) | UTC | Records when the user account was last updated. |

### 2.2 `Organization` Entity

| Field | Data Type | Required / Optional | Constraints | Purpose |
| :--- | :--- | :--- | :--- | :--- |
| `id` | Integer (`64-bit`) | Required (System-generated) | Primary key, unique | Uniquely identifies the organization. |
| `organizationName` | String | Required | 2–150 characters | Official or trading name of the organization. |
| `organizationType` | Enum (`OrganizationType`) | Required | Must match an allowed `OrganizationType` value | Categorizes the organization. |
| `addressLine` | String | Required | 3–200 characters | Street address of the organization. |
| `city` | String | Required | 2–100 characters | City where the organization operates. |
| `state` | String | Optional | Max 100 characters; `null` if blank | State or province (if applicable). |
| `postalCode` | String | Optional | Max 20 characters; `null` if blank | Postal or ZIP code (if applicable). |
| `country` | String | Required | Valid ISO 3166-1 alpha-2 code (uppercase, 2 letters) | Country where the organization is located. |
| `createdAt` | Timestamp (ISO 8601 UTC) | Required (System-generated) | Immutable, UTC | Records when the organization was created. |
| `updatedAt` | Timestamp (ISO 8601 UTC) | Required (System-generated) | UTC | Records when the organization was last updated. |

### 2.3 `OrganizationType` Enum

Allowed values:

- `RESTAURANT`
- `CATERING`
- `BANQUET_HALL`
- `EVENT_ORGANIZER`
- `OTHER`

---

## 3. Entity Relationship

- One **Organization** can be associated with **multiple Users**.
- Each **User** belongs to **exactly one Organization**.
- `organizationId` is **mandatory** for every User.

```mermaid
erDiagram
    ORGANIZATION ||--o{ USER : "has"

    ORGANIZATION {
        bigint id PK
        string organizationName
        string organizationType
        string addressLine
        string city
        string state
        string postalCode
        string country
        timestamp createdAt
        timestamp updatedAt
    }

    USER {
        bigint id PK
        bigint organizationId FK
        string fullName
        string email UK
        string passwordHash
        timestamp createdAt
        timestamp updatedAt
    }
```

---

## 4. Registration API Contract

| Attribute | Value |
| :--- | :--- |
| **HTTP Method** | `POST` |
| **Endpoint** | `/api/auth/register` |
| **Content-Type** | `application/json` |
| **Authentication** | None (Public) |
| **Success Status** | `201 Created` |
| **Purpose** | Creates a new Organization and its associated User account in a single atomic request. |

### Business Rules
- Accepts both User and Organization details in one JSON request.
- Creates exactly one `Organization` and one `User` atomically (if either fails, neither is persisted).
- Normalizes `email` by trimming and converting to lowercase.
- Normalizes `country` by trimming and converting to uppercase.
- Converts blank optional fields (`state`, `postalCode`) to `null`.
- Never trims or modifies `password`.
- Rejects duplicate emails with `409 Conflict`.
- Does **not** automatically authenticate the user or return a JWT access token.
- Never returns `password` or `passwordHash`.

### Request JSON Example

```json
{
  "fullName": "Rahul Kumar",
  "email": "rahul@example.com",
  "password": "StrongPass123",
  "organization": {
    "organizationName": "Rahul Catering Services",
    "organizationType": "CATERING",
    "addressLine": "12, Main Market",
    "city": "New Delhi",
    "state": "Delhi",
    "postalCode": "110001",
    "country": "IN"
  }
}
```

### Successful Response JSON Example (`201 Created`)

```json
{
  "success": true,
  "message": "Account created successfully",
  "data": {
    "id": 1,
    "fullName": "Rahul Kumar",
    "email": "rahul@example.com",
    "organization": {
      "id": 10,
      "organizationName": "Rahul Catering Services",
      "organizationType": "CATERING",
      "addressLine": "12, Main Market",
      "city": "New Delhi",
      "state": "Delhi",
      "postalCode": "110001",
      "country": "IN"
    },
    "createdAt": "2026-12-26T10:00:00Z"
  },
  "errors": null
}
```

---

## 5. Login API Contract

| Attribute | Value |
| :--- | :--- |
| **HTTP Method** | `POST` |
| **Endpoint** | `/api/auth/login` |
| **Content-Type** | `application/json` |
| **Authentication** | None (Public) |
| **Success Status** | `200 OK` |
| **Purpose** | Authenticates an existing user and issues a JWT access token. |

### Authentication Behavior
- Normalizes `email` by trimming and converting to lowercase before lookup.
- Never trims or modifies `password`.
- Returns a generic `401 Unauthorized` response for both nonexistent emails and incorrect passwords (does not reveal whether an email exists).
- On success, returns a JWT access token, token type `Bearer`, expiration duration in seconds (`3600`), and safe authenticated user details.

### JWT Contract
- **Algorithm:** `HS256`
- **Expiration:** 60 minutes (`3600` seconds)
- **Required Claims:**
  - `sub` — User ID (as a string)
  - `iat` — Issued-at timestamp
  - `exp` — Expiration timestamp
- **Forbidden Claims:** Must **never** contain `password`, `passwordHash`, or unnecessary personal information.

### Request JSON Example

```json
{
  "email": "rahul@example.com",
  "password": "StrongPass123"
}
```

### Successful Response JSON Example (`200 OK`)

```json
{
  "success": true,
  "message": "Login successful",
  "data": {
    "accessToken": "<signed-jwt>",
    "tokenType": "Bearer",
    "expiresIn": 3600,
    "user": {
      "id": 1,
      "fullName": "Rahul Kumar",
      "email": "rahul@example.com",
      "organizationId": 10
    }
  },
  "errors": null
}
```

---

## 6. Validation Rules

### User Fields

| Field | Required | Rule |
| :--- | :--- | :--- |
| `fullName` | Yes | 2–100 characters after trimming. |
| `email` | Yes | Valid email format, maximum 254 characters. Normalized via trim and lowercase. |
| `password` (registration) | Yes | 8–72 UTF-8 bytes. Must never be trimmed or modified. |
| `password` (login) | Yes | 1–72 UTF-8 bytes. Must never be trimmed or modified. |

### Organization Fields

| Field | Required | Rule |
| :--- | :--- | :--- |
| `organizationName` | Yes | 2–150 characters. |
| `organizationType` | Yes | Valid `OrganizationType` enum value. |
| `addressLine` | Yes | 3–200 characters. |
| `city` | Yes | 2–100 characters. |
| `state` | No | Maximum 100 characters. Blank values treated as `null`. |
| `postalCode` | No | Maximum 20 characters. Blank values treated as `null`. |
| `country` | Yes | Valid ISO 3166-1 alpha-2 country code (e.g., `IN`, `US`, `GB`). Normalized via trim and uppercase. |

---

## 7. Standard API Error Contract

All error responses use the following structure:

```json
{
  "success": false,
  "message": "Validation failed",
  "data": null,
  "errors": {
    "email": "Must be a valid email address"
  }
}
```

### HTTP Status Codes

| Status | Meaning |
| :--- | :--- |
| `400` | Invalid request or validation failure |
| `401` | Invalid email/password or invalid authentication token |
| `409` | Email already registered |
| `415` | Unsupported media type |
| `500` | Unexpected server error |

### Error Response Examples

**Validation Error (`400 Bad Request`):**
```json
{
  "success": false,
  "message": "Validation failed",
  "data": null,
  "errors": {
    "email": "Must be a valid email address",
    "organization.country": "Must be a valid ISO 3166-1 alpha-2 country code"
  }
}
```

**Invalid Credentials (`401 Unauthorized`):**
```json
{
  "success": false,
  "message": "Invalid email or password",
  "data": null,
  "errors": null
}
```

**Duplicate Email (`409 Conflict`):**
```json
{
  "success": false,
  "message": "Email is already registered",
  "data": null,
  "errors": null
}
```

> **Security Rule:** Error responses must never expose password hashes, database errors, stack traces, or internal implementation details.

---

## 8. Frontend Integration Contract

### Registration Flow
1. Frontend submits user and organization details in a single `POST /api/auth/register` request.
2. Backend returns the successful `201 Created` registration response.
3. Frontend redirects the user to the Login page.
4. Registration response does **not** contain an access token.

### Login Flow
1. Frontend submits `email` and `password` to `POST /api/auth/login`.
2. Backend returns the JWT `accessToken`, `tokenType`, `expiresIn`, and authenticated `user` details.
3. Frontend keeps the `accessToken` in **application memory**.
4. Protected API requests must include the header:  
   `Authorization: Bearer <accessToken>`