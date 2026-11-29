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
