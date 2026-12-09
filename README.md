# Expacker — Spring Boot Version

Expacker is a clean, modern, and interview-focused expense management web application. It features a robust **Spring Boot REST API** backend, a **MySQL database** persistence layer, and a highly responsive **React + Vite + Tailwind CSS** frontend.

This project is built **without authentication** (no Spring Security, JWT, or role management) to serve as a pure, clean demonstration of Java/Spring Boot and React fundamentals for college placements and technical interviews.

---

## 🛠 Tech Stack

### Frontend
- **React.js** (Component-driven UI library)
- **Vite** (Next-generation, ultra-fast frontend build tool)
- **Tailwind CSS v4** (Utility-first CSS framework)
- **Axios** (Promise-based HTTP client for API integration)
- **React Router** (Declarative routing for React)
- **Lucide React** (Clean icon pack)

### Backend
- **Java 25** (latest Long-term Support release)
- **Spring Boot 3.5.16** (Web REST APIs, Configuration, Lifecycle)
- **Spring Data JPA & Hibernate** (ORM & Database Repository layer)
- **MySQL Driver** (Database connectivity)
- **Spring Boot Validation** (Request payload validation using Hibernate Validator)
- **Lombok** (Boilerplate reduction for models and DTOs)
- **Springdoc OpenAPI / Swagger** (Automatic API Documentation & testing sandbox)

### Database
- **MySQL** (Relational Database Management System)

---

## 📐 Architecture & Data Flow

The application implements a clean **Controller → Service → Repository** architectural pattern.

```
React (Frontend)
   │ (Axios HTTP Request)
   ▼
[Controllers] (ExpenseController / BudgetController)
   │ (Injects Service)
   ▼
[Services] (ExpenseService / BudgetService)
   │ (Injects Repository)
   ▼
[Repositories] (ExpenseRepository / BudgetRepository)
   │ (Hibernate ORM)
   ▼
MySQL Database (expenses and budgets tables)
```

### Key Object Conversion Flow (DTO Pattern)
1. **Request Received**: The controllers receive custom request DTOs (`ExpenseRequest` / `BudgetRequest`) containing validation constraints.
2. **Process Logic**: The services map the request DTOs to JPA entities (`Expense` / `Budget`).
3. **Database Save**: The repositories persist the entities.
4. **Response Returned**: The service maps the saved entities into clean response DTOs (`ExpenseResponse` / `BudgetResponse`) and returns them to the client.

---

## 📂 Project Structure

```
Expacker-SpringBoot/
│
├── backend/
│   ├── pom.xml                               # Maven project configuration
│   ├── mvnw.cmd                              # Maven Wrapper executable
│   └── src/
│       └── main/
│           ├── java/com/expacker/
│           │   ├── ExpackerApplication.java  # Bootstraps the application
│           │   │
│           │   ├── config/
│           │   │   ├── CorsConfig.java       # Allows frontend http://localhost:5173
│           │   │   └── OpenApiConfig.java    # Swagger metadata info
│           │   │
│           │   ├── controller/
│           │   │   ├── ExpenseController.java # REST endpoints under /api/expenses
│           │   │   └── BudgetController.java  # REST endpoints under /api/budget
│           │   │
│           │   ├── service/
│           │   │   ├── ExpenseService.java    # Expense business logic
│           │   │   └── BudgetService.java     # Budget calculation business logic
│           │   │
│           │   ├── repository/
│           │   │   ├── ExpenseRepository.java # Expense CRUD queries
│           │   │   └── BudgetRepository.java  # Budget CRUD queries
│           │   │
│           │   ├── entity/
│           │   │   ├── Expense.java          # JPA entity mapping to "expenses" table
│           │   │   └── Budget.java           # JPA entity mapping to "budgets" table
│           │   │
│           │   ├── dto/
│           │   │   ├── ExpenseRequest.java   # Input validation schema
│           │   │   ├── ExpenseResponse.java  # Output response schema
│           │   │   ├── BudgetRequest.java    # Input validation schema for budget
│           │   │   └── BudgetResponse.java   # Output response schema for budget
│           │   │
│           │   └── exception/
│           │       ├── ResourceNotFoundException.java # Thrown when ID doesn't exist
│           │       └── GlobalExceptionHandler.java    # Formats error responses
│           │
│           └── resources/
│               └── application.properties     # Database & App configurations
│
└── frontend/
    ├── package.json                          # Node dependencies and scripts
    ├── vite.config.js                        # Vite and Tailwind config
    └── src/
        ├── main.jsx                          # App entry point
        ├── index.css                         # Tailwind imports
        ├── App.jsx                           # Application router
        ├── api/
        │   └── client.js                     # Central Axios API client config
        ├── components/
        │   └── Layout.jsx                    # Nav Sidebar and Header layout
        └── pages/
            ├── Dashboard.jsx                 # Summary metrics, budget limit, and recent list
            ├── Expenses.jsx                  # Expense table, filters & deletes
            ├── AddExpense.jsx                # Record new expense form
            ├── EditExpense.jsx               # Modify expense form
            └── ExpenseDetails.jsx            # Detailed view of a single record
```

