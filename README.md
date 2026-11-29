
# TinyLink – URL Shortener

TinyLink is a full-stack URL shortener application built using
Java Spring Boot and React. It allows users to create short URLs,
manage links, and track URL analytics.

## Features

- User registration and login
- JWT-based authentication
- Google and GitHub OAuth2 login
- Guest URL shortening
- Custom short URL aliases
- URL expiration
- URL redirection
- URL analytics and click tracking
- Redis caching
- Redis-based rate limiting
- MySQL database integration
- Dashboard to manage shortened URLs

## Technology Stack

### Backend
- Java
- Spring Boot
- Spring Security
- Spring Data JPA / Hibernate
- Spring OAuth2 Client
- JWT
- MySQL
- Redis
- Maven

### Frontend
- React
- Vite
- JavaScript
- Tailwind CSS
- Axios
- Recharts
- Lucide React

## Project Structure

```text
TinyLink/
├── backend/
└── frontend/
```

## Local Setup

### Backend

1. Navigate to the backend folder.
2. Configure MySQL and Redis.
3. Configure required environment variables.
4. Run the Spring Boot application.

### Frontend

1. Navigate to the frontend folder.
2. Install dependencies:

   npm install

3. Start the development server:

   npm run dev

## Environment Variables

Configure the following values before running the application:

- DB_USERNAME
- DB_PASSWORD
- GOOGLE_CLIENT_ID
- GOOGLE_CLIENT_SECRET
- GITHUB_CLIENT_ID
- GITHUB_CLIENT_SECRET
- TINYLINK_JWT_SECRET
- FRONTEND_URL
- VITE_API_BASE_URL
- VITE_BACKEND_BASE_URL

Never commit actual credentials or secret values.

## Testing

A PowerShell script named `test-rate-limit.ps1`
is provided to test the URL shortening rate limit.

## Future Deployment

Deployment configuration and live application URL
will be added here.

## Author

Your Name
