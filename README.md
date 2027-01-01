# MediCore Hospital Management System

MediCore is a hospital-management application built with Java 21, Spring Boot 3.4.3, PostgreSQL/H2, and a React frontend (frontend integration is tracked separately as project work).

## Backend features

- JWT-based authentication and role-aware API access.
- Patient and doctor directory management.
- Appointment booking, cancellation, completion, and rescheduling.
- Doctor availability and appointment-slot lookup.
- Medical records and prescriptions.
- Billing and payment-status tracking.
- Medicine inventory and low-stock indicators.
- Bed admission and discharge management.
- Notifications and administrative audit logs.
- FAQ assistant with optional Spring AI integration.
- OpenAPI documentation through springdoc.

## Technology

- Java 21 and Spring Boot 3.4.3
- Spring Web, Spring Security, OAuth2 Resource Server
- Spring JDBC and PostgreSQL
- H2 for local development
- Spring Cache and optional Redis
- Spring AI OpenAI integration (optional)
- Maven

## Run locally

Requirements: Java 21 and Maven.

```bash
mvn spring-boot:run
```

The default local profile uses an in-memory H2 database. The API is available at `http://localhost:8080`.

Useful URLs:

- Health check: `GET /api/health`
- OpenAPI UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI specification: `http://localhost:8080/v3/api-docs`

## Configuration

Environment variables can override the defaults in `src/main/resources/application.yml`:

| Variable | Purpose |
| --- | --- |
| `PORT` | HTTP port (default 8080) |
| `JDBC_URL` | Database JDBC URL |
| `DB_USER`, `DB_PASSWORD` | Database credentials |
| `JWT_SECRET` | JWT signing secret; set a strong value outside local development |
| `DEMO_MODE` | Enable or disable demo data |
| `DEMO_PASSWORD` | Local demo-account password |
| `ADMIN_PASSWORD` | Optional admin password override |
| `REDIS_URL` | Redis connection URL |
| `CACHE_TYPE` | Cache implementation |
| `OPENAI_API_KEY` | Optional key for the FAQ assistant |
| `AI_MODEL` | OpenAI chat model name |

Never commit real credentials or production secrets.

## Main API groups

| Area | Routes |
| --- | --- |
| Authentication | `POST /api/auth/login` |
| Dashboard | `GET /api/dashboard` |
| Patients | `GET, POST /api/patients` |
| Doctors | `GET, POST /api/doctors` |
| Appointments | `GET, POST /api/appointments`, `GET /api/slots`, `PATCH /api/appointments/{id}`, `PATCH /api/appointments/{id}/reschedule` |
| Medical records | `GET, POST /api/records` |
| Billing | `GET, POST /api/bills`, `PATCH /api/bills/{id}` |
| Pharmacy | `GET, POST /api/medicines`, `PATCH /api/medicines/{id}` |
| Beds | `GET, POST /api/beds`, `PATCH /api/beds/{id}` |
| Notifications | `GET /api/notifications` |
| Audit | `GET /api/audit` |
| FAQ assistant | `POST /api/assistant` |

Protected endpoints require a bearer token. Access is restricted by application roles; consult the controller and OpenAPI specification for request schemas and role requirements.

## Run tests

```bash
mvn test
```

## Project status

The backend foundation and core REST endpoints are under development. Frontend integration, automated verification, deployment configuration, and final documentation are part of the remaining project milestones.
