# Shop Secure

A Spring Boot product API backed by an in-memory H2 database.

## Task 1 default security

Before adding `SecurityConfig`, I started the app with `--debug`. With the OAuth2 Resource Server starter on the classpath, Spring Boot 4.1.1 skipped `UserDetailsServiceAutoConfiguration` because `OpaqueTokenIntrospector` was present and no default username or password property was set.

For the second run I passed `--spring.security.user.name=user` alongside `--debug`. The report then showed `UserDetailsServiceAutoConfiguration matched`. It created the default in-memory user and generated the password. `ServletWebSecurityAutoConfiguration` supplied the default filter chain, so the same catalogue request returned `401` anonymously and `200` with HTTP Basic credentials.

The password below came from a local run that has ended. Spring Boot generates a new value on each run of that configuration.

```text
Using generated security password: 0ee845ed-254e-41e2-9f8f-4be102b9da11

$ curl -i http://localhost:8080/api/products
HTTP/1.1 401
Set-Cookie: JSESSIONID=<redacted>; Path=/; HttpOnly
WWW-Authenticate: Basic realm="Realm", charset="UTF-8"
X-Content-Type-Options: nosniff
X-XSS-Protection: 0
Cache-Control: no-cache, no-store, max-age=0, must-revalidate
Pragma: no-cache
Expires: 0
X-Frame-Options: DENY
Content-Length: 0
Date: Sun, 29 Nov 2026 07:17:15 GMT


$ curl -i -u user:0ee845ed-254e-41e2-9f8f-4be102b9da11 http://localhost:8080/api/products
HTTP/1.1 200
X-Content-Type-Options: nosniff
X-XSS-Protection: 0
Cache-Control: no-cache, no-store, max-age=0, must-revalidate
Pragma: no-cache
Expires: 0
X-Frame-Options: DENY
Content-Type: application/json
Content-Length: 171
Date: Sun, 29 Nov 2026 07:17:16 GMT

[{"name":"USB-C cable","price":7.90,"stock":25,"id":1},{"name":"Laptop stand","price":29.90,"stock":12,"id":2},{"name":"Wireless keyboard","price":39.90,"stock":8,"id":3}]
```

## Run the API

```sh
./mvnw spring-boot:run
```

Catalogue reads are public. Product creation requires authentication, and product deletion requires the `ADMIN` role. The HTTP Basic examples in Tasks 1–3 show those milestones. Use the JWT login described under Task 4 when running the current version.

## Task 2 database-backed accounts

The in-memory users from Task 1 have been replaced with H2 accounts. Spring Security loads authorities through `JpaUserDetailsService` and stores passwords using a delegating encoder with bcrypt.

`POST /api/register` accepts a lowercase username and a password of 12 to 72 characters with uppercase, lowercase, and numeric characters. It creates a `CUSTOMER` account and returns only the username. Validation failures return `400` with field errors. An existing username returns `409`. Use `GET /api/me` after signing in to check the account and its roles.

The seed users are created individually when missing. Set `SHOP_SEED_ADMIN_PASSWORD` and `SHOP_SEED_CUSTOMER_PASSWORD` before starting the app. The seeded admin has both `ADMIN` and `CUSTOMER`.

## Task 3 order ownership and method security

Use a Bearer token with the order endpoints.

| Endpoint | Access |
| --- | --- |
| `POST /api/orders` | Create an order with a JSON body such as `{"productId":2,"quantity":1}`. The authenticated user becomes the owner. |
| `GET /api/orders` | View your own history. An admin can use `?customer=alice` to view a customer's history. |
| `GET /api/orders/{id}` | View an order as its owner or an admin. |
| `POST /api/orders/{id}/ship` | Ship an order as an admin. |

Method-level rules enforce order access, and the role hierarchy gives admins customer permissions.

## Task 4 JWT login

Before starting the app, set `JWT_SECRET` to a random value of at least 32 characters. In a shell with OpenSSL, use `export JWT_SECRET=$(openssl rand -base64 48)`.

Send `{"username":"alice","password":"<configured password>"}` as JSON to `POST /api/auth/login`. It returns a signed Bearer token that expires in 900 seconds. Send it as `Authorization: Bearer <token>` to protected endpoints, including `GET /api/orders` and `GET /api/me`. The app uses no session cookie. Wrong credentials and invalid or expired tokens return `401` with a problem JSON response.

Run `./mvnw -q verify` to check registration, order security, and login through token expiry. See [security-session.md](security-session.md) for the acceptance evidence.

## Task 5 API hardening and reviews

Use [.env.example](.env.example) as the list of environment variables to export before starting the app. Use a cryptographically random `JWT_SECRET` and distinct seed passwords. Spring reads these values from the environment.

The API permits CORS from `http://localhost:5173`. Responses include frame protection, a content security policy, `nosniff`, and a referrer policy. HTTPS responses also include HSTS. Each request receives an `X-Request-Id` that correlates with login and authorization events in the `SECURITY` log.

Create a review with an authenticated `POST /api/reviews` and a JSON body containing `productId`, `stars`, and `text`. Read reviews publicly from `GET /api/products/{id}/reviews` or `GET /products/{id}/reviews.html`. The HTML view renders the stored review as text.

See the [CSRF strategy](docs/csrf.md) and the [verification transcript](security-session.md).
