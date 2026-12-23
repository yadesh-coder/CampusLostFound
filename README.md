# Campus Lost & Found — Full-Stack Web Application

Full-stack web application built with **React (Vite)**, **Spring Boot 3.3 (Java 21)**, and **Oracle Database 11g XE**.

## Project Structure

- `frontend/` — React + Vite + React Router + Axios (dev port `5173`)
- `backend/` — Spring Boot + Maven + Spring Data JPA + Oracle JDBC (port `8081`, avoiding Oracle XE on `8080`)
- `database/` — Oracle 11g XE SQL scripts (added in Milestone 3)
- `docs/` — Architecture, ER diagram, and API documentation

## Quick Start (Current Milestone 2 Scaffold)

### Backend
```powershell
cd backend
mvn spring-boot:run
```
Health check: `http://localhost:8081/api/health` (live Oracle connection will be configured in Milestone 3).

### Frontend
```powershell
cd frontend
npm.cmd install
npm.cmd run dev
```
App URL: `http://localhost:5173`
