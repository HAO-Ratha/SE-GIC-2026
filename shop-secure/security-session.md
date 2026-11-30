# Security session

## Task 1 explicit filter chain

These responses were captured from a fresh local run with the three seeded H2 products.

```text
$ curl -i http://localhost:8080/api/products
HTTP/1.1 200
X-Content-Type-Options: nosniff
X-XSS-Protection: 0
Cache-Control: no-cache, no-store, max-age=0, must-revalidate
Pragma: no-cache
Expires: 0
X-Frame-Options: DENY
Content-Type: application/json
Content-Length: 171
Date: Sun, 29 Nov 2026 07:19:08 GMT

[{"name":"USB-C cable","price":7.90,"stock":25,"id":1},{"name":"Laptop stand","price":29.90,"stock":12,"id":2},{"name":"Wireless keyboard","price":39.90,"stock":8,"id":3}]

$ curl -i -X POST http://localhost:8080/api/products -H 'Content-Type: application/json' -d '{"name":"Mouse","price":19.9,"stock":5}'
HTTP/1.1 401
WWW-Authenticate: Basic realm="Realm"
X-Content-Type-Options: nosniff
X-XSS-Protection: 0
Cache-Control: no-cache, no-store, max-age=0, must-revalidate
Pragma: no-cache
Expires: 0
X-Frame-Options: DENY
Content-Type: application/problem+json
Content-Length: 99
Date: Sun, 29 Nov 2026 07:19:08 GMT

{"detail":"Authentication required","instance":"/api/products","status":401,"title":"Unauthorized"}

$ curl -i -u alice:alice -X DELETE http://localhost:8080/api/products/1
HTTP/1.1 403
X-Content-Type-Options: nosniff
X-XSS-Protection: 0
Cache-Control: no-cache, no-store, max-age=0, must-revalidate
Pragma: no-cache
Expires: 0
X-Frame-Options: DENY
Content-Type: application/problem+json
Content-Length: 88
Date: Sun, 29 Nov 2026 07:19:08 GMT

{"detail":"Access denied","instance":"/api/products/1","status":403,"title":"Forbidden"}

$ curl -i -u admin:admin -X DELETE http://localhost:8080/api/products/1
HTTP/1.1 204
X-Content-Type-Options: nosniff
X-XSS-Protection: 0
Cache-Control: no-cache, no-store, max-age=0, must-revalidate
Pragma: no-cache
Expires: 0
X-Frame-Options: DENY
Date: Sun, 29 Nov 2026 07:19:08 GMT

```

## Task 2 registration and database-backed authentication

The responses below are from a fresh local run. Only relevant response headers are shown.

```text
$ curl -i http://localhost:52180/api/register -H 'Content-Type: application/json' -d '{"username":"bob","password":"short"}'
HTTP/1.1 400
Content-Type: application/problem+json

{"detail":"Validation failed","instance":"/api/register","status":400,"title":"Bad Request","errors":[{"field":"password","message":"must contain an upper-case letter, a lower-case letter and a digit"},{"field":"password","message":"size must be between 12 and 72"}]}

$ curl -i http://localhost:52180/api/register -H 'Content-Type: application/json' -d '{"username":"bob","password":"Correct-Horse-9"}'
HTTP/1.1 201
Content-Type: application/json

{"username":"bob"}

$ curl -i http://localhost:52180/api/register -H 'Content-Type: application/json' -d '{"username":"bob","password":"Correct-Horse-9"}'
HTTP/1.1 409
Content-Type: application/problem+json

{"detail":"Username is already taken: bob","instance":"/api/register","status":409,"title":"Conflict"}

$ curl -i -u bob:Correct-Horse-9 http://localhost:52180/api/me
HTTP/1.1 200
Content-Type: application/json

{"name":"bob","roles":["ROLE_CUSTOMER"]}
```

RegistrationTest queried the H2 users table through UserAccountRepository and verified that bcrypt matches the demo password. The hash suffix is redacted.

```text
USERNAME  PASSWORD_HASH             ENABLED
bob       {bcrypt}$2a$10$[redacted]  TRUE
```

## Task 3 order ownership and method security

