# LabLine

A queue management system for university lab sessions. Students join a
virtual help queue with a description of their problem; TAs see a live,
auto-grouped queue and claim, resolve, or defer requests. Built for
CS2043 (The Debugger).

## Stack

- **Backend:** Java 17, Spring Boot 4.1.2, Spring Security, Spring Data JPA
- **Database:** PostgreSQL (hosted on Neon)
- **Grouping service:** Python 3.11+, Flask, scikit-learn (TF-IDF + agglomerative clustering)
- **Frontend:** server-rendered HTML/CSS/JS (no separate frontend build)
- **Tests:** JUnit (Java), pytest (Flask)

## Prerequisites

- JDK 17 ([Eclipse Temurin](https://adoptium.net) recommended)
- Python 3.11+
- Access to the shared Neon PostgreSQL database (ask the team for credentials)
- No local Maven install needed — this repo uses the Maven wrapper (`mvnw` / `mvnw.cmd`)

## Setup

### 1. Environment variables

Set these as environment variables on your machine (do **not** commit real
values anywhere):

| Variable       | Description                                      | Example (dev)            |
|----------------|---------------------------------------------------|---------------------------|
| `DB_URL`       | JDBC URL for the shared Neon database              | `jdbc:postgresql://<host>/<db>?sslmode=require` |
| `DB_USER`      | Database username                                  | provided by team           |
| `DB_PASSWORD`  | Database password                                  | provided by team           |
| `GROUPING_URL` | Base URL of the Flask grouping service             | `http://localhost:5000` (default if unset) |

On Windows: System Properties → Environment Variables → add each under
"User variables," then restart your terminal/IDE so they're picked up.

### 2. Database schema

The app does **not** auto-create or alter tables
(`spring.jpa.hibernate.ddl-auto=validate`) — the schema must already match
before you start the app.

```bash
psql "$DB_URL" -f src/main/resources/db/schema.sql
```

If you want demo data to log in and see a populated queue immediately
(a course, an open lab session with join code `DEMO01`, categories, one
instructor/one TA/three student accounts, and a couple of sample
requests already in the queue):

```bash
psql "$DB_URL" -f src/main/resources/db/data.sql
```

All seeded demo accounts use the password `Password123!` — see the
comments at the top of `data.sql` for the account emails.

> The database is shared across the team. Only run `schema.sql` if the
> schema has actually changed (check with whoever last updated it first),
> and `data.sql` is safe to re-run any time — it clears its own seed rows
> before re-inserting them.

### 3. Start the question-grouping service (Flask)

```bash
cd grouping-service
pip install -r requirements.txt
python app.py
```

This runs on port 5000 by default, matching `GROUPING_URL`. If it's down
or slow, the Java side falls back gracefully — each request is shown on
its own instead of grouped (2-second timeout).

### 4. Start the Spring Boot app

```bash
./mvnw spring-boot:run        #