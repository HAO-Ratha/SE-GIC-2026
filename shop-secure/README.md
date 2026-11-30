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

## Task 4 test JWT authentication

### 1. Start the API

If the server is already running, use its port and configured seed password in the next step. For a fresh local run, open PowerShell in `shop-secure` with JDK 21. Generate a signing key and use local test passwords before starting Maven.

```powershell
# Set this to the path of your installed JDK 21.
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-21.0.8'
$key = New-Object byte[] 48
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
try { $rng.GetBytes($key) } finally { $rng.Dispose() }
$env:JWT_SECRET = [Convert]::ToBase64String($key)
$env:SHOP_SEED_ADMIN_PASSWORD = 'Admin-demo-123'
$env:SHOP_SEED_CUSTOMER_PASSWORD = 'Alice-demo-123'
.\mvnw.cmd spring-boot:run
```

### 2. Sign in and save the token

Open a second PowerShell terminal. Use port `8080` for the default server or change it to your running port, such as `8081`. For the fresh local run above, enter `Alice-demo-123` when prompted.

```powershell
$base = 'http://localhost:8080'
$password = Read-Host 'Password for alice' -AsSecureString
$body = @{
    username = 'alice'
    password = [System.Net.NetworkCredential]::new('', $password).Password
} | ConvertTo-Json -Compress
$login = Invoke-RestMethod -Method Post -Uri "$base/api/auth/login" `
    -ContentType 'application/json' -Body $body
$token = $login.token
$login | Select-Object tokenType, expiresIn
```

Expect HTTP `200`, `tokenType` of `Bearer`, and `expiresIn` of `900` seconds. A server restart with a new signing key requires a fresh login.

### 3. Call protected endpoints

```powershell
curl.exe -i -H "Authorization: Bearer $token" "$base/api/orders"
curl.exe -i -H "Authorization: Bearer $token" "$base/api/me"
```

Both return `200`. A fresh database gives Alice an empty order list. The account endpoint returns `{"name":"alice","roles":["ROLE_CUSTOMER"]}`. The API authenticates each request with the token and sends no `Set-Cookie` header.

### 4. Inspect the JWT locally

```powershell
function Read-JwtSegment([string] $segment) {
    $base64 = $segment.Replace('-', '+').Replace('_', '/')
    $length = [int]([Math]::Ceiling($base64.Length / 4.0) * 4)
    [Text.Encoding]::UTF8.GetString(
        [Convert]::FromBase64String($base64.PadRight($length, '='))
    ) | ConvertFrom-Json
}

$parts = $token.Split('.')
Read-JwtSegment $parts[0]
Read-JwtSegment $parts[1]
```

Expect `alg=HS256` in the header and `iss=shop-api`, `sub=alice`, `roles`, `iat`, `exp`, and `jti` in the payload. The payload is Base64URL-encoded and readable. The server verifies the signature when it accepts the token.

### 5. Check rejection and expiry

```powershell
curl.exe -i "$base/api/orders"
curl.exe -i -H 'Authorization: Bearer not.a.jwt' "$base/api/orders"
@{ username = 'alice'; password = 'wrong-password' } | ConvertTo-Json -Compress |
    curl.exe -i -H 'Content-Type: application/json' --data-binary '@-' "$base/api/auth/login"
```

| Request | Expected result |
| --- | --- |
| Orders without a token | `401` with a `Bearer` challenge and `Authentication required`. |
| Orders with a malformed token | `401` with `Bearer error="invalid_token"` and `Token expired or invalid`. |
| Login with a wrong password | `401` with `Bad credentials`. |

All three return `application/problem+json`. To check expiry immediately, run the integration test from `shop-secure` in a separate terminal with `JAVA_HOME` set as shown in step 1.

```powershell
.\mvnw.cmd -q '-Dit.test=AuthFlowIT' test-compile failsafe:integration-test failsafe:verify
```

`AuthFlowIT` runs on a separate port and checks login, protected access, and rejection of a correctly signed test token whose expiry is in the past. This command skips repackaging, so you can use it while the server is running. See [security-session.md](security-session.md) for the recorded responses.

## Task 5 API hardening and reviews

Use [.env.example](.env.example) as the list of environment variables to export before starting the app. Use a cryptographically random `JWT_SECRET` and distinct seed passwords. Spring reads these values from the environment.

The API permits CORS from `http://localhost:5173`. Responses include frame protection, a content security policy, `nosniff`, and a referrer policy. HTTPS responses also include HSTS. Each request receives an `X-Request-Id` that correlates with login and authorization events in the `SECURITY` log.

Create a review with an authenticated `POST /api/reviews` and a JSON body containing `productId`, `stars`, and `text`. Read reviews publicly from `GET /api/products/{id}/reviews` or `GET /products/{id}/reviews.html`. The HTML view renders the stored review as text.

See the [CSRF strategy](docs/csrf.md) and the [verification transcript](security-session.md).

## Challenge refresh sessions and security auditing

`POST /api/auth/login` returns a 15-minute access JWT and an opaque refresh token valid for seven days. Use the access JWT in the `Authorization` header and submit the refresh token only to the refresh or logout endpoint.

| Endpoint | Result |
| --- | --- |
| `POST /api/auth/refresh` with `{"refreshToken":"<current token>"}` | Returns a new access JWT and refresh token. Replace the saved refresh token with the new one. Reusing a rotated token revokes its whole session and returns `401`. |
| `POST /api/auth/logout` with `{"refreshToken":"<current token>"}` | Revokes that session's refresh tokens and returns `204`. Access JWTs already issued are usable until expiry. |
| `GET /api/admin/audit?username=alice` | Returns matching audit events, newest first. An admin can omit the filter to see all events. |
| `PUT /api/admin/accounts/alice/roles` with `{"roles":["CUSTOMER"]}` | An admin replaces the account's roles and receives `204`. A changed role is recorded, and subsequent tokens use the new roles. |

Login allows five attempts per minute per client IP and per username. The next attempt returns `429` and `Retry-After`. Five consecutive bad passwords lock the account for 15 minutes. A locked account still receives the generic `401`, and a successful login clears the failure counter. The in-memory rate limiter applies to a single application instance and uses the servlet's remote address.

Run `./mvnw -q verify` for the full suite, including `AuthLifecycleIT`. See the [OWASP checklist](docs/owasp-checklist.md) for the controls and remaining release gaps.
