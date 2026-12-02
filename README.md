# Smallbank

A small banking demo built with Spring Boot 4 and Spring Modulith. It covers user accounts, money transfers, idempotent transfers, and concurrency-safe withdrawals, with tests that hit the race conditions directly.

## Features

- **Users and accounts**: open an account with an opening balance, look up an account by user, read a balance.
- **Transfers**: move money between two users inside a single transaction. If any step fails, the debit is rolled back.
- **Idempotent transfers**: a transfer carries an idempotency key. Retrying with the same key does nothing, and a unique constraint protects against two concurrent requests with the same key.
- **Concurrency control**:
  - Pessimistic locking (`SELECT ... FOR UPDATE`) for debits and credits.
  - Optimistic path for comparison in tests.
- **Modular structure**: packages `accounts`, `users`, and `transactions` are Spring Modulith modules, verified by `ModularityTest`.

## Tech stack

- Java 21
- Spring Boot 4.2.0 (Web MVC, Data JPA)
- Spring Modulith 2.2.0-M1
- H2 (default, in-memory) or PostgreSQL
- JUnit 5 and AssertJ for tests

## Project layout

```
src/main/java/com/example/smallbank/
├── accounts/          AccountService, AccountInfo, exceptions
│   └── internal/      AccountEntity, AccountRepository (not visible to other modules)
├── users/             UserService, UserInfo
│   └── internal/      UserEntity, UserRepository
└── transactions/      TransferService
    └── internal/      TransferRecordEntity, TransferRecordRepository
```

Anything under `internal/` is private to its module. Other modules must go through the public services.

## Getting started

### Prerequisites

- JDK 21
- Maven (or use the included `mvnw` / `mvnw.cmd` wrapper)
- Docker, only if you want to run against PostgreSQL

### Run with H2 (no setup)

```bash
./mvnw spring-boot:run
```

On Windows, use `mvnw.cmd spring-boot:run`.

### Run with PostgreSQL

The `postgres` profile expects a database at `localhost:5440`:

```bash
docker run -d --name smallbank-pg -p 5440:5432 \
  -e POSTGRES_PASSWORD=bank -e POSTGRES_DB=smallbank postgres:16
./mvnw spring-boot:run -Dspring-boot.run.profiles=postgres
```

The default credentials in `application-postgres.properties` are for local development only. Change them before using this anywhere else.

## Running tests

```bash
./mvnw test
```

The concurrency tests (`ConcurrentWithdrawalTest`, `ConcurrentOptimisticWithdrawalTest`, `ConcurrentIdempotentTransferTest`) start several threads against the same account and check that the final balance is correct. `ModularityTest` fails the build if a module reaches into another module's `internal` package.

## Contributing

Contributions are welcome. Please:

1. Fork the repository and create a branch.
2. Keep the module boundaries intact. Don't import anything from another module's `internal` package.
3. Make sure `./mvnw test` passes.
4. Open a pull request describing what changed and why.

## License

This project is released under the [MIT License](LICENSE).
