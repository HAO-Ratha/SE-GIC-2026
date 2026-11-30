# OWASP Top 10 2021 checklist

This checklist records what the lab demonstrates and what a release would still need. Category labels are summarized from the [OWASP Top 10 2021](https://top10.owasp.org/2021/).

| Category | Shop Secure control or gap | Evidence or next step |
| --- | --- | --- |
| A01 Access control | `SecurityConfig` denies unspecified routes. `OrderService` enforces ownership and `AuditService` restricts audit reads to admins. | `OrderServiceSecurityTest` and `AuthLifecycleIT.onlyAdminsReadAuditAndRoleChangesAppearWithRequestIds`. |
| A02 Cryptography | `PasswordConfig` uses bcrypt. `JwtConfig` validates HS256 tokens with an environment-supplied key. `RefreshTokenService` stores only SHA-256 hashes of random tokens. | `RegistrationTest.registersWithBcryptAndRejectsDuplicateUsername`, `AuthFlowIT`, and `AuthLifecycleIT.rotatesHashesAndRevokesTheWholeFamilyOnReuse`. |
| A03 Injection | Repository queries bind values. The review template uses escaped text and the API serves JSON with `nosniff`. | `HardeningTest.storesReviewTextAndEscapesItInHtml`. |
| A04 Design | Refresh rotation and family revocation are serialized by an account lock. The login rate limiter applies IP and username budgets. | `AuthLifecycleIT.simultaneousRefreshesHaveOneWinnerAndRevokeItsReplacement` and `LoginRateLimiterTest`. |
| A05 Configuration | H2 Console is off by default. CORS is restricted to one origin, and HTTPS responses include HSTS. | The Task 5 transcript and `HardeningTest` header and CORS tests. |
| A06 Dependency vulnerabilities | The project pins dependency management and the Maven distribution. Automated vulnerability monitoring is a release gap. | Generate an SBOM, scan dependencies in CI, and track remediation for actionable findings. |
| A07 Authentication | `LockoutListener` locks a known account after five consecutive failures. The API returns a generic authentication failure. | `AuthLifecycleIT.locksAfterFiveFailuresAndRateLimitsTheSixthAttempt` and `successfulLoginClearsTheConsecutiveFailureCounter`. |
| A08 Integrity | The resource server verifies token signatures, issuer, and expiry. Build and deployment artifact attestation is a release gap. | `AuthFlowIT` and `OrderControllerSecurityTest.malformedBearerTokenReturnsProblemJson`. Add verified build provenance for deployments. |
| A09 Logging and monitoring | `AuditService` writes eight event types in independent transactions. `RequestIdFilter` correlates each HTTP request with its event. | `AuthLifecycleIT` checks audit types, request IDs, and persistence after rollback. Production needs audit export, retention, and alerts. |
| A10 SSRF | The current API accepts no URL for server-side fetching. Explicit outbound controls are a release gap for any future URL-fetching feature. | Add destination allowlisting, redirect validation, and egress restrictions before adding such a feature. |
