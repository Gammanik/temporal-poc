# Temporal Loan Application POC

A proof-of-concept loan application workflow built with Temporal and Kotlin/Spring Boot.

## Features

- **Automated credit checking** with retry policies
- **Decision-making** based on credit score thresholds
- **Manual review workflow** with timeout handling
- **Contract generation** for approved loans
- **Temporal UI** for workflow visualization

## Quick Start

1. Start Temporal server:
```bash
docker-compose up -d
```

2. Run the application:
```bash
./gradlew bootRun
```

3. Access Temporal UI at `http://localhost:8089`

## Usage

Submit a loan application:
```bash
curl -X POST http://localhost:8080/api/loan/apply \
  -H "Content-Type: application/json" \
  -d '{
    "applicationId": "APP-001",
    "applicantName": "John Doe",
    "amount": 50000,
    "income": 75000
  }'
```

## Workflow

1. **Credit Check** - Validates applicant creditworthiness
2. **Decision** - Auto-approve, reject, or flag for manual review
3. **Manual Review** (if needed) - 7-day timeout before auto-rejection
4. **Contract Generation** - Creates contract for approved loans

## Tech Stack

- Kotlin 2.2.20
- Spring Boot 3.4.1
- Temporal SDK 1.26.0
- PostgreSQL 16