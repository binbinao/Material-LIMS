# ADR-004: Deepen lifecycle and security seams in place

## Status
Accepted (2026-12-14) - reopens ADR-001, ADR-002 and ADR-003 at the points named below.

## Context
An architecture review found that the Request lifecycle interface is smeared across three implementation modules and the workflow adapter; ADR-002 claims a consistency guard that has no caller; ADR-003 disables row-level Data permission in dev and relies on an unconditional dev-identity header. The documented mitigations are partly inactive, so future reviews would re-suggest the same deepenings unless the reasons are recorded.

## Decision
Deepen existing seams in place rather than introducing new top-level modules:

- **Request lifecycle** is deepened behind the existing Request interface; the controller call surface does not change. The workflow adapter is narrowed to process and task operations and no longer carries business status vocabulary, reaffirming ADR-001's decoupling rule. Report lifecycle stays separate.
- **ADR-002's dual-write mitigation is corrected**: the synchronous path is already atomic under one transaction manager, but a verifyConsistency postcondition is called after every transition because annotation ordering with retry cannot be guaranteed from code. The ADR's claim that the guard already existed was false.
- **ADR-003's dev/prod divergence is narrowed**: Data permission becomes an explicit scoped-query interface with an in-memory adapter for dev, dev-identity injection is gated by profile, and one identity contract is shared by client and server modules. No cross-stack package is introduced for a dev-only detail.

HTTP contracts and database schema are fixed constraints across all of the above. The interface is the test surface: source-text assertions are replaced by behavioral tests through the deepened interfaces; an in-memory adapter is introduced only where a real second adapter exists (Data permission), not for the workflow adapter.

### Dev identity contract (client/server alignment)

The frontend `src/services/transport/devIdentity.ts` mirrors the server-side
`DevAuthFilter` contract. Both sides agree on:

| Field | Value |
|-------|-------|
| Header | `X-Dev-User` (CORS-allowed in `WebConfig`) |
| Client storage key | `dev_user` (dev only) |
| Default client alias | `requester` → `user-requester-001` / `REQUESTER` |
| `admin` | `user-admin-001` / `ADMIN` |
| `manager` | `user-manager-001` / `MANAGER` |
| `engineer` | `user-engineer-001` / `ENGINEER` |
| `tech` | `user-tech-001` / `TECHNICIAN` |
| Unknown alias (server fallback) | `dev-user-0001` with `ADMIN,MANAGER,ENGINEER,REQUESTER,TECHNICIAN` (not a seeded DB row) |

The client gate is `NODE_ENV !== 'production'`; the server gate is
`@Profile("dev")` on the filter and a dev-only `FilterChain`. Production
therefore never sends the header even if a stale `dev_user` marker survives,
and the server would not consume it. One client module (part of the shared
transport seam) owns `devHeaders`/`currentDevUser`/`clearDevIdentity`; the
request interceptor, `/auth/me` bootstrap, login and all logout paths call it.
No cross-stack npm package is introduced for this dev-only detail.

The same transport seam owns R<T> envelope unwrapping and 401/403
classification (`unwrapEnvelope`, `normalizeAuthError`, `apiRequest`).
`app.tsx` keeps only the UI consequence Umi requires (redirect on an
unauthorized result); it no longer suppresses the global handler with
`skipErrorHandler`, and login no longer re-checks `res.code`.

## Consequences
- A single new ADR records all three reopens so later reviews do not re-litigate them.
- Reviewers must read this ADR together with ADR-001/002/003; the older ADRs' stated mitigations are no longer authoritative where they conflict.
- Implementation remains unstarted at the time of this decision; it follows a separate implementation flow.
