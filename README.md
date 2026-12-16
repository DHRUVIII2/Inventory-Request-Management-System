# Inventory Request Management System (FSD-06)

A full-stack **Inventory Request Management System** built with **Spring Boot**, **MongoDB Atlas**, and **React (Vite)** featuring JWT authentication, role-based access control (`STAFF` and `ADMIN`), real-time inventory stock tracking, and strict backend stock-quantity enforcement.

---

## Overview

- **STAFF** users can register, log in, view real-time inventory availability, submit inventory requests, and check their request statuses (`PENDING`, `APPROVED`, `REJECTED`).
- **ADMIN** users can create, update, and delete inventory items, inspect all inventory requests (with optional status filtering), and approve or reject pending requests.
- **Critical Business Rule**: Requested quantity must not exceed available inventory stock.
  - Requests exceeding current `availableQuantity` are rejected on creation (`400 Bad Request`).
  - On approval (`POST /api/requests/{id}/approve`), stock is verified and decremented atomically in MongoDB (`409 Conflict` if stock became insufficient).

---

## Tech Stack

- **Backend**: Java 21, Spring Boot 3.4.3 (`spring-boot-starter-web`, `spring-boot-starter-security`, `spring-boot-starter-validation`), JJWT (`0.12.6`), BCrypt
- **Database**: MongoDB Atlas (`spring-boot-starter-data-mongodb`)
- **Frontend**: React 19, Vite 6, React Router DOM 7 (`frontend/`)
- **Hosting / Deployment**: Render Docker Web Service (`request-system/Dockerfile`, `render.yaml`) + Vercel (`frontend/vercel.json`)

---

## Project Structure

```text
Inventory request System/
├── request-system/
│   ├── src/main/java/com/inventory/request_system/
│   │   ├── config/          # SecurityConfig, MongoConfig, AdminSeedRunner, URI normalization
│   │   ├── controller/      # AuthController, HealthController, InventoryController, InventoryRequestController
│   │   ├── dto/             # Request & response DTOs with Jakarta Bean Validation
│   │   ├── exception/       # GlobalExceptionHandler & ApiException
│   │   ├── model/           # MongoDB @Document classes (User, InventoryItem, InventoryRequest) & enums
│   │   ├── repository/      # Spring Data MongoDB repositories
│   │   ├── security/        # JwtService, JwtAuthenticationFilter, UserDetailsService, auth handlers
│   │   └── service/         # AuthService, InventoryService, InventoryRequestService
│   ├── src/main/resources/
│   │   ├── application.properties
│   │   └── META-INF/spring.factories
│   ├── src/test/java/       # Service unit tests & WebMvc security/validation tests
│   ├── Dockerfile           # Multi-stage Docker build for Render
│   ├── .env.example         # Environment variable template (safe for Git)
│   └── pom.xml
├── frontend/                # React + Vite frontend (Vercel ready)
│   ├── src/
│   │   ├── api/             # Fetch API client & base URL configuration
│   │   ├── components/      # Navbar, ProtectedRoute, WakeupBanner
│   │   ├── context/         # AuthContext (JWT & role session persistence)
│   │   └── pages/           # LoginPage, RegisterPage, StaffDashboard, AdminDashboard
│   ├── .env.example         # VITE_API_BASE_URL template
│   ├── vercel.json          # SPA rewrite rules for Vercel
│   └── package.json
├── render.yaml              # Render Docker Web Service configuration
└── README.md
```

---

## User Roles & Permissions

| Action / Resource | Public | `STAFF` | `ADMIN` |
| --- | :---: | :---: | :---: |
| Health check (`GET /api/health`) | Yes | Yes | Yes |
| Register (`POST /api/auth/register`) & Login (`POST /api/auth/login`) | Yes | Yes | Yes |
| Current user profile (`GET /api/auth/me`) | No (`401`) | Yes | Yes |
| View inventory items (`GET /api/inventory`, `GET /api/inventory/{id}`) | No (`401`) | Yes | Yes |
| Create / Update / Delete inventory items | No (`401`) | No (`403`) | Yes |
| Submit inventory request (`POST /api/requests`) | No (`401`) | Yes | No (`403`) |
| View own requests (`GET /api/requests/my`) | No (`401`) | Yes | No (`403`) |
| View all requests (`GET /api/requests`) | No (`401`) | No (`403`) | Yes |
| Approve / Reject requests | No (`401`) | No (`403`) | Yes |

