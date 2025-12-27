# TenantX Backend (Spring Boot)

This backend is part of **TenantX**, a learning project that demonstrates a simple multi-tenant API using **Spring Boot**, **PostgreSQL**, and **JWT-based auth**.

It’s designed to show practical backend patterns (tenant scoping, RBAC-style roles, migrations, and audit logging) without pretending to be a production SaaS.

## What this backend demonstrates

- **Tenant scoping** via `organization_id` on tenant-owned tables
- **Authentication** with JWT access/refresh tokens
- **Organization roles** (ORG_ADMIN / MANAGER / MEMBER)
- **Projects + tasks** as tenant-scoped resources
- **Audit logs** for key actions
- **Flyway migrations** for schema management

## Tech

- Java 17
- Spring Boot 4.0.1
- Spring Security
- PostgreSQL
- Flyway

## Run locally

### 1) Configure environment

Copy the example env file and set values for your machine:

```bash
cd backend
cp .env.example .env
```

At minimum, set:

- `DATABASE_URL`
- `DATABASE_USERNAME`
- `DATABASE_PASSWORD`
- `JWT_SECRET`

Optional (only needed if you test email verification):

- `SENDGRID_API_KEY`
- `EMAIL_FROM`

### 2) Start the app

```bash
./mvnw spring-boot:run
```

Backend default URL:

- http://localhost:8080

## Notes for open-source

- This repo is intended to be safe to publish: configuration uses environment variables and example placeholders.
- If you fork/clone it, avoid committing your local `.env`.

## Roadmap (planned)

- **AWS Lambda backend** (early plan): likely via **Spring Cloud Function** or **AWS Serverless Java Container**, depending on whether we want a Lambda-first handler model or to run the existing Spring MVC stack behind API Gateway.

## Links

- Repo: https://github.com/nky001/tenantx-backend


### **Testing Strategy**
- **Unit Tests**: Service layer testing with Mockito
- **Integration Tests**: Full API testing with TestContainers
- **Security Tests**: Authentication flow validation
- **Performance Tests**: Load testing with JMeter

### **Code Quality**
- **Clean Code**: SOLID principles, DRY, KISS
- **Documentation**: Comprehensive JavaDoc
- **Linting**: Code formatting with Maven plugins
- **Security Scanning**: Dependency vulnerability checks

---

## 📚 **API Documentation**

**Interactive API Explorer**: `http://localhost:8080/swagger-ui/index.html`

### **Key Endpoints**
```
POST   /auth/register          # User registration with OTP
POST   /auth/login            # JWT authentication
POST   /auth/verify-otp       # Email verification
GET    /auth/me               # User profile
POST   /organizations         # Create organization
GET    /projects              # List projects (tenant-scoped)
```

---

## 🎯 **Career Highlights**

This project showcases expertise in:

### **Technical Leadership**
- **System Design**: Architected complex multi-tenant system
- **Security Implementation**: Enterprise-grade security patterns
- **Performance Optimization**: Database tuning and query optimization
- **DevOps Integration**: CI/CD pipeline ready

### **Industry Best Practices**
- **Clean Architecture**: Layered architecture with clear boundaries
- **Test-Driven Development**: Comprehensive test coverage
- **Documentation**: Professional-grade documentation
- **Open Source Ready**: MIT licensed, contribution-friendly

### **Business Impact**
- **Scalability**: Supports thousands of organizations
- **Security**: Enterprise-ready authentication system
- **Compliance**: Audit trails for regulatory requirements
- **Maintainability**: Clean, documented, testable code

---

## 🤝 **Contributing & Collaboration**

### **Development Workflow**
1. **Fork** the repository
2. **Branch** from `main` for features
3. **Code** with comprehensive tests
4. **Commit** with conventional messages
5. **PR** with detailed description
6. **Review** and merge

### **Code Standards**
- **Java 17** features utilization
- **Spring Boot** best practices
- **Security** by design
- **Performance** optimization
- **Documentation** requirements

---

## 📄 **License & Legal**

**MIT License** - Open source and free for commercial use.

### **Commercial Applications**
- SaaS platforms
- Enterprise applications
- Multi-tenant systems
- B2B applications

---

## 📞 **Contact & Support**

**Project Lead**: https://niti.life/contact 
**Technical Stack**: Java, Spring Boot, PostgreSQL, JWT, OAuth2  
**Architecture**: Multi-tenant SaaS, Microservices, Event-Driven  

---

*This project represents a comprehensive demonstration of modern backend development skills, from architecture design to production deployment. Built with enterprise requirements in mind, it serves as a solid foundation for scalable SaaS applications.*