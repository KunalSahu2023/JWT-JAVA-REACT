# JWT-JAVA-REACT

Full-stack authentication demo: **Spring Boot 4 + Spring Security + JWT** backend and **React (Vite)** frontend.

| Folder | What |
|---|---|
| `backend-JWT/` | REST API: register, login, JWT access token, refresh-token rotation (httpOnly cookie), USER/ADMIN roles |
| `frontend-JWT/` | React app: login/register pages, protected routes, automatic token refresh |

## Run the backend
    cd backend-JWT
    ./mvnw spring-boot:run        # http://localhost:8080

## Run the frontend
    cd frontend-JWT
    npm install
    npm run dev                   # http://localhost:5173