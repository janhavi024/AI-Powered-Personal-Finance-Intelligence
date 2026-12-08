# Quick setup checklist

## Local demo database
- [ ] Install Docker Desktop and start it.
- [ ] From the repo root run `docker compose up -d`. This initializes PostgreSQL, schema and synthetic demo records.
- [ ] Local DB demo credentials: database `finance_db`, user `postgres`, password `postgres` (local container only).

## Ollama / OLMo 2
- [ ] Install Ollama 0.5.5 or newer.
- [ ] Run `ollama pull olmo2:7b` once (model weights are downloaded separately; not bundled).
- [ ] Ensure Ollama is running at `http://localhost:11434`.

## Run the app
- [ ] In `backend/`, run `mvn spring-boot:run`.
- [ ] In `frontend/`, run `npm install` then `npm run dev`.
- [ ] Open `http://localhost:5173`.
- [ ] Try the synthetic dashboard data, CSV import (`samples/bank-statement-sample.csv`) and assistant.

## Supabase alternative
- [ ] Create your own Supabase project and run `database/schema.sql` then `database/seed.sql` in SQL Editor.
- [ ] Set your own `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` locally. Do not commit them.

## Verification
- [ ] Run `mvn test` in `backend/` and `npm run build` in `frontend/` on your machine.
- [ ] Only describe the project as fully tested after those commands and a manual end-to-end check pass.
