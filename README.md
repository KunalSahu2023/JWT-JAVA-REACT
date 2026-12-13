# JWT-JAVA-REACT

Full-stack authentication demo: **Spring Boot 4 + Spring Security + JWT** backend and **React (Vite)** frontend.

| Folder | What |
|---|---|
| `backend-JWT/` | REST API: register, login, JWT access token, refresh-token rotation (httpOnly cookie), USER/ADMIN roles |
| `frontend-JWT/` | React app: login/register pages, protected routes, automatic token refresh |

## Documentation

| Document | What it covers |
|---|---|
| [Architecture sheet](docs/architecture.html) | Layers from browser to database, gateways, Spring Security filter chain, request flows (login, refresh, reuse detection, logout), token model, error ownership, threats, tests and production gaps |

GitHub shows `.html` files as source code. To read the sheet, clone the repo and open `docs/architecture.html` in a browser (macOS: `open docs/architecture.html`).

## Run the backend
    cd backend-JWT
    ./mvnw spring-boot:run        # http://localhost:8080

## Run the frontend
    cd frontend-JWT
    npm install
    npm run dev                   # http://localhost:5173