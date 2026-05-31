# Refactor Authentication to HTTP-Only Cookies for SSR

## Objective
Migrate the frontend authentication mechanism from `localStorage` to HTTP-only cookies. This will enable true Server-Side Rendering (SSR) for authenticated routes, eliminate initial loading spinners (UI flicker), enhance XSS security, and align the codebase with SvelteKit/Svelte 5 best practices.

## Key Files & Context
- **Token Management:** `src/lib/auth/token.ts` (Current `localStorage` implementation)
- **API Client:** `src/lib/api/client.ts` (Current fetch wrapper with refresh logic)
- **Routing/Guards:** `src/lib/auth/guards.ts`, `src/routes/+layout.svelte`
- **Authentication Flow:** Login and OAuth callback routes.
- **Data Fetching:** ~35 instances across various `+page.svelte` files using `onMount` and `getAccessToken`.

## Implementation Steps

### Phase 1: Server Setup & Hooks
1. **Create `src/app.d.ts` definitions:** Update the `App.Locals` interface to include `token: string | null`.
2. **Create `src/hooks.server.ts`:**
   - Intercept incoming requests.
   - Read the `access_token` and `refresh_token` from cookies.
   - Attach the `access_token` to `event.locals.token` for use in server-side `load` functions.
   - *Self-Correction/Detail:* Implement the token refresh logic here. If the access token is missing/expired but a refresh token exists, call the backend refresh endpoint, set the new cookies via `event.cookies.set`, and attach the new token to `locals`.

### Phase 2: Update Authentication Flows
1. **Login Route:** Modify the login process to utilize a SvelteKit form action (in `+page.server.ts`) or an internal API route (`+server.ts`). Upon receiving the token pair from the backend API, set them as HTTP-only, secure, `sameSite='strict'` cookies using `event.cookies.set`.
2. **Logout Flow:** Update the logout mechanism to clear the cookies using `event.cookies.delete`.
3. **OAuth Callbacks:** Update `src/routes/github/callback/+page.server.ts` (if applicable) to set cookies similarly.

### Phase 3: Update API Client & Utilities
1. **Modify `src/lib/api/client.ts`:**
   - Remove the `localStorage` dependency.
   - Ensure the client can be instantiated with a token passed from either the server (`event.locals`) or the client side.
   - *Note:* The complex token refresh interceptor in `client.ts` can be significantly simplified, as `hooks.server.ts` will now handle proactive refreshing during SSR, and the browser will handle standard fetch requests.
2. **Deprecate `token.ts`:** Phase out `src/lib/auth/token.ts` or convert it to only handle non-sensitive state if absolutely necessary, removing all `localStorage` calls.

### Phase 4: Route Refactoring (The Bulk Work)
This phase involves migrating data fetching from components to `load` functions. For every route requiring authentication (e.g., `src/routes/apps/+page.svelte`, `src/routes/settings/+page.svelte`):
1. **Create `+page.server.ts` (or `+layout.server.ts`):**
   - Access the token via `event.locals.token`.
   - Perform the API calls (e.g., `getInstallation`, `getRepositories`) on the server.
   - Return the data.
2. **Update `+page.svelte`:**
   - Remove `onMount`, `getAccessToken()`, and internal `loading` states.
   - Accept the data via `let { data } = $props();`.

### Phase 5: Cleanup & Route Guards
1. **Update Route Guards:** Refactor `src/lib/auth/guards.ts` and route-level redirects to rely on the server-side session state (`event.locals.token` in `+layout.server.ts` or `hooks.server.ts` acting as middleware) instead of client-side checks.

## Verification & Testing
- **Security:** Verify that `access_token` and `refresh_token` cookies are set with `HttpOnly`, `Secure` (in prod), and `SameSite` flags. Ensure they are not accessible via `document.cookie`.
- **SSR Validation:** Disable JavaScript in the browser and navigate to an authenticated route (e.g., `/settings`). The page should load fully rendered with data.
- **Refresh Flow:** Artificially expire the access token and ensure `hooks.server.ts` successfully uses the refresh token to obtain a new session seamlessly.
- **Navigation:** Ensure client-side routing still works correctly and that API calls triggered client-side properly utilize the browser's automatic cookie transmission.