---

## API Endpoints

All protected endpoints require the header: `Authorization: Bearer <JWT_TOKEN>`.

| Method | Endpoint | Role / Access | Description |
| --- | --- | --- | --- |
| `GET` | `/api/health` | Public | Service & MongoDB Atlas connectivity check (`ping`) |
| `POST` | `/api/auth/register` | Public | Register a `STAFF` or `ADMIN` user; returns JWT & user summary |
| `POST` | `/api/auth/login` | Public | Authenticate with email & password; returns JWT & user summary |
| `GET` | `/api/auth/me` | Authenticated | Return current authenticated user details |
| `GET` | `/api/inventory` | Authenticated | List all inventory items sorted by name |
| `GET` | `/api/inventory/{id}` | Authenticated | Get a single inventory item by ID |
| `POST` | `/api/inventory` | `ADMIN` | Create a new inventory item |
| `PUT` | `/api/inventory/{id}` | `ADMIN` | Update an existing inventory item |
| `DELETE` | `/api/inventory/{id}` | `ADMIN` | Delete an item (rejected with `409` if linked requests exist) |
| `POST` | `/api/requests` | `STAFF` | Submit request (`requestedQuantity` must be `>= 1` and `<= availableQuantity`) |
| `GET` | `/api/requests/my` | `STAFF` | List requests submitted by the authenticated `STAFF` user |
| `GET` | `/api/requests` | `ADMIN` | List all requests (optional `?status=PENDING\|APPROVED\|REJECTED`) |
| `GET` | `/api/requests/{id}` | `ADMIN` or Request Owner | Get single request details with live stock quantity |
| `POST` | `/api/requests/{id}/approve` | `ADMIN` | Approve `PENDING` request and atomically decrement item stock |
| `POST` | `/api/requests/{id}/reject` | `ADMIN` | Reject `PENDING` request with optional remarks |

---

## MongoDB Collections Schema

### `users`
| Field | Type | Notes |
| --- | --- | --- |
| `_id` | `ObjectId` (`String`) | Primary key |
| `name` | `String` | User full name |
| `email` | `String` | Unique index, stored lowercase |
| `password` | `String` | BCrypt hash |
| `role` | `String` | `STAFF` or `ADMIN` |
| `createdAt` | `Instant` | Account creation timestamp |

### `inventory_items`
| Field | Type | Notes |
| --- | --- | --- |
| `_id` | `ObjectId` (`String`) | Primary key |
| `name` | `String` | Unique index |
| `category` | `String` | Item category |
| `description` | `String` | Optional item description |
| `availableQuantity` | `Integer` | Non-negative stock count (`>= 0`) |
| `unit` | `String` | Unit of measure (default `"pcs"`) |
| `version` | `Long` | Optimistic locking version |
| `createdAt` | `Instant` | Creation timestamp |
| `updatedAt` | `Instant` | Last updated timestamp |

### `inventory_requests`
| Field | Type | Notes |
| --- | --- | --- |
| `_id` | `ObjectId` (`String`) | Primary key |
| `staffId` | `String` | Indexed reference to `users._id` |
| `staffName` | `String` | Staff display name |
| `staffEmail` | `String` | Staff email |
| `itemId` | `String` | Indexed reference to `inventory_items._id` |
| `itemName` | `String` | Item name |
| `itemCategory` | `String` | Item category |
| `itemUnit` | `String` | Item unit |
| `requestedQuantity` | `Integer` | Requested units (`>= 1` and `<= availableQuantity`) |
| `status` | `String` | Indexed: `PENDING`, `APPROVED`, or `REJECTED` |
| `purpose` | `String` | Optional request purpose |
| `adminRemarks` | `String` | Optional approval/rejection remarks |
| `reviewedById` | `String` | Reviewing admin's user ID |
| `reviewedByName` | `String` | Reviewing admin's name |
| `createdAt` | `Instant` | Request submission timestamp |
| `reviewedAt` | `Instant` | Review timestamp |

