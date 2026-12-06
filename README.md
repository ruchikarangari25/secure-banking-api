# Secure Bank API

REST API for banking transactions, built with Java 17, Spring Boot 3, Spring Security and JWT.

## Features
- BCrypt password hashing; account locks for 15 minutes after 5 failed logins
- Short-lived JWT access tokens (15 min) and single-use rotating refresh tokens (stored hashed)
- Role-based access (CUSTOMER, ADMIN) and ownership checks on every account
- Atomic transfers with row locking, deadlock-safe lock ordering, BigDecimal money
- Idempotency keys, so a retried request is not charged twice
- Validation, standard error responses, paginated history, Swagger UI
- Integration tests including a concurrency test

## Run
Needs JDK 17+ and Maven.

    mvn spring-boot:run -Dspring-boot.run.profiles=dev
    mvn test

Open http://localhost:8080/swagger-ui.html
The dev profile uses an in-memory database and a demo admin (admin@bank.local / Admin@12345). Never deploy it.

With PostgreSQL: create a database named bank with user bank, set the environment variables DB_PASSWORD, JWT_SECRET (32+ characters), ADMIN_EMAIL and ADMIN_PASSWORD, then run `mvn spring-boot:run -Dspring-boot.run.profiles=postgres`.

## API
| Method | Path | Access |
|---|---|---|
| POST | /api/auth/register, /login, /refresh, /logout | public |
| POST, GET | /api/accounts | logged in |
| GET | /api/accounts/{number}/transactions | owner |
| POST | /api/transfers (header Idempotency-Key) | owner of source |
| POST | /api/admin/deposits (header Idempotency-Key) | admin |

## Try it
1. Register, then login; copy accessToken.
2. In Swagger or Postman send header `Authorization: Bearer <token>`.
3. Open two accounts, deposit as admin, transfer, view history.

## Learning roadmap
1. Week 1: Spring Boot basics, layers (controller, service, repository), JPA entities.
2. Week 2: Spring Security filter chain, BCrypt, JWT structure; read SecurityConfig and AuthService.
3. Week 3: Transactions, locking, idempotency; read AccountService and break the tests on purpose.
4. Week 4: Add your own features and deploy.

## Ideas to extend
Flyway migrations, rate limiting, audit log, GitHub Actions CI, React frontend, email OTP.

## Known limitations
Learning project: no TLS termination, KYC or rate limiting; schema is managed by Hibernate.
Access tokens stay valid until expiry after logout.
## Screenshots
![Login]https://drive.google.com/file/d/1kNCDi8rRY0_YG9mLxyjxEMRe-xzvH1DZ/view?usp=sharing
![Transfer]https://drive.google.com/file/d/1DvG5A6Ct6-I8e6MvNADiIDcpqD0dDnwr/view?usp=sharing
