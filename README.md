# ImportFlow: Reliable CSV Import Service

[![Build and verify](https://github.com/saad-aboulhoda/importflow/actions/workflows/ci.yml/badge.svg)](https://github.com/saad-aboulhoda/importflow/actions/workflows/ci.yml)
![Java 21](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3-6DB33F)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-Testcontainers-336791)

Large CSV imports can fail halfway through when an application crashes. ImportFlow processes product files in background batches and stores each batch's products, validation errors and checkpoint in one PostgreSQL transaction. After a restart, an interrupted job resumes from its last committed record without duplicating products or rejection records.

Users can sign in, upload CSVs, track progress, search their products, download rejected-row reports and retry eligible failed imports. Earlier committed batches remain if a later batch fails.

## Run

Install Docker with Compose, then:

```sh
cp .env.example .env
# Set DB_PASSWORD in .env to a local password.
docker compose up --build -d --wait
```

On PowerShell, use `Copy-Item .env.example .env` for the first command. If port 5432 is already occupied, set `DB_PORT=5433` in `.env`.

Open http://localhost:8080 and sign in with a development account:

- `alice` / `alice-local-only`
- `bob` / `bob-local-only`

These accounts are seeded only with the `dev` profile used by the Compose example. Upload `samples/valid.csv` or `samples/invalid-values.csv` to try the workflow.

Expected CSV format (UTF-8, with quoted commas/newlines supported):

```csv
sku,name,price,stock
SKU-001,Mechanical Keyboard,499.90,25
SKU-002,Wireless Mouse,149.00,40
```

SKUs are unique per user; the last valid record for a SKU updates that product. Invalid values are reported while processing continues. Malformed CSV structure fails the job.

Health: http://localhost:8080/actuator/health. `docker compose down` stops the service and preserves database/upload volumes; adding `-v` deletes that data.

## Tests

With Java 21 and Docker available:

```sh
./mvnw verify
python3 -m unittest discover -s scripts -p 'test_*.py'
```

On Windows, use `.\mvnw.cmd verify` and `python`. Integration tests use real PostgreSQL through Testcontainers.

## License

[MIT](LICENSE)
