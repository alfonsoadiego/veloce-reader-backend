# Security Architecture

> OAuth2 / Keycloak authentication & authorization for Veloce Reader

## Table of Contents

- [Overview](#overview)
- [Authentication Flow](#authentication-flow)
- [Identity Provider — Keycloak](#identity-provider--keycloak)
- [Backend — Resource Server](#backend--resource-server)
- [Frontend — OIDC Client](#frontend--oidc-client)
- [Multi-Tenancy Model](#multi-tenancy-model)
- [Token Lifecycle](#token-lifecycle)
- [CORS Configuration](#cors-configuration)

---

## Overview

Veloce Reader uses **Keycloak** as its identity provider with **OAuth2 Authorization Code + PKCE** flow. There is no email/password registration — all authentication goes through social login providers.

| Component        | Role                                               |
|------------------|----------------------------------------------------|
| **Keycloak**     | Identity Provider (IdP), issues JWTs               |
| **Backend**      | OAuth2 Resource Server, validates JWTs              |
| **Frontend**     | OIDC Relying Party (public client), manages tokens  |

Key design decisions:
- **No local User table** — only the JWT `sub` claim (Keycloak user ID) is stored as a string on each entity
- **Public client** — no client secret; security relies on PKCE
- **Social login only** — Google, Meta, Apple (no email/password)
- **Stateless sessions** — the backend never stores sessions; every request carries a JWT

---

## Authentication Flow

```mermaid
sequenceDiagram
    participant User
    participant Frontend
    participant Keycloak
    participant Backend

    User->>Frontend: Click "Entrar"
    Frontend->>Keycloak: Authorization Code + PKCE request
    Keycloak->>User: Social login page (Google/Meta/Apple)
    User->>Keycloak: Authenticate with provider
    Keycloak->>Frontend: Authorization code (redirect)
    Frontend->>Keycloak: Exchange code for tokens
    Keycloak->>Frontend: access_token + refresh_token + id_token
    Frontend->>Backend: API request + Authorization: Bearer {access_token}
    Backend->>Keycloak: Validate JWT (issuer-uri / JWKS)
    Backend->>Frontend: API response
```

---

## Identity Provider — Keycloak

> ⚠️ **Keycloak realm setup is separate from application code.** The app only needs the issuer URI and client ID.

### Realm Configuration

| Setting               | Value                       |
|-----------------------|-----------------------------|
| Realm name            | `veloce-reader`             |
| Client ID             | `veloce-reader-app`         |
| Client type           | Public (no client secret)   |
| Access type           | Authorization Code + PKCE   |
| Valid redirect URIs   | `https://app.veloce.dev/*`, `http://localhost:5173/*` |
| Web origins            | `https://app.veloce.dev`, `http://localhost:5173` |
| Post-logout redirect  | `https://app.veloce.dev`, `http://localhost:5173` |

### Social Login Providers

| Provider | Status   | Notes                                |
|----------|----------|--------------------------------------|
| Google   | Enabled  | OAuth2 client configured in Keycloak |
| Meta     | Enabled  | Facebook Login configured            |
| Apple    | Enabled  | Sign in with Apple configured        |

No email/password login — the Keycloak realm has local user registration disabled.

### Token Settings (Recommended)

| Token                 | Lifetime  | Purpose                          |
|-----------------------|-----------|----------------------------------|
| Access token          | 5 minutes | Short-lived, sent with each API call |
| Refresh token         | 30 days   | Long-lived, used for silent renewal  |
| ID token              | 5 minutes | Contains user profile claims     |

---

## Backend — Resource Server

### Spring Security Configuration

The backend is configured as an **OAuth2 Resource Server** that validates JWTs:

```java
// SecurityConfig.java
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(csrf -> csrf.disable())
            .headers(headers -> headers.frameOptions(frame -> frame.disable()))
            .sessionManagement(session -> 
                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/**").permitAll()
                .requestMatchers("/h2-console/**").permitAll()
                .requestMatchers("/api/**").authenticated()
                .anyRequest().permitAll()
            )
            .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> {}));
        return http.build();
    }
}
```

### Endpoint Protection Rules

| Pattern          | Access       | Purpose                          |
|------------------|--------------|----------------------------------|
| `/api/**`        | Authenticated (Bearer JWT) | All API endpoints      |
| `/actuator/**`   | Public       | Kubernetes health probes         |
| `/h2-console/**` | Public       | H2 database console (dev only)   |
| Everything else  | Public       | Static resources, etc.           |

### JWT Configuration

```yaml
# application.yml
spring:
  security:
    oauth2:
      resourceserver:
        jwt:
          issuer-uri: ${KEYCLOAK_ISSUER_URI:http://localhost:8180/realms/veloce-reader}
```

Spring Security automatically:
1. Fetches the JWKS (JSON Web Key Set) from `{issuer-uri}/.well-known/openid-configuration`
2. Validates token signature, issuer, and expiration
3. Populates `SecurityContext` with the JWT principal

### SecurityUtils — User ID Extraction

Every service method extracts the current user from the JWT:

```java
// SecurityUtils.java
public static String getCurrentUserId() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
        throw new IllegalStateException("No authenticated user found in security context");
    }
    return jwt.getSubject(); // Keycloak user UUID
}
```

Usage in controllers:

```java
@GetMapping
public ResponseEntity<List<BookResponse>> getAllBooks() {
    String userId = SecurityUtils.getCurrentUserId();
    return ResponseEntity.ok(libraryService.getAllBooks(userId));
}
```

---

## Frontend — OIDC Client

### Libraries

| Library               | Purpose                                      |
|-----------------------|----------------------------------------------|
| `react-oidc-context`  | React context provider for OIDC              |
| `oidc-client-ts`      | Low-level OIDC/OAuth2 client                 |

### OIDC Configuration

```typescript
// src/config/auth.ts
export const oidcConfig: AuthProviderProps = {
  authority: import.meta.env.VITE_KEYCLOAK_URL 
    || 'http://localhost:8180/realms/veloce-reader',
  client_id: 'veloce-reader-app',
  redirect_uri: `${window.location.origin}/library`,
  post_logout_redirect_uri: window.location.origin,
  scope: 'openid profile email',
  userStore: new WebStorageStateStore({ store: window.localStorage }),
  automaticSilentRenew: true,
  onSigninCallback: () => {
    window.history.replaceState({}, document.title, window.location.pathname);
  },
};
```

### Provider Hierarchy

```tsx
// main.tsx
<AuthProvider {...oidcConfig}>          {/* OIDC context */}
  <QueryClientProvider client={queryClient}>  {/* React Query */}
    <BrowserRouter>                           {/* Routing */}
      <AuthTokenInjector />                   {/* Bridges auth → API client */}
      <App />
    </BrowserRouter>
  </QueryClientProvider>
</AuthProvider>
```

### Token Injection — AuthTokenInjector

The `AuthTokenInjector` component bridges the React OIDC context with the Axios HTTP client:

```tsx
// src/components/auth/AuthTokenInjector.tsx
export function AuthTokenInjector(): null {
  const auth = useAuth();

  useEffect(() => {
    // Register token getter with Axios client
    setAccessTokenGetter(() => auth.user?.access_token ?? null);
  }, [auth.user?.access_token]);

  useEffect(() => {
    // Fallback: handle token expiry event from Axios interceptor
    const handleTokenExpired = () => {
      auth.signinSilent().catch(() => {
        auth.signinRedirect(); // Fallback to full redirect
      });
    };
    window.addEventListener('auth:token-expired', handleTokenExpired);
    return () => window.removeEventListener('auth:token-expired', handleTokenExpired);
  }, [auth]);

  return null;
}
```

The Axios client injects the token on every request:

```typescript
// src/api/client.ts — request interceptor
client.interceptors.request.use((config) => {
  const token = accessTokenGetter?.();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});
```

### Silent Token Renewal

Token renewal happens in two ways:

1. **Automatic:** `oidc-client-ts` renews silently via `automaticSilentRenew: true`
2. **Fallback:** When the backend returns 401, the Axios response interceptor dispatches `auth:token-expired`. `AuthTokenInjector` listens for this event and attempts `signinSilent()`, falling back to `signinRedirect()`.

### Protected Routes

```tsx
// src/components/auth/ProtectedRoute.tsx
export function ProtectedRoute({ children }: { children: React.ReactNode }) {
  const auth = useAuth();

  if (auth.isLoading) return <Loading />;
  if (auth.error)    return <AuthError onRetry={() => auth.signinRedirect()} />;
  if (!auth.isAuthenticated) {
    auth.signinRedirect();
    return <Redirecting />;
  }

  return <>{children}</>;
}
```

Protected routes in `App.tsx`:

| Route          | Protected | Component    |
|----------------|-----------|--------------|
| `/`            | No        | LandingPage  |
| `/library`     | Yes       | LibraryView  |
| `/read/:id`    | Yes       | RSVPReader   |

---

## Multi-Tenancy Model

Veloce Reader implements **row-level multi-tenancy** using the JWT subject claim:

- Every entity has a `userId` column containing the Keycloak user UUID
- Every repository query filters by `userId`
- There is **no local User table** — the backend trusts the JWT and stores `sub` as a plain string
- Users can only access their own data

```mermaid
graph TD
    JWT["JWT Token<br/>sub: abc-123"] --> Utils["SecurityUtils.getCurrentUserId()"]
    Utils --> Service["Service Layer<br/>passes userId to all queries"]
    Service --> Repo["Repository<br/>findByUserId(userId)"]
    Repo --> DB["Database<br/>WHERE user_id = 'abc-123'"]
```

### Entities with userId

| Entity           | userId column | Unique constraints (scoped to user) |
|------------------|---------------|-------------------------------------|
| Book             | `userId`      | `(userId, fileHash)`, `(userId, opdsEntryId)` |
| ReadingProgress  | `userId`      | —                                   |
| Note             | `userId`      | —                                   |
| UserSettings     | `userId`      | `userId` (unique — one row per user) |

---

## Token Lifecycle

```mermaid
sequenceDiagram
    participant FE as Frontend
    participant KC as Keycloak
    participant BE as Backend

    Note over FE: User logs in
    FE->>KC: Auth Code + PKCE
    KC->>FE: access_token (5min) + refresh_token (30d)
    
    loop Every API call
        FE->>BE: Bearer {access_token}
        BE->>BE: Validate JWT (signature + expiry)
        BE->>FE: Response
    end

    Note over FE: Token nearing expiry
    FE->>KC: Silent refresh (refresh_token)
    KC->>FE: New access_token

    Note over FE: If silent refresh fails
    FE->>KC: Full redirect login
```

### Token Storage

| Token          | Storage location | Managed by        |
|----------------|-----------------|-------------------|
| Access token   | localStorage    | oidc-client-ts    |
| Refresh token  | localStorage    | oidc-client-ts    |
| ID token       | localStorage    | oidc-client-ts    |

> **Note:** `WebStorageStateStore({ store: window.localStorage })` is used to persist tokens across page refreshes.

---

## CORS Configuration

```yaml
# application.yml
veloce:
  security:
    cors:
      allowed-origins: ${VELOCE_CORS_ORIGINS:http://localhost:5173}
```

The `SecurityConfig` sets up CORS:

```java
CorsConfiguration configuration = new CorsConfiguration();
configuration.setAllowedOrigins(List.of(allowedOrigins.split(",")));
configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
configuration.setAllowedHeaders(List.of("*"));
configuration.setAllowCredentials(true);
configuration.setMaxAge(3600L);  // Preflight cache: 1 hour
```

Multiple origins can be specified as a comma-separated string in `VELOCE_CORS_ORIGINS`.
