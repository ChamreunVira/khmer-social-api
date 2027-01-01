# AI Context — Khmer Social API

This file is the quick orientation guide for AI coding agents working in this repository.

## Stack

- Java 21, Spring Boot 3.5.9, Gradle
- Spring Security + JWT (`Authorization: Bearer <token>` or `token` cookie)
- PostgreSQL (Neon in production), Spring Data JPA, `ddl-auto=update`
- Spring WebSocket + STOMP (`/ws`, user queues under `/user/queue/...`)
- Cloudinary for media, Web Push (VAPID) for notifications
- LiveKit Cloud (`io.livekit:livekit-server:0.17.1`) for real-time calls

Base URL: `/api/v1` (server context path).

## Package Layout

```text
src/main/java/com/kh/chamreunvira/springboot/
├── config/        # Security, WebSocket, Cloudinary, LiveKitProperties, Scheduling
├── controller/    # REST endpoints (including CallController)
├── dto/           # Request/response records and call DTOs
├── enumz/         # Enums (including Call* enums)
├── filter/        # JwtAuthenticationFilter (public URL allowlist)
├── model/         # JPA entities (including CallRoom/Invitation/Participant/History)
├── repository/    # Spring Data repositories
├── security/      # AuthService and user details
└── service/       # Business logic + LiveKitService, CallCleanupJob, CallRealtimeService
```

## Calling Feature (LiveKit)

### Environment variables (server-only secrets)

| Variable | Description | Default |
|---|---|---|
| `LIVEKIT_URL` | LiveKit project URL, e.g. `wss://<project>.livekit.cloud` | required for calls |
| `LIVEKIT_API_KEY` | LiveKit API key | required for calls |
| `LIVEKIT_API_SECRET` | LiveKit API secret — **never expose to clients** | required for calls |
| `LIVEKIT_TOKEN_TTL_SECONDS` | Join token lifetime | `3600` |
| `LIVEKIT_INVITATION_TTL_SECONDS` | Ring/invitation timeout | `60` |
| `LIVEKIT_MAX_GROUP_PARTICIPANTS` | Max participants per group call | `20` |

Mapped in `application.properties` to `app.livekit.*` and bound by `LiveKitProperties`.
`LIVEKIT_URL` accepts either `wss://`/`https://`; the service normalizes client URL (`wss://`)
and API host (`https://`) separately. If LiveKit is not configured, call endpoints return `503`.

### Database tables

- `tbl_call_room` — room metadata: `room_name` (unique), `type` (`DIRECT`/`GROUP`),
  `call_type` (`AUDIO`/`VIDEO`), `title`, `status` (`ACTIVE`/`ENDED`/`CANCELLED`),
  `host_id`, `max_participants`, `created_at`, `ended_at`, `end_reason`.
- `tbl_call_invitation` — pending/answered invitations with `expires_at` and `status`
  (`PENDING`/`ACCEPTED`/`REJECTED`/`CANCELLED`/`EXPIRED`).
- `tbl_call_participant` — unique `(call_room_id, user_id)` rows with `role`
  (`HOST`/`PARTICIPANT`) and `status` (`INVITED`/`ACCEPTED`/`JOINED`/`LEFT`/`REJECTED`/`MISSED`/`REMOVED`).
- `tbl_call_history` — one row per `(call_room_id, user_id)` with `outcome`, `joined`,
  timestamps and `duration_seconds`.

### REST endpoints (`/api/v1/calls`)

| Method | Path | Purpose |
|---|---|---|
| `POST` | `/direct` | Start a 1-to-1 call (`inviteeId`, `callType`). Only accepted friends. |
| `POST` | `/groups` | Create a group call (`title`, `participantIds`, `callType`). Only accepted friends. |
| `GET` | `/history?page=&size=` | Current user's paginated call history. |
| `GET` | `/invitations/pending` | Pending, unexpired incoming call invitations. |
| `GET` | `/{callId}` | Call details and viewer-specific capabilities. |
| `POST` | `/{callId}/token` | Issue a short-lived LiveKit JWT after membership/status checks. |
| `POST` | `/{callId}/accept` | Invitee accepts a pending invitation. |
| `POST` | `/{callId}/reject` | Invitee rejects a pending invitation. |
| `POST` | `/{callId}/cancel` | Host cancels an active call without answering. |
| `POST` | `/{callId}/leave` | Participant leaves a call. |
| `POST` | `/{callId}/end` | Host ends an active call. |
| `POST` | `/{callId}/invite` | Host invites more friends to a group call. |
| `POST` | `/{callId}/participants/{userId}/remove` | Host removes a participant from a group call. |
| `POST` | `/livekit/webhook` | **Public** LiveKit webhook; verified with LiveKit signature (`Authorization` header). |

### Security rules

- `LIVEKIT_API_SECRET` stays on the backend; clients only receive a signed join token and `wss://` URL.
- All call endpoints except `/calls/livekit/webhook` require a valid app JWT.
- Starting a direct/group call and inviting participants requires an accepted friendship.
- Only the host can cancel, end, invite to a group call, or remove participants.
- Only the invitation owner can accept/reject; only participants can view a call.
- `issueToken` rejects ended rooms, non-members, `INVITED` users (must accept first),
  rejected/missed/left/removed users, and expired invitations. Accepted users transition
  to `JOINED` and get a LiveKit token scoped to the room.
- Webhook route is allowlisted in `SecurityConfig` and `JwtAuthenticationFilter.PUBLIC_URL`;
  signature verification happens in `LiveKitService.verifyWebhook` and invalid signatures return 401.

### Realtime signaling

- Queue: `/user/queue/call-events` (STOMP, same `/ws` endpoint and JWT auth as chat/notifications).
- `CallRealtimeService` sends to each recipient's email via `convertAndSendToUser`, matching
  the existing notification/chat delivery pattern.
- Event types:
  - `CALL_INVITATION` — `call` + `invitation` payload for the invitee.
  - `CALL_UPDATED` — call state changed (accept/join/leave/remove/invite).
  - `CALL_ENDED` — `call` + `reason` + `actor` when a room is finalized.
- `CallResponse` includes viewer-specific `myRole`, `myStatus`, `canJoin`, `canEnd`,
  `canCancel`, `canInvite`.

### Lifecycle and cleanup

- `CallCleanupJob` runs every 15s (`@Scheduled` enabled in `SchedulingConfig`):
  expires stale `PENDING` invitations, marks invitees `MISSED`, cancels unanswered
  direct calls (`endReason=no-answer`), and ends calls older than 12h (`stale-timeout`).
- LiveKit webhooks handle `room_finished`, `participant_left` (records history, ends
  direct calls, promotes a new group host if needed), and `participant_joined`.
- `finalizeRoom` cancels pending invitations, updates participant statuses, records history
  once per user, broadcasts `CALL_ENDED`, and deletes the LiveKit room (except when the
  room already finished on LiveKit's side).
- LiveKit participant identity format: `user_<userId>`.

## Testing

- `./gradlew test` runs JUnit tests.
- Call tests: `CallServiceTest`, `LiveKitServiceTest`, `CallRealtimeServiceTest`.
- `SpringbootApplicationTests.contextLoads` requires all existing app env vars
  (e.g. `CLOUD_NAME`); it fails locally if those are not exported. Run the call tests with:
  `./gradlew test --tests 'com.kh.chamreunvira.springboot.service.Call*' --tests '*LiveKitServiceTest'`.
