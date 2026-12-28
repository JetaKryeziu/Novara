
# Novara

**Explore. Learn. Play.**

Novara is a space-themed educational web application that combines
personalized learning, adaptive quizzes, gamification, and relaxation.

## Project Overview

Students upload private lecture materials, from which the application
automatically generates educational questions.

Questions are represented as interactive stars in a personal galaxy.
Incorrect answers temporarily lock a star and require a learning
recovery task before a different question variant becomes available.

Mastering a star for the first time rewards the student with exactly
10 seconds of gameplay time, which can be used in a separate Unity
game hub.

## Planned Features

- Student authentication and administration
- Role-based access control
- Private PDF uploads
- Automatic question generation
- Interactive 3D galaxy with a 2D fallback
- Adaptive questions and learning recovery tasks
- Learning progress tracking
- Gameplay time rewards
- Unity game hub integration

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 21 | Application target version |
| Spring Boot 4.2.1 | Application framework |
| Spring MVC | Web application architecture |
| Thymeleaf | Server-side HTML templates |
| Spring Security | Authentication and authorization |
| Spring Data JPA | Database access |
| Hibernate | Object-relational mapping |
| MySQL 8 | Development database |
| H2 | Testing database |
| Maven Wrapper | Build and dependency management |
| JUnit 5 | Automated testing |
| HTML, CSS, JavaScript | Frontend development |
| Unity | External game hub integration |

## Project Status

The project is currently under development.

### Completed Foundation

- [x] Spring Boot initialization
- [x] Maven Wrapper configuration
- [x] Initial Spring MVC controller
- [x] Initial Thymeleaf template
- [x] Automated application and MVC tests
- [x] Development and testing profiles
- [x] Initial database configuration

### In Progress

- [ ] Database design review
- [ ] Visual identity and wireframe review
- [ ] Database migrations and JPA entities
- [ ] Authentication and authorization
- [ ] Educational modules
- [ ] Question generation
- [ ] Gamification system
- [ ] Unity integration

## Requirements

- Java JDK 21 or compatible JDK
- MySQL Server 8.x
- Git

Maven does not need to be installed globally because the project
includes the Maven Wrapper.

## Database Setup

**N07 draft** — Starting the development profile runs Flyway V1 and V2
automatically before Hibernate validates the schema. Review the
[schema contract](N07.md) with the team before starting against MySQL.
Use an empty development schema for the initial migration. Automatic
baselining and Flyway cleaning are disabled.

Novara uses separate database profiles:

| Profile | Database | Purpose |
|---|---|---|
| dev | MySQL | Local development |
| test | H2 | Automated testing |

Create a local MySQL database and a dedicated development user:

```sql
CREATE DATABASE IF NOT EXISTS novara_db
CHARACTER SET utf8mb4
COLLATE utf8mb4_unicode_ci;

CREATE USER 'novara_user'@'localhost'
IDENTIFIED BY 'YOUR_UNIQUE_PASSWORD';

GRANT ALL PRIVILEGES ON novara_db.*
TO 'novara_user'@'localhost';
```

Replace the placeholder password with your own local password.

Never commit real database credentials or API keys.

## Running the Application

### Git Bash

From the repository root:

```bash
cd novara

export NOVARA_DB_USER="novara_user"

read -rsp "MySQL password: " NOVARA_DB_PASSWORD
echo
export NOVARA_DB_PASSWORD

./mvnw spring-boot:run
```

### PowerShell

```powershell
cd novara

$env:NOVARA_DB_USER = "novara_user"

$env:NOVARA_DB_PASSWORD = [System.Net.NetworkCredential]::new("", (Read-Host "MySQL password" -AsSecureString)).Password

.\mvnw.cmd spring-boot:run
```

Open the application at:

http://localhost:8080

## Running Tests

Git Bash:

```bash
./mvnw clean test
```

PowerShell:

```powershell
.\mvnw.cmd clean test
```

Automated tests use the H2 test profile and do not require an active
MySQL server.

## Building the Application

```bash
./mvnw clean package
```

## Architecture

See [N08](N08.md) for package conventions, transaction boundaries, ownership checks and shared DTOs.

Novara follows a layered architecture:

```text
Controller
    |
Service
    |
Repository
    |
Database
```

The application uses dependency injection and separates presentation,
business logic, and data persistence.

## Project Management

Development is organized using GitHub feature branches and Trello cards.

- GitHub: https://github.com/JetaKryeziu/Novara
- Trello: https://trello.com/b/sJqeohxM/novara

Branch naming convention:

```text
feature/NXX-description
```

## Team

| Member | Main Responsibility |
|---|---|
| Jeta Kryeziu | Gamification, backend and Unity integration |
| Sara Besimi | Administration, security and data persistence |
| Vesa Kastrati | Educational modules, materials and quizzes |

## Academic Information

- University: University "Ukshin Hoti" Prizren
- Faculty: Faculty of Computer Science
- Course: Framework
- Lecturer: Prof. Ass. Dr. Lamir Shkurti

## License

See the [LICENSE](LICENSE) file for licensing information.
