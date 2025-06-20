# URL Shortener Service Documentation

## 1. Overview
Spring Boot-based URL shortening service with authentication, analytics, and security features.

**Features**:
- URL shortening/redirection
- User authentication (JWT)
- Click analytics
- Rate limiting
- URL safety checks for malicious links and adult content
- Password reset via email

**Technology Stack**:
- Java 21, Spring Boot 3.5
- MySQL/PostgreSQL databases
- JWT authentication
- Thymeleaf email templates
- Bucket4j rate limiting
- Caffeine caching

### Architecture Diagram
```mermaid
graph TD
    A[Client] -->|POST /shorten| B(UrlMappingController)
    A -->|"GET /{shortUrl}"| C(RedirectController)
    A -->|Authentication| D(AuthController)
    
    B --> E[UrlMappingService]
    C --> E
    D --> F[UserService]
    
    E --> G[Database]
    F --> G
    
    subgraph Security
        H[RateLimitingFilter]
        I[BlocklistService]
        J[UrlSafetyService]
    end
    
    B --> Security
    C --> Security
```

## 2. Core Functionality

### URL Shortening
```java
@PostMapping("/shorten")
@PreAuthorize("hasRole('USER')")
public ResponseEntity<UrlMappingDTO> createShortUrl(
        @RequestBody Map<String, String> request,
        Principal principal) {
    String originalUrl = request.get("originalUrl");
    User user = userService.findByUsername(principal.getName());
    return ResponseEntity.ok(urlMappingService.createShortUrl(originalUrl, user));
}
```

### Redirection
```java
@GetMapping("/{shortUrl}")
public ResponseEntity<Void> redirect(@PathVariable String shortUrl) {
    UrlMapping urlMapping = urlMappingService.getOriginalUrl(shortUrl);
    HttpHeaders headers = new HttpHeaders();
    headers.add("Location", urlMapping.getOriginalUrl());
    return ResponseEntity.status(302).headers(headers).build();
}
```

## 3. Security Implementation

### JWT Authentication Flow
```mermaid
sequenceDiagram
    participant Client
    participant AuthController
    participant UserService
    
    Client->>AuthController: Login (username/password)
    AuthController->>UserService: authenticateUser()
    UserService-->>AuthController: JWT tokens
    AuthController->>Client: Access token (body), Refresh token (cookie)
```

### Security Features:
- Rate limiting (10 req/sec per IP)
- JWT access/refresh tokens
- Password reset with email verification
- Google Safe Browsing API integration
- Cloudflare family shield DNS integration
- CORS protection

## 4. Infrastructure & Configuration

### Key Configuration (application.properties)
```properties
spring.datasource.url=${DATABASE_URL}
jwt.secret=${JWT_SECRET}
google.safebrowsing.api.key=${GOOGLE_SAFEBROWSING_API_KEY}
cors.allowed.origins=${FRONTEND_URL}
```

### Caching Strategy
- Caffeine cache for frequently accessed URLs
- Cache expiration: 1 hour
- Maximum size: 10,000 entries

## 5. Testing Strategy

### Testing Approach
| Test Type       | Tools          | Coverage       |
|-----------------|----------------|----------------|
| Unit Tests      | JUnit, Mockito | Service layer  |
| Integration     | Testcontainers | API endpoints  |
| Security        | OWASP ZAP      | Vulnerability  |
| Performance     | JMeter         | 100 RPS        |

**Test Structure**:
```
src/test/java
├── UrlShortnerSbApplicationTests.java
├── filter
│   └── RateLimitingFilterTest.java
└── resources
    └── application-test.properties
```

## 6. API Reference

### Endpoints
| Method | Path                             | Description                | Auth Required |
|--------|---------------------------       |----------------------------|---------------|
| POST   | /api/urls/shorten                | Create short URL           | Yes           |
| GET    | /{shortUrl}                      | Redirect to original URL   | No            |
| POST   | /api/auth/public/login           | User login                 | No            |
| POST   | /api/auth/public/register        | User registration          | No            |
| POST   | /api/auth/public/forgot-password | Initiate password reset    | No            |
| POST   | /api/auth/public/reset-password  | Complete password reset    | No            |

## 7. Deployment

### Docker Setup
```dockerfile
FROM openjdk:21-jdk-slim
COPY target/*.jar app.jar
ENTRYPOINT ["java","-jar","/app.jar"]
```

### Production Environment
- **Database**: PostgreSQL on Heroku and docker
- **Hosting**: Heroku Dyno
- **CI/CD**: GitHub Actions
- **Monitoring**: Spring Boot Actuator