---

## 🗄 Database Design

The database contains two tables: `expenses` and `budgets`.

### 1. Schema Details (`expenses`)
- `id` (BIGINT, Primary Key, Auto-increment)
- `title` (VARCHAR(255), Not Null)
- `amount` (DECIMAL(10,2), Not Null)
- `category` (VARCHAR(100), Not Null) — *e.g., Food, Travel, Shopping, Bills, Entertainment, Other*
- `description` (VARCHAR(500), Nullable)
- `expense_date` (DATE, Not Null)
- `created_at` (TIMESTAMP, Auto-managed)
- `updated_at` (TIMESTAMP, Auto-managed)

### 2. Schema Details (`budgets`)
- `id` (BIGINT, Primary Key, Auto-increment)
- `monthly_limit` (DECIMAL(10,2), Not Null)
- `budget_month` (INT, Not Null) — *numerical month (1 - 12)*
- `budget_year` (INT, Not Null) — *numerical year (e.g. 2026)*
- `created_at` (TIMESTAMP, Auto-managed)
- `updated_at` (TIMESTAMP, Auto-managed)
- *Unique Constraint*: A compound unique constraint on `(budget_month, budget_year)` ensures that only one budget limit exists per calendar month.

---

## 📡 REST API Endpoints

### 💵 Expense APIs (`/api/expenses`)
| Method | Endpoint | Description | Status Code |
| :--- | :--- | :--- | :--- |
| **GET** | `/api/expenses` | Retrieve all expenses | `200 OK` |
| **GET** | `/api/expenses/{id}` | Retrieve a single expense by ID | `200 OK` / `404 Not Found` |
| **POST** | `/api/expenses` | Create a new expense | `201 Created` / `400 Bad Request` |
| **PUT** | `/api/expenses/{id}` | Update an existing expense by ID | `200 OK` / `404 Not Found` / `400 Bad Request` |
| **DELETE** | `/api/expenses/{id}` | Delete an expense by ID | `204 No Content` / `404 Not Found` |
| **GET** | `/api/expenses/category/{category}` | Get expenses by category name | `200 OK` |
| **GET** | `/api/expenses/date-range` | Get expenses within `startDate` & `endDate` | `200 OK` |

### 📊 Budget APIs (`/api/budget`)
| Method | Endpoint | Description | Status Code |
| :--- | :--- | :--- | :--- |
| **GET** | `/api/budget` | Get current month's budget status and calculation details | `200 OK` |
| **POST** | `/api/budget` | Set current month's budget limit | `201 Created` / `400 Bad Request` |
| **PUT** | `/api/budget` | Update current month's budget limit | `200 OK` / `404 Not Found` / `400 Bad Request` |

---

## 🚀 Setting Up & Running the Project

### 1. Database Setup
Ensure you have MySQL server running locally.
- Host: `localhost`
- Port: `3306`
- **Optional**: You don't need to manually create the database `expacker_db`; our Spring Boot connection string contains `createDatabaseIfNotExist=true` which will create it automatically upon startup!

### 2. Backend Setup
1. Open a terminal and navigate to the `backend` folder:
   ```cmd
   cd backend
   ```
2. Configure your MySQL password. Set the `DB_PASSWORD` environment variable in your terminal (or JVM argument):
   - **Command Prompt**:
     ```cmd
     set DB_PASSWORD=your_mysql_password
     ```
   - **PowerShell**:
     ```powershell
     $env:DB_PASSWORD="your_mysql_password"
     ```
3. Run the Spring Boot application:
   ```cmd
   .\mvnw.cmd spring-boot:run
   ```
   *The backend server will start running at `http://localhost:8080`.*
   *Swagger API docs will be accessible at: **`http://localhost:8080/swagger-ui/index.html`***

### 3. Frontend Setup
1. Open a new terminal and navigate to the `frontend` folder:
   ```cmd
   cd frontend
   ```
2. Install the node packages:
   ```cmd
   npm install
   ```
3. Launch the Vite local development server:
   ```cmd
   npm run dev
   ```
   *The React application will be active at: **`http://localhost:5173`***

---

## 💡 Java/Spring Boot Interview Quick Reference

Here are clean, easy-to-understand explanations for standard placement interview questions based on this architecture:

### 1. What is Spring Boot?
Spring Boot is an extension of the Spring Framework that simplifies the bootstrap and development of new Spring applications. It eliminates massive XML configurations and boilerplates by offering **Auto-Configuration**, **Starter Dependencies**, and an **Embedded Web Server** (Tomcat).

### 2. How does React communicate with Spring Boot?
React runs in the client browser and communicates with Spring Boot asynchronously using HTTP requests. It uses **Axios** to send requests (like GET, POST, PUT, DELETE) to the Spring Boot REST endpoints on port `8080`, and processes the JSON responses returned by the controller.

### 3. What is a REST API?
REST (Representational State Transfer) is an architectural style for designing networked applications. It utilizes stateless HTTP methods (GET, POST, PUT, DELETE) and standard HTTP status codes to perform CRUD operations on resources, typically exchanging payloads in JSON format.