These responses are from a fresh local run with demo seed passwords supplied through the environment. Bob was registered with the Task 2 command before the order checks.

```text
$ curl -i -u alice:Alice-pass-123 http://localhost:58433/api/orders -H 'Content-Type: application/json' -d '{"productId":2,"quantity":1}'
HTTP/1.1 201
Location: /api/orders/1
Content-Type: application/json

{"customer":"alice","productId":2,"quantity":1,"id":1,"status":"NEW"}

$ curl -i -u bob:Correct-Horse-9 http://localhost:58433/api/orders/1
HTTP/1.1 403
Content-Type: application/problem+json

{"detail":"Access denied","instance":"/api/orders/1","status":403,"title":"Forbidden"}

$ curl -i -u admin:Admin-pass-123 http://localhost:58433/api/orders/1
HTTP/1.1 200
Content-Type: application/json

{"customer":"alice","productId":2,"quantity":1,"id":1,"status":"NEW"}

$ curl -i -u admin:Admin-pass-123 -X POST http://localhost:58433/api/orders/1/ship
HTTP/1.1 204

$ curl -i -u alice:Alice-pass-123 http://localhost:58433/api/orders/1
HTTP/1.1 200
Content-Type: application/json

{"customer":"alice","productId":2,"quantity":1,"id":1,"status":"SHIPPED"}
```

Maven verification passed all five OrderServiceSecurityTest cases and all three OrderControllerSecurityTest cases.

## Task 4 JWT login and stateless authorization

The token signature is omitted. The header and payload were decoded locally from the successful response. JWT claims are Base64URL-encoded, so clients can read them. The HS256 signature protects their integrity, and the claims contain no credentials.

```text
POST http://localhost:56032/api/auth/login
HTTP/1.1 200
X-Content-Type-Options: nosniff
X-Frame-Options: DENY
Content-Type: application/json

{"token":"<redacted>","tokenType":"Bearer","expiresIn":900}

Decoded header
{"alg":"HS256"}
Decoded payload
{"iss":"shop-api","sub":"alice","exp":1795968073,"iat":1795967173,"jti":"f507c66d-0af3-49b8-b6b0-48f8b463e08c","roles":["ROLE_CUSTOMER"]}

GET /api/orders with the issued token
HTTP/1.1 200
X-Content-Type-Options: nosniff
X-Frame-Options: DENY
Content-Type: application/json

[]

GET /api/orders with a malformed Bearer token
HTTP/1.1 401
WWW-Authenticate: Bearer error="invalid_token"
X-Content-Type-Options: nosniff
X-Frame-Options: DENY
Content-Type: application/problem+json

{"detail":"Token expired or invalid","instance":"/api/orders","status":401,"title":"Unauthorized"}

POST /api/auth/login with an incorrect password
HTTP/1.1 401
X-Content-Type-Options: nosniff
X-Frame-Options: DENY
Content-Type: application/problem+json

{"detail":"Bad credentials","instance":"/api/auth/login","status":401,"title":"Unauthorized"}

GET /api/orders with HTTP Basic
HTTP/1.1 401
WWW-Authenticate: Bearer
X-Content-Type-Options: nosniff
X-Frame-Options: DENY
Content-Type: application/problem+json

{"detail":"Authentication required","instance":"/api/orders","status":401,"title":"Unauthorized"}
```

AuthFlowIT also signed a test token with an expired timestamp and verified HTTP 401, the Bearer invalid_token challenge, and the problem detail Token expired or invalid. The successful login and order responses had no Set-Cookie header.

## Task 5 API hardening and safe review rendering

The HTTPS requests below used a local self-signed certificate. Only relevant headers are shown.

