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
