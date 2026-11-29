# CSRF and browser credentials

The current security filter chain handles the API and the public review page. Protected API routes require a Bearer token in the `Authorization` header. Registration, login, and public catalogue and review reads require no credential. The server-rendered review page reads public data and has no forms that change state. The application uses stateless sessions and does not authenticate with cookies.

CSRF protection is disabled for this chain because a browser does not attach the app's Bearer token automatically to a cross-origin form or navigation. The front-end has to supply the header explicitly. CORS permits the configured front-end origin to make supported API calls. CORS and CSRF serve different purposes, so enabling session-cookie authentication would require a separate CSRF configuration.

For a future same-origin SPA with cookie sessions, give the SPA its own session-enabled chain and enable CSRF there. Use `CookieCsrfTokenRepository.withHttpOnlyFalse()` for the CSRF token cookie only. Keep the authentication cookie HttpOnly. Expose a CSRF bootstrap endpoint that accesses the token so Spring materializes the cookie, and use Spring Security's SPA CSRF request handling for the raw cookie value sent in a header. Fetch a fresh token after login and logout, which clear the old token.

```javascript
await fetch('/csrf', { credentials: 'same-origin' });
const csrf = document.cookie.split('; ')
  .find(cookie => cookie.startsWith('XSRF-TOKEN='))
  ?.slice('XSRF-TOKEN='.length);
if (!csrf) throw new Error('CSRF token unavailable');

await fetch('/orders', {
  method: 'POST',
  credentials: 'same-origin',
  headers: {
    'Content-Type': 'application/json',
    'X-XSRF-TOKEN': decodeURIComponent(csrf)
  },
  body: JSON.stringify({ productId: 2, quantity: 1 })
});
```