```text
OPTIONS /api/orders from http://localhost:5173
HTTP/1.1 200
Access-Control-Allow-Origin: http://localhost:5173
Access-Control-Allow-Methods: GET,POST,PUT,DELETE
Access-Control-Allow-Headers: authorization, content-type
Access-Control-Expose-Headers: Location
Access-Control-Max-Age: 3600
X-Content-Type-Options: nosniff
Strict-Transport-Security: max-age=31536000 ; includeSubDomains
X-Frame-Options: DENY
Content-Security-Policy: default-src 'self'; frame-ancestors 'none'; object-src 'none'
Referrer-Policy: strict-origin-when-cross-origin



OPTIONS /api/orders from http://evil.example
HTTP/1.1 403
X-Content-Type-Options: nosniff
Strict-Transport-Security: max-age=31536000 ; includeSubDomains
X-Frame-Options: DENY
Content-Security-Policy: default-src 'self'; frame-ancestors 'none'; object-src 'none'
Referrer-Policy: strict-origin-when-cross-origin



HEAD /api/products over HTTPS
HTTP/1.1 200
X-Content-Type-Options: nosniff
Strict-Transport-Security: max-age=31536000 ; includeSubDomains
X-Frame-Options: DENY
Content-Security-Policy: default-src 'self'; frame-ancestors 'none'; object-src 'none'
Referrer-Policy: strict-origin-when-cross-origin
Content-Type: application/json



GET /api/products/2/reviews
HTTP/1.1 200
X-Content-Type-Options: nosniff
Strict-Transport-Security: max-age=31536000 ; includeSubDomains
X-Frame-Options: DENY
Content-Security-Policy: default-src 'self'; frame-ancestors 'none'; object-src 'none'
Referrer-Policy: strict-origin-when-cross-origin
Content-Type: application/json

[{"author":"alice","stars":4,"text":"<em>Literal review</em> & \"quoted text\"","id":1}]

GET /products/2/reviews.html (HTML source)
<p>&lt;em&gt;Literal review&lt;/em&gt; &amp; &quot;quoted text&quot;</p>

Start without JWT_SECRET
APPLICATION FAILED TO START
    Property: shop.security.jwtSecret
    Reason: must not be blank

Security events matched to X-Request-Id
2026-11-29T22:49:58.985+07:00  WARN rid=9b430b01-23bd-4e86-9f73-31801f3d3698 27304 --- [shop-secure] [1-auto-1-exec-3] SECURITY                                 : login.failed user=alice reason=BadCredentialsException
2026-11-29T22:49:59.110+07:00  INFO rid=7bfdc8d1-2e0d-4083-9d3c-b80a5e87c414 27304 --- [shop-secure] [1-auto-1-exec-5] SECURITY                                 : login.ok user=alice type=UsernamePasswordAuthenticationToken
2026-11-29T22:49:59.301+07:00  WARN rid=a7747c8a-1b5c-46f7-aabc-9871f8474902 27304 --- [shop-secure] [1-auto-1-exec-2] SECURITY                                 : access.denied user=alice object=OrderService.ship
```

The review contains inert markup. H2 stores the original text, JSON preserves it as a string, and Thymeleaf's `th:text` encodes the markup. An unescaped renderer such as `th:utext` would create an emphasis element from the same text. The defensive test verifies that the delivered HTML contains the escaped markers.

## Challenge authentication lifecycle and audit

`AuthLifecycleIT` runs the API on a random local port. Its assertions record the following responses and database results. Token values are omitted.

| Check | Verified result |
| --- | --- |
| Login and access to orders | `200` for login and `200` with the access JWT. H2 holds the SHA-256 hash of the 32-byte refresh token. |
| Refresh and reuse | `200` with a new refresh token. Reuse of the original token returns `401` and records `REFRESH_REUSE_DETECTED`. The replacement refresh token then returns `401` too. |
| Simultaneous refresh requests | One request returns `200` and one returns `401`. The replacement is revoked after the reuse is detected. |
| Logout | `204`. The logged-out family's refresh token returns `401`. A separate login session still refreshes successfully. |
| Login failures and lockout | Five bad passwords return `401`. Attempt six returns `429` with `Retry-After: 60`. Correct credentials still return the generic `401` after the rate window resets and succeed after the lock expires. |
| Audit access and role changes | An anonymous audit read returns `401`, a customer read returns `403`, and an admin read returns `200`. Role changes return `204` and appear in the audit with the request ID. |

`LoginRateLimiterTest` checks the IP and username limits independently. See the [OWASP checklist](docs/owasp-checklist.md) for the corresponding controls and release gaps.
