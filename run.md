# IssueFlow - Setup and Running Guide

## Prerequisites

- Java 21 or Java 25
- Maven 3.8+
- Docker and Docker Compose (for PostgreSQL)
- Git

## Database Setup

### Option 1: Using Docker Compose (Recommended)

Start PostgreSQL:
```bash
docker-compose -f compose.yml up -d
```

This starts PostgreSQL on `localhost:5432` with:
- Database: `issueflow`
- Username: `postgres`
- Password: `postgres`

### Option 2: Local PostgreSQL Installation

Ensure PostgreSQL is running on `localhost:5432` with credentials:
- Username: `postgres`
- Password: `postgres`
- Database: `issueflow`

Verify connection:
```bash
psql -h localhost -U postgres -d issueflow
```

## Building the Project

Clean and build:
```bash
./mvnw clean package
```

Skip tests during build (for faster builds):
```bash
./mvnw clean package -DskipTests
```

## Running the Application

### Development Mode (with hot reload)

```bash
./mvnw spring-boot:run
```

The app will start on `http://localhost:8080`

### Production Mode (from JAR)

```bash
java -jar target/issueflow-*.jar
```

## Running Tests

### All Tests

```bash
./mvnw clean test
```

### Specific Test Class

```bash
./mvnw -Dtest=AuthControllerTest test
./mvnw -Dtest=UserControllerTest test
./mvnw -Dtest=ProjectControllerTest test
./mvnw -Dtest=TicketControllerTest test
./mvnw -Dtest=CommentControllerTest test
./mvnw -Dtest=AuditLogControllerTest test
./mvnw -Dtest=TicketDependencyControllerTest test
./mvnw -Dtest=AttachmentControllerTest test
./mvnw -Dtest=TicketCsvImportExportTest test
./mvnw -Dtest=SoftDeleteRestoreControllerTest test
./mvnw -Dtest=TicketEscalationServiceTest test
./mvnw -Dtest=AutoAssignmentControllerTest test
```

### Running with Coverage

```bash
./mvnw clean test jacoco:report
# Report available at: target/site/jacoco/index.html
```

## Configuration Profiles

### Development (Default)

- Profile: `default`
- Database: PostgreSQL on `localhost:5432`
- Configuration file: `src/main/resources/application.yaml`

```yaml
spring:
  application:
    name: issueflow
  config:
    import: optional:file:./local-context/application-local.yaml
```

### Testing

- Profile: `test`
- Database: H2 in-memory (isolated per test)
- Configuration file: `src/test/resources/application-test.yaml`
- Automatically activated during `./mvnw test`

## Verification Steps

### 1. Check Build Success
```bash
./mvnw clean package
# Should show: BUILD SUCCESS
```

### 2. Start the Application
```bash
./mvnw spring-boot:run
# Should show: Started IssueFlowApplication in X seconds
```

### 3. Test Authentication (in another terminal)

Create a test user:
```bash
curl -X POST http://localhost:8080/users \
  -H "Content-Type: application/json" \
  -d '{
    "username": "testuser",
    "email": "test@example.com",
    "fullName": "Test User",
    "role": "DEVELOPER",
    "password": "testpass123"
  }'
```

Login:
```bash
curl -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"testuser","password":"testpass123"}'
```

This returns a JWT token. Use it in subsequent requests:
```bash
curl http://localhost:8080/auth/me \
  -H "Authorization: Bearer <token>"
```

### 4. Run All Tests
```bash
./mvnw clean test
# Should show: Tests run: XX, Failures: 0, Errors: 0
```

## Project Structure

```
issueflow-java/
├── src/main/java/com/att/tdp/issueflow/
│   ├── controller/          # REST endpoints
│   ├── service/             # Business logic
│   ├── repository/          # JPA repositories
│   ├── model/
│   │   ├── entity/          # JPA entities
│   │   ├── dto/             # Request/response DTOs
│   │   └── enum/            # Domain enums
│   ├── security/            # JWT & auth config
│   └── IssueFlowApplication.java
├── src/main/resources/
│   ├── application.yaml     # Main config
│   └── data.sql             # Initial data
├── src/test/java/com/att/tdp/issueflow/
│   └── *ControllerTest.java # Integration tests
├── src/test/resources/
│   └── application-test.yaml # Test config
├── pom.xml
├── compose.yml              # Docker setup
└── README.md
```

## Troubleshooting

### Port 8080 Already in Use
```bash
# Find and kill the process using port 8080
lsof -i :8080
kill -9 <PID>
```

### PostgreSQL Connection Refused
1. Ensure Docker is running: `docker ps`
2. Start compose: `docker-compose -f compose.yml up -d`
3. Check logs: `docker-compose logs postgres`

### Tests Fail with H2 Issues
- Clear Maven cache: `rm -rf ~/.m2/repository`
- Rebuild: `./mvnw clean package`

### Out of Memory During Build
```bash
export MAVEN_OPTS="-Xmx1024m"
./mvnw clean package
```

## Development Notes

- JWT tokens expire in 24 hours
- Tests use H2 in-memory database (no PostgreSQL needed)
- Attachments stored in `uploads/attachments/` directory
- Soft-deleted records remain in database but are hidden from regular APIs
- ADMIN-only endpoints require `Role.ADMIN`
