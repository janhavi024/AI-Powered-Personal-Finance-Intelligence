# FinSight — AI-Powered Personal Finance Intelligence

A full-stack personal-finance application built with React, Java/Spring Boot and PostgreSQL. It supports transaction tracking, CSV statement import, automatic rule-based categorisation, budgets, spending analytics and a locally hosted LLM assistant through Ollama. Supabase can host the PostgreSQL database.

## Implemented features

- Monthly dashboard: income, expenses, net balance and expense-category breakdown.
- Transaction management: create, list and delete income/expense transactions.
- CSV import: common bank CSV headers for date, description/narration, amount, debit and credit; amount normalisation, basic date parsing and duplicate-looking row skipping.
- Automatic categorisation: editable keyword rules for common expense and income categories. This is deterministic rule-based categorisation, not a trained ML model.
- Budget planner: create monthly category budgets and view spent-versus-limit progress.
- Spending insights: database-driven observations plus optional locally generated LLM summaries.
- AI finance assistant: sends recent transaction context and a user question to a local Ollama chat model.
- PostgreSQL schema includes transaction, category, budget, investment and recurring-payment (SIP/EMI/subscription) tables. Investment and recurring-payment tables are schema foundations; their full CRUD workflows are not yet included.

## Stack

- Frontend: React 18, Vite, Recharts, Lucide
- Backend: Java 17, Spring Boot 3, Spring JDBC, REST APIs, Bean Validation
- Database: PostgreSQL; Supabase-hosted PostgreSQL supported through JDBC
- Local LLM: Ollama HTTP API (default model `olmo2:7b`; configurable)
- CSV: Apache Commons CSV

## Requirements

Java 17+, Maven 3.9+, Node.js 20+, a PostgreSQL database (local or Supabase), and Ollama 0.5.5+ for local LLM features. Docker is optional if you prefer the included local PostgreSQL setup.

## 1. Database setup (choose one)

### Option A — local PostgreSQL with Docker (fastest demo path)

From the repository root run:

```bash
docker compose up -d
```

This creates `finance_db` with demo-only credentials (`postgres` / `postgres`) and automatically runs the schema and synthetic seed data on the first database initialization. These credentials are only for the local Docker database; they are not Supabase credentials. To reset the demo database and re-run seed scripts, run `docker compose down -v` and then `docker compose up -d` (this deletes the local database volume).

Default local backend settings are already compatible with this database: `jdbc:postgresql://localhost:5432/finance_db`, username `postgres`, password `postgres`.

### Option B — Supabase PostgreSQL



1. Create/open your Supabase project.
2. Open **Project Settings → Database → Connection string** and choose the URI/JDBC-compatible connection details.
3. Use the database host, database name, username and database password in environment variables. The JDBC URL format is:

```text
jdbc:postgresql://YOUR_DB_HOST:5432/postgres?sslmode=require
```

4. Run the SQL files in the Supabase **SQL Editor** in this order:
   - `database/schema.sql`
   - `database/seed.sql`

Do not put Supabase database passwords, service-role keys or connection strings containing passwords in source code or GitHub. Supabase credentials are not included in this ZIP.

## 2. Configure backend environment

Copy `backend/.env.example` as a reference. Set these variables in your terminal or IDE run configuration (Spring Boot does not automatically load `.env` files by default):

- `DB_URL` — JDBC connection string for Supabase/local PostgreSQL
- `DB_USERNAME` — database username
- `DB_PASSWORD` — database password
- `OLLAMA_BASE_URL` — normally `http://localhost:11434`
- `OLLAMA_MODEL` — model tag downloaded locally, default `olmo2:7b`

### Windows PowerShell example

```powershell
$env:DB_URL="jdbc:postgresql://YOUR_DB_HOST:5432/postgres?sslmode=require"
$env:DB_USERNAME="postgres"
$env:DB_PASSWORD="YOUR_DATABASE_PASSWORD"
$env:OLLAMA_BASE_URL="http://localhost:11434"
$env:OLLAMA_MODEL="olmo2:7b"
cd backend
mvn spring-boot:run
```

### macOS/Linux example

```bash
export DB_URL="jdbc:postgresql://YOUR_DB_HOST:5432/postgres?sslmode=require"
export DB_USERNAME="postgres"
export DB_PASSWORD="YOUR_DATABASE_PASSWORD"
export OLLAMA_BASE_URL="http://localhost:11434"
export OLLAMA_MODEL="olmo2:7b"
cd backend
mvn spring-boot:run
```

Backend: `http://localhost:8080`.

## 3. Set up Ollama (local LLM)

Ollama is software you install on your own computer. It downloads and runs model weights locally and exposes a local HTTP API. The model is not bundled in this repository or ZIP; each developer downloads it on their machine.

1. Install Ollama from the official site: https://ollama.com
2. Open a terminal and run:

```bash
ollama pull olmo2:7b
ollama run olmo2:7b
```

Ollama serves its API at `http://localhost:11434` by default. Keep the Ollama service running while using the app's AI assistant. The configured default is **OLMo 2 7B** (`olmo2:7b`). It is downloaded separately and is not bundled in the ZIP. The local Ollama API at `http://localhost:11434` does not require an API key. To use a different model, pull it and set `OLLAMA_MODEL` to the exact model tag. Local inference speed depends on your hardware and model size.

## 4. Start frontend

```bash
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173`. Optionally set `VITE_API_BASE_URL` in `frontend/.env` if the backend is not running at `http://localhost:8080`.

## API routes

- `GET /api/dashboard?month=YYYY-MM`
- `GET|POST|DELETE /api/transactions`
- `GET /api/categories`
- `GET|POST|DELETE /api/budgets`
- `GET /api/insights`
- `POST /api/insights/ai` — Ollama summary
- `POST /api/assistant/chat` — body `{"message":"..."}`
- `POST /api/import/csv` — multipart field `file`

## Sample CSV

See `samples/bank-statement-sample.csv`. Bank statement formats vary; the importer supports common headers and may need adjustment for a particular bank's export. Review imported transactions for accuracy.

## Verification status

This ZIP has been prepared with a local Docker PostgreSQL option, synthetic seed records and OLMo 2 7B as the configured Ollama model. It has **not** been fully end-to-end tested in the packaging environment: Maven is not installed and the frontend dependency installation did not complete, so backend tests and the production frontend build could not be run here. Run the verification commands in `SETUP-CHECKLIST.md` before claiming a fully tested build.

## Before real-world use

This is a portfolio/demo project, not a production banking service. It currently has no authentication or per-user data isolation. Do not upload real sensitive financial data to a shared/public demo database. The LLM receives recent transaction descriptions, amounts, dates and categories as context; use synthetic data for demonstrations unless you have designed appropriate privacy controls. Rule-based categorisation can be wrong and should be reviewed. Investments and SIP/EMI/subscription are represented in the schema but do not yet have complete UI/API workflows. Add authentication, authorisation, per-user ownership, audit logs, robust import validation, tests and deployment hardening before production use.

## Security

Never commit `.env`, Supabase passwords, API keys, service-role keys or personal bank statements. This project uses Ollama locally and does not require an OpenAI API key. The ZIP contains only local demo database credentials and synthetic sample records; never replace them with real credentials before pushing.