---

## Configuration & Environment Variables

`request-system/src/main/resources/application.properties` loads values from environment variables (and optionally from `request-system/.env` during local development) with no hardcoded secrets:

| Variable | Required | Default | Description |
| --- | :---: | --- | --- |
| `MONGODB_URI` | Yes | — | MongoDB Atlas connection string (`mongodb+srv://...`, set in `.env` or Render env vars) |
| `JWT_SECRET` | Yes | — | Signing secret for JWTs (minimum 32 characters) |
| `JWT_EXPIRATION` | No | `86400000` | JWT lifetime in milliseconds (24h) |
| `CORS_ALLOWED_ORIGINS` | No | `http://localhost:5173` | Comma-separated allowed frontend origins |
| `PORT` | No | `8080` | HTTP server port (set automatically by Render) |
| `SEED_ADMIN_NAME` | No | `System Admin` | Display name for optional seeded admin |
| `SEED_ADMIN_EMAIL` | No | *(empty)* | Optional email to auto-create an initial `ADMIN` on startup |
| `SEED_ADMIN_PASSWORD` | No | *(empty)* | Password for the optional seeded `ADMIN` |

---

## Build & Run Steps

### Prerequisites
- Java 21+
- Maven Wrapper (`./mvnw` or `.\mvnw.cmd` included)
- Node.js 20+ and npm (for `frontend/`)
- A MongoDB Atlas cluster (with a database user and connection string)

### 1. Clone the Repository
```bash
git clone https://github.com/DHRUVIII2/Inventory-Request-Management-System.git
cd "Inventory-Request-Management-System/request-system"
```

### 2. Configure Environment Variables
```bash
cp .env.example .env
# Edit .env and set MONGODB_URI, JWT_SECRET, and CORS_ALLOWED_ORIGINS
```
*(On Windows PowerShell, use `copy .env.example .env`.)*

### 3. Run Unit & Security Tests
```bash
./mvnw test
# Windows PowerShell: .\mvnw.cmd test
```

### 4. Run Locally
```bash
./mvnw spring-boot:run
# Windows PowerShell: .\mvnw.cmd spring-boot:run
```
Verify the running API:
- Health check: `http://localhost:8080/api/health`

### 5. Build Executable JAR / Docker Image (Render Ready)
```bash
./mvnw clean package
docker build -t inventory-request-api .
```
To deploy later on Render, connect this repository using `render.yaml` and configure `MONGODB_URI` and `CORS_ALLOWED_ORIGINS` in the Render dashboard.

### 6. Run & Build the Frontend (`frontend/`)
```bash
cd ../frontend
cp .env.example .env   # Windows PowerShell: copy .env.example .env
npm install
npm run dev
```
- The dev server runs on `http://localhost:5173` and connects to `VITE_API_BASE_URL` (defaulting to `https://inventory-request-management-system-tmqo.onrender.com`).
- To build for production (or deploy `frontend/` as the Root Directory on Vercel using `vercel.json`):
```bash
npm run build
```

---

## Live Deployment & Verification

- **GitHub Repository**: https://github.com/DHRUVIII2/Inventory-Request-Management-System
- **Live Backend URL (Render)**: https://inventory-request-management-system-tmqo.onrender.com
- **Health Check Endpoint**: https://inventory-request-management-system-tmqo.onrender.com/api/health
- **Live Frontend URL (Vercel)**: `[TODO: fill in live Vercel frontend URL]`
- **Database**: MongoDB Atlas (configured via `MONGODB_URI` environment variable)

### Example Live Requests
```bash
# Check API and MongoDB Atlas connectivity
curl https://inventory-request-management-system-tmqo.onrender.com/api/health

# Register a STAFF user
curl -X POST https://inventory-request-management-system-tmqo.onrender.com/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"name":"Staff User","email":"staff@example.com","password":"Password123!","role":"STAFF"}'
```