### 4. What is a Controller?
In Spring Boot, a controller (annotated with `@RestController`) acts as the entry point for API requests. It maps incoming HTTP request URLs and methods to specific handler methods, validates inputs, and sends back HTTP responses.

### 5. Why do we have a Service layer?
The Service layer (annotated with `@Service`) houses the business logic. Keeping it separate from the controller ensures **separation of concerns**. It manages transactions, handles data validations, calls repositories, and maps entities to DTOs. This keeps the Controller clean and thin.

### 6. What is a Repository?
A repository (annotated with `@Repository` and extending `JpaRepository`) is an interface that abstraction-shields the database access logic. Spring Data JPA generates the database query implementations dynamically based on standard method naming patterns (e.g. `findByCategory`).

### 7. What is JPA?
JPA (Jakarta Persistence API) is a standard specification in Java that defines how to map Java objects (entities) to relational database tables (ORM). It defines the annotations (like `@Entity`, `@Id`) and interface APIs, but does not contain the implementation itself.

### 8. What is Hibernate?
Hibernate is the concrete provider or **implementation** of the JPA specification. It translates JPA entity mappings and queries into raw SQL commands (select, insert, update) behind the scenes, mapping JDBC results back into Java objects.

### 9. What is a DTO?
A DTO (Data Transfer Object) is a plain Java class used to carry data between layers (like from client to controller, or service to client) without exposing the underlying database structure.

### 10. Why use DTOs instead of exposing the Entity directly?
- **Security**: Prevents clients from viewing internal database fields (like passwords, roles, or internal IDs).
- **Separation of Concerns**: Decouples the API contract from the database schema, allowing database fields to change without breaking client-side integrations.
- **Validation**: Allows customized validation constraints specifically for creation vs update operations.

### 11. How does MySQL connect to Spring Boot?
Spring Boot connects to MySQL using the **MySQL JDBC Driver** (specified in dependencies) and details in `application.properties` (JDBC URL, username, and password). Under the hood, Spring Boot configures a connection pool (HikariCP) to manage database connections efficiently.

### 12. How does CRUD work?
CRUD stands for **Create, Read, Update, and Delete**:
- **Create**: React sends `POST /api/expenses` with JSON -> `repository.save()` inserts a new row.
- **Read**: React sends `GET /api/expenses` -> `repository.findAll()` returns database records.
- **Update**: React sends `PUT /api/expenses/{id}` -> `repository.save()` updates fields on an existing row.
- **Delete**: React sends `DELETE /api/expenses/{id}` -> `repository.deleteById()` deletes the row.

### 13. What is @Entity?
`@Entity` is a JPA annotation placed on a class to tell the persistence context that this class represents a table in the database. Each instance of this class corresponds to a row in that table.

### 14. What is @Id?
`@Id` is a JPA annotation placed on a field inside an entity to declare it as the primary key of the corresponding database table.

### 15. What is @GeneratedValue?
`@GeneratedValue` specifies the strategy to generate primary keys. `GenerationType.IDENTITY` tells the database to automatically increment the ID column (using MySQL's `AUTO_INCREMENT` feature).

### 16. How does validation work?
By adding the Spring Boot validation starter, we use annotations like `@NotBlank`, `@NotNull`, and `@Positive` in request DTOs. By writing `@Valid` on the controller's request body, Spring Boot automatically validates the incoming JSON. If validation fails, it raises an exception caught by our handler.

### 17. How does exception handling work?
Spring Boot uses `@RestControllerAdvice` (in `GlobalExceptionHandler`) to intercept exceptions thrown during API execution. It listens for exceptions like `ResourceNotFoundException`, `MethodArgumentNotValidException`, or `IllegalArgumentException` and translates them into clean JSON error objects with appropriate HTTP status codes.

### 18. What is dependency injection?
Dependency Injection (DI) is a core design pattern in Spring where the control of object creation is delegated to the Spring container (Inversion of Control). Instead of manually instantiating classes using `new Service()`, Spring automatically instantiates and provides dependencies (like injecting the repository bean into the service) using `@RequiredArgsConstructor` constructor injection.

### 19. How does CORS work?
CORS (Cross-Origin Resource Sharing) is a security mechanism enforced by browsers that restricts web pages from requesting resources from a different domain/port. We configure it in `CorsConfig` to explicitly tell the backend server to accept requests from our React origin `http://localhost:5173`.

### 20. How does Axios communicate with the backend?
Axios is a lightweight HTTP library. We configure a central client pointing to `http://localhost:8080/api`. When react calls `client.get('/expenses')`, Axios triggers an XMLHttp/fetch request, parses the JSON response into a JavaScript object, and handles errors using promises (`try-catch`).

---

## 🛠 Troubleshooting

- **Database Connection Fails**: Make sure your MySQL server is running and the password provided in the environment variable `DB_PASSWORD` matches your root MySQL password.
- **CORS Errors**: Check that the React app port is `5173` and backend CORS origin is configured correctly.
- **Port 8080 in use**: If another process is using port `8080`, edit `server.port=8081` in `application.properties` and change the baseURL in `frontend/src/api/client.js` to match.
