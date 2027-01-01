# Khmer Social API

A social network backend built with **Java 21** and **Spring Boot 3**. It provides user accounts, posts, comments, likes, stories, friends, job posts, marketplace listings, real-time chats, notifications, and real-time updates over WebSocket.

The API is simple REST over HTTP, protected by JWT, with **PostgreSQL** for data and **Cloudinary** for media files.

| | |
|---|---|
| **Language** | Java 21 |
| **Framework** | Spring Boot 3.5.9 |
| **Database** | PostgreSQL 16 |
| **Build tool** | Gradle |
| **Auth** | JWT (Bearer header or `token` cookie) |
| **Real-time** | WebSocket with STOMP |
| **Media storage** | Cloudinary |

---

## Table of Contents

- [System Architecture](#system-architecture)
- [Features](#features)
- [Tech Stack](#tech-stack)
- [Project Structure](#project-structure)
- [Database ERD](#database-erd)
- [Getting Started](#getting-started)
- [Authentication](#authentication)
- [API Endpoints](#api-endpoints)
- [Real-time Notifications](#real-time-notifications)
- [Media Uploads](#media-uploads)
- [Testing](#testing)
- [Docker](#docker)

---

## System Architecture

![System Architecture](docs/architecture.svg)

In simple terms:

1. The **client** (React web app) sends REST requests to `/api/v1`.
2. A **security filter** checks the JWT before the request reaches a controller.
3. **Controllers** call **services**, which hold the business rules.
4. **Repositories** save and read data in **PostgreSQL** using Spring Data JPA.
5. Images, videos, and audio are uploaded to **Cloudinary**, and only the secure URL is stored in the database.
6. When a notification is created, the server sends it to the user's WebSocket queue `/user/queue/notifications`.

---

## Features

- **Accounts:** register, login, logout, view and update profile, upload avatar, verify account.
- **Posts:** create posts with images or video, paginated list, cursor feed, search, user posts, update and delete.
- **Comments and likes:** comment on posts, edit or delete comments, toggle like on a post.
- **Stories:** create image or text stories that expire after 24 hours, with optional audio.
- **Friends:** send, accept, reject, list pending requests, get suggestions, and remove friends.
- **Jobs:** create and manage job posts with company logo, job type, search, and pagination.
- **Marketplace:** create listings with up to 6 images, filter by category, condition, price, status, search, and mark as sold.
- **Chats:** one-to-one direct chats between any two users, group chats, marketplace customer-seller chats tied to a listing, text or media messages, read receipts, unread counts, per-conversation muting, and real-time delivery over WebSocket.
- **Notifications:** notification list, unread count, mark read, mark all read, per-type notification preferences, active-conversation suppression, message previews, and multi-device Web Push subscriptions.
- **Calls:** secure 1-to-1 and group audio/video calls powered by LiveKit Cloud, with server-signed join tokens, friend-only invitations, accept/reject/cancel/leave/end flows, host participant removal, group invitations, call history, expiry cleanup, and LiveKit webhooks. Incoming call events are delivered over STOMP at `/user/queue/call-events`.
- **Real-time:** STOMP WebSocket notifications plus VAPID Web Push delivery for friend posts, likes, comments, replies, mentions, shares, friend requests/acceptance, and direct/group chat messages.

---

## Tech Stack

| Layer | Technology |
|---|---|
| Language | Java 21 |
| Framework | Spring Boot 3.5.9 (Web, Security, JPA, WebSocket, Validation) |
| Security | Spring Security + JJWT 0.12.6 + BCrypt |
| Database | PostgreSQL |
| ORM | Hibernate / Spring Data JPA |
| File storage | Cloudinary (`cloudinary-http5`) |
| Real-time | Spring WebSocket, STOMP, simple in-memory broker |
| Calls | LiveKit Cloud (`io.livekit:livekit-server`) |
| Build | Gradle |
| Tests | JUnit 5, Spring Boot Test |
| Container | Docker (multi-stage build) |

---

## Project Structure

```text
src/main/java/com/kh/chamreunvira/springboot/
├── config/         # Security, CORS, WebSocket, Cloudinary, async config
├── controller/     # REST API endpoints
├── data/           # Common API response wrapper
├── dto/            # Request and response objects
├── enumz/          # Enums for roles, job type, listing status, etc.
├── event/          # Domain events and async notification listener
├── filter/         # JWT authentication filter
├── jwt/            # JWT service and config
├── mapper/         # Entity/DTO mappers and exception handlers
├── model/          # JPA database entities
├── repository/     # Spring Data JPA repositories
├── security/       # Auth service and user details service
├── service/        # Business logic and implementations
└── utils/          # File type detection and upload validation

src/main/resources/application.properties
docs/architecture.svg   # System architecture diagram
docs/erd.svg            # Database ERD
docs/AI_CONTEXT.md      # AI coding-agent orientation notes
docker-compose.yml      # Local PostgreSQL service
Dockerfile              # API container image
```

---

## Database ERD

![Database ERD](docs/erd.svg)

### Main relationships

| Parent | Child | Relationship |
|---|---|---|
| `tbl_user` | `tbl_post` | One user writes many posts |
| `tbl_user` | `tbl_comment` | One user writes many comments |
| `tbl_user` | `tbl_like` | One user gives many likes |
| `tbl_user` | `tbl_story` | One user creates many stories |
| `tbl_user` | `tbl_friend_request` | One user can be sender or receiver in many requests |
| `tbl_user` | `tbl_job_post` | One user authors many job posts |
| `tbl_user` | `tbl_marketplace_listing` | One user sells many listings |
| `tbl_user` | `tbl_chat_conversation` | One user can be participant one or two in many conversations |
| `tbl_user` | `tbl_chat_message` | One user sends many chat messages |
| `tbl_user` | `tbl_chat_conversation_mute` | One user can mute many conversations (one row per conversation) |
| `tbl_user` | `tbl_notification` | One user can be recipient or actor in many notifications |
| `tbl_user` | `tbl_notification_preference` | One user has one preference row per notification type (unique together) |
| `tbl_user` | `tbl_push_subscription` | One user has many push subscriptions (one per browser/device) |
| `tbl_chat_conversation` | `tbl_chat_conversation_participant` | One group conversation has many participants |
| `tbl_chat_conversation` | `tbl_chat_conversation_mute` | One conversation can be muted by many participants |
| `tbl_post` | `tbl_comment` | One post has many comments |
| `tbl_post` | `tbl_like` | One post has many likes |
| `tbl_post` | `tbl_post_images` | One post has many image URLs (ordered) |
| `tbl_marketplace_listing` | `tbl_marketplace_listing_image` | One listing has many image URLs (ordered) |
| `tbl_marketplace_listing` | `tbl_chat_conversation` | One listing can be the optional context of many customer-seller chats |
| `tbl_chat_conversation` | `tbl_chat_message` | One conversation has many messages |

> `tbl_notification.reference_id` is a soft reference. Its meaning depends on `type`: a post ID, a friend request ID, a user ID, or a conversation ID. `title`, `body`, and `data` (JSON text) carry the display content and navigation metadata. `dedupe_key` is unique and prevents duplicate notifications for the same event. Posts also support `visibility` (`PUBLIC`, `FRIENDS`, `PRIVATE`), comments support `parent_comment_id` for replies, and posts can be shared via `POST /posts/{id}/share`.

Hibernate updates the schema automatically on startup because `spring.jpa.hibernate.ddl-auto=update` is set.

---

## Getting Started

### Requirements

- Java 21
- Docker (for local PostgreSQL) or an existing PostgreSQL database
- Cloudinary account (cloud name, API key, API secret)

### 1. Clone the project

```bash
git clone <your-repository-url>
cd khmer-social-api
```

### 2. Start PostgreSQL

The included `docker-compose.yml` starts PostgreSQL with database `social`, user `vira`, and password `vira`.

```bash
docker compose up -d
```

### 3. Create your environment file

Copy `.env.example` to `.env` and fill in the values:

```bash
cp .env.example .env
```

```dotenv
DB_URL="jdbc:postgresql://localhost:5432/social"
DB_USER="vira"
DB_PASSWORD="vira"
JWT_SECRET="your-base64url-secret"
JWT_EXPIRATION="86400000"
CLOUD_NAME="your-cloudinary-cloud-name"
API_KEY="your-cloudinary-api-key"
API_SECRET="your-cloudinary-api-secret"
VAPID_PUBLIC_KEY="your-vapid-public-key-base64url"
VAPID_PRIVATE_KEY="your-vapid-private-key-base64url"
VAPID_SUBJECT="mailto:admin@khsocial.com"
PUSH_ENABLED="true"
PUSH_TTL_SECONDS="86400"
PUSH_ICON="/icons/icon-192.png"
LIVEKIT_URL="wss://your-project.livekit.cloud"
LIVEKIT_API_KEY="your-livekit-api-key"
LIVEKIT_API_SECRET="your-livekit-api-secret"
LIVEKIT_TOKEN_TTL_SECONDS="3600"
LIVEKIT_INVITATION_TTL_SECONDS="60"
LIVEKIT_MAX_GROUP_PARTICIPANTS="20"
```

| Variable | Required | Meaning |
|---|---|---|
| `DB_URL` | Yes | JDBC URL for PostgreSQL |
| `DB_USER` | Yes | Database username |
| `DB_PASSWORD` | Yes | Database password |
| `JWT_SECRET` | Yes | Base64URL-encoded secret used to sign JWTs |
| `JWT_EXPIRATION` | No | Token lifetime in milliseconds (default in code is very long) |
| `CLOUD_NAME` | Yes | Cloudinary cloud name |
| `API_KEY` | Yes | Cloudinary API key |
| `API_SECRET` | Yes | Cloudinary API secret |
| `VAPID_PUBLIC_KEY` | For push | Base64URL-encoded VAPID public key (safe to expose; served to clients by the API) |
| `VAPID_PRIVATE_KEY` | For push | Base64URL-encoded VAPID private key (server-only secret; never send to frontend) |
| `VAPID_SUBJECT` | No | VAPID contact URI, e.g. `mailto:admin@khsocial.com` |
| `PUSH_ENABLED` | No | Enable/disable Web Push delivery (default `true`) |
| `PUSH_TTL_SECONDS` | No | Push message TTL in seconds (default `86400`) |
| `PUSH_ICON` | No | Notification icon path (default `/icons/icon-192.png`) |
| `LIVEKIT_URL` | For calls | LiveKit project URL, e.g. `wss://your-project.livekit.cloud` |
| `LIVEKIT_API_KEY` | For calls | LiveKit API key (server-only) |
| `LIVEKIT_API_SECRET` | For calls | LiveKit API secret (server-only — never expose to clients) |
| `LIVEKIT_TOKEN_TTL_SECONDS` | No | Join token lifetime in seconds (default `3600`) |
| `LIVEKIT_INVITATION_TTL_SECONDS` | No | Incoming-call ring timeout in seconds (default `60`) |
| `LIVEKIT_MAX_GROUP_PARTICIPANTS` | No | Maximum participants per group call (default `20`) |
| `PORT` | No | Server port (default `8080`) |

Generate a VAPID key pair with a Web Push library (for example `npx web-push generate-vapid-keys`) and keep `VAPID_PRIVATE_KEY` only on the backend. If push keys are omitted, in-app notifications and STOMP real-time delivery continue to work while Web Push is skipped.

Generate a suitable JWT secret:

```bash
openssl rand -base64 48 | tr '+/' '-_' | tr -d '='
```

Web Push uses VAPID with a pure-JDK implementation, so no extra push SDK dependency is required. Configure `VAPID_PUBLIC_KEY`, `VAPID_PRIVATE_KEY`, and optionally `VAPID_SUBJECT`/`PUSH_ENABLED`/`PUSH_TTL_SECONDS`/`PUSH_ICON` as shown above. Push delivery runs asynchronously, retries temporary failures, removes invalid/expired subscriptions (for example `404`/`410`), and a scheduled cleanup job prunes old notifications (180 days) and stale push subscriptions (90 days).

For calls, create a LiveKit Cloud project and copy its WebSocket URL, API key, and API secret into the **backend** `.env` only. Never put `LIVEKIT_API_SECRET` (or any `LIVEKIT_*` value) in the frontend environment. Optionally configure the LiveKit webhook URL `https://<backend-host>/api/v1/calls/livekit/webhook` in the LiveKit dashboard so room/participant events are synced automatically. If the three required LiveKit variables are missing, call endpoints return `503 Service Unavailable`.

### 4. Load environment variables and run

Spring Boot does not read `.env` automatically. Export the values in your shell first:

```bash
set -a
source .env
set +a
./gradlew bootRun
```

The API starts at:

```text
http://localhost:8080/api/v1
```

Check that it is running:

```bash
curl http://localhost:8080/api/v1/health
```

---

## Authentication

1. Call `POST /auth/register` or `POST /auth/login`.
2. The response contains a JWT in `data.token`.
3. Send the token on every protected request:

```http
Authorization: Bearer <token>
```

The backend also accepts a cookie named `token`.

### Register example

`POST /auth/register` uses `multipart/form-data`:

```bash
curl -X POST http://localhost:8080/api/v1/auth/register \
  -F "username=ksokha" \
  -F "email=ksokha@example.com" \
  -F "password=secret123" \
  -F "profile=@avatar.png"
```

### Login example

`POST /auth/login` uses JSON:

```bash
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"ksokha@example.com","password":"secret123"}'
```

Successful responses use a common wrapper:

```json
{
  "success": true,
  "message": "User login successfully.",
  "data": { "...": "..." },
  "timestamp": "2026-12-31T10:00:00.000+00:00"
}
```

---

## API Endpoints

All routes are relative to `/api/v1`. Routes marked **Public** do not need a JWT; all other routes require authentication.

### Auth

| Method | Path | Description |
|---|---|---|
| `POST` | `/auth/register` | Register a user (multipart, optional profile image) — Public |
| `POST` | `/auth/login` | Login and receive a JWT — Public |
| `POST` | `/auth/logout` | Clear the `token` cookie |
| `GET` | `/auth/profile` | Get the current user from auth context |
| `GET` | `/auth/user/{userId}` | Get a user by ID |
| `GET` | `/auth/is-authenticated` | Check if the request is authenticated |

### Users

| Method | Path | Description |
|---|---|---|
| `GET` | `/users/profile` | Get the current user's profile |
| `GET` | `/users/by-nickname/{nickname}` | Get profile by nickname |
| `GET` | `/users/profile/{nickname}` | Get profile by nickname |
| `PUT` | `/users/profile` | Update profile fields (JSON) |
| `PUT` | `/users/profile/avatar` | Upload new avatar (multipart field `profile`) |
| `POST` | `/users/verify?verified=true` | Set account verification status |

### Posts

| Method | Path | Description |
|---|---|---|
| `POST` | `/posts` | Create a post (multipart) |
| `GET` | `/posts/{id}` | Get one post |
| `GET` | `/posts` | Get all posts |
| `GET` | `/posts/page?page=0&size=10` | Paginated posts |
| `GET` | `/posts/feed?cursor=&limit=10&q=` | Infinite feed with cursor and optional search |
| `GET` | `/posts/user/{userId}` | Get posts by a user |
| `GET` | `/posts/user/{userId}/page?page=0&size=10` | Paginated posts by a user |
| `PUT` | `/posts/{id}` | Update post title and content |
| `DELETE` | `/posts/{id}` | Delete a post |

### Comments and Likes

| Method | Path | Description |
|---|---|---|
| `GET` | `/posts/{postId}/comments` | List comments on a post |
| `POST` | `/posts/{postId}/comments` | Add a comment |
| `PUT` | `/posts/comments/{commentId}` | Update a comment |
| `DELETE` | `/posts/comments/{commentId}` | Delete a comment |
| `POST` | `/posts/{postId}/like` | Toggle like on a post |

### Stories

| Method | Path | Description |
|---|---|---|
| `GET` | `/stories` | Get active (not expired) stories |
| `POST` | `/stories` | Create a story (multipart) |
| `DELETE` | `/stories/{id}` | Delete a story |

Stories expire automatically after 24 hours.

### Friends

| Method | Path | Description |
|---|---|---|
| `POST` | `/friends/request/{receiverId}` | Send a friend request |
| `POST` | `/friends/accept/{requestId}` | Accept a friend request |
| `POST` | `/friends/reject/{requestId}` | Reject a friend request |
| `GET` | `/friends/{userId}` | List friends of a user |
| `GET` | `/friends/pending/{userId}` | List pending friend requests |
| `GET` | `/friends/suggestions` | Suggested friends for current user |
| `DELETE` | `/friends/{friendId}` | Remove a friend |

### Jobs

| Method | Path | Description |
|---|---|---|
| `POST` | `/jobs` | Create a job post (multipart) |
| `GET` | `/jobs?page=0&size=12&q=&jobType=` | List jobs with search and type filter |
| `GET` | `/jobs/{id}` | Get one job post |
| `PUT` | `/jobs/{id}` | Update a job post (multipart) |
| `DELETE` | `/jobs/{id}` | Delete a job post |

Job types: `FULL_TIME`, `PART_TIME`, `REMOTE`, `INTERNSHIP`, `CONTRACT`, `FREELANCE`.

### Marketplace

| Method | Path | Description |
|---|---|---|
| `POST` | `/marketplace` | Create a listing (multipart) |
| `GET` | `/marketplace` | List listings with filters |
| `GET` | `/marketplace/mine?page=0&size=12&status=` | Current user's listings |
| `GET` | `/marketplace/{id}` | Get one listing |
| `PUT` | `/marketplace/{id}` | Update a listing (multipart) |
| `PATCH` | `/marketplace/{id}/status?status=SOLD` | Change listing status |
| `DELETE` | `/marketplace/{id}` | Delete a listing |

Listing filters: `page`, `size`, `q`, `category`, `condition`, `minPrice`, `maxPrice`, `status`, `sort`.

- Status: `ACTIVE`, `SOLD`, `HIDDEN`
- Condition: `NEW`, `LIKE_NEW`, `GOOD`, `FAIR`, `FOR_PARTS`
- Category: `ELECTRONICS`, `FASHION`, `HOME_GARDEN`, `VEHICLES`, `PROPERTY`, `SPORTS`, `BABY_KIDS`, `BOOKS_MUSIC`, `BEAUTY`, `PETS`, `FOOD`, `SERVICES`, `OTHER`

### Chats

| Method | Path | Description |
|---|---|---|
| `POST` | `/chats/conversations` | Get or create a conversation (direct or marketplace) |
| `POST` | `/chats/conversations/listing/{listingId}` | Get or create a customer-seller chat for a listing |
| `GET` | `/chats/conversations?page=0&size=20` | List current user's conversations (newest activity first) |
| `GET` | `/chats/conversations/{id}` | Get one conversation |
| `DELETE` | `/chats/conversations/{id}` | Delete a conversation and its messages |
| `GET` | `/chats/conversations/{id}/messages?page=0&size=30` | List messages in a conversation (newest first) |
| `POST` | `/chats/conversations/{id}/messages` | Send a text message (JSON) |
| `POST` | `/chats/conversations/{id}/messages` | Send a message with an attachment (multipart) |
| `PATCH` | `/chats/conversations/{id}/read` | Mark all incoming messages in the conversation as read |
| `PATCH` \| `PUT` | `/chats/conversations/{id}/mute` | Mute (`{"muted": true}`) or unmute (`{"muted": false}`) notifications for a conversation |
| `DELETE` | `/chats/conversations/{id}/mute` | Unmute notifications for a conversation |
| `PUT` | `/chats/conversations/{id}/active` | Report that the current device is viewing the conversation (suppresses duplicate message alerts) |
| `DELETE` | `/chats/conversations/{id}/active` | Clear the active-conversation state when leaving the conversation |
| `GET` | `/chats/unread-count` | Get total unread chat message count |

#### Conversation types

- **Direct chat (`DIRECT`):** chat with any user for any purpose.
  Send `{"recipientId": 2}` to `POST /chats/conversations`.
- **Marketplace chat (`MARKETPLACE`):** chat between a customer and a listing seller, tied to a listing.
  Send `{"listingId": 10}` (seller is inferred) or use `POST /chats/conversations/listing/10`.
  A seller can also start a listing chat with a buyer by sending `{"listingId": 10, "recipientId": 2}`.
- Conversations are unique per participant pair and listing, so calling the create endpoint again returns the existing conversation.
- Only participants can view, send messages to, mark read, or delete a conversation.

#### Send a message

JSON text message:

```bash
curl -X POST http://localhost:8080/api/v1/chats/conversations/1/messages \
  -H "Authorization: Bearer <token>" \
  -H "Content-Type: application/json" \
  -d '{"content":"Hello, is this item still available?"}'
```

Multipart message with an attachment (image, audio, or video, max 25 MB):

```bash
curl -X POST http://localhost:8080/api/v1/chats/conversations/1/messages \
  -H "Authorization: Bearer <token>" \
  -F "content=Here is the photo" \
  -F "attachment=@photo.png"
```

Message responses include `type` (`TEXT`, `IMAGE`, `AUDIO`, `VIDEO`, `FILE`), optional attachment fields, `isRead`, and `readAt`.
Conversation responses include the other participant, `otherParticipantOnline`, `otherParticipantLastSeenAt`, an optional listing summary, the last message preview/time, the current user's `unreadCount`, and `muted`.

### Notifications

| Method | Path | Description |
|---|---|---|
| `GET` | `/notifications?page=0&size=20` | List current user's notifications (paginated) |
| `GET` | `/notifications/unread-count` | Get unread notification count |
| `PATCH` | `/notifications/{id}/read` | Mark one notification as read (owner only) |
| `PATCH` | `/notifications/read-all` | Mark all notifications as read |
| `GET` | `/notifications/push/public-key` | Get whether Web Push is enabled and the VAPID public key |
| `POST` | `/notifications/push/subscribe` | Save or update this device's Web Push subscription (`endpoint`, `p256dh`, `auth`, optional `deviceName`) |
| `DELETE` | `/notifications/push/unsubscribe` | Remove a Web Push subscription by `endpoint` (owner only) |
| `GET` | `/notification-preferences` | Get per-type preferences (defaults to enabled when no row exists) |
| `PUT` | `/notification-preferences` | Update per-type `inAppEnabled` / `pushEnabled` preferences for the current user |

### Calls

| Method | Path | Description |
|---|---|---|
| `POST` | `/calls/direct` | Start a 1-to-1 audio/video call with an accepted friend (`inviteeId`, `callType`) |
| `POST` | `/calls/groups` | Create a group call (`title`, `participantIds`, `callType`) with accepted friends |
| `GET` | `/calls/history?page=0&size=20` | Paginated call history for the current user |
| `GET` | `/calls/invitations/pending` | Pending, unexpired incoming call invitations |
| `GET` | `/calls/{callId}` | Get call details, participants, and viewer capabilities |
| `POST` | `/calls/{callId}/token` | Issue a short-lived LiveKit join token after membership checks |
| `POST` | `/calls/{callId}/accept` | Accept a pending call invitation (invitee only) |
| `POST` | `/calls/{callId}/reject` | Reject a pending call invitation (invitee only) |
| `POST` | `/calls/{callId}/cancel` | Cancel an active call (host only) |
| `POST` | `/calls/{callId}/leave` | Leave an active call |
| `POST` | `/calls/{callId}/end` | End an active call (host only) |
| `POST` | `/calls/{callId}/invite` | Invite more accepted friends to a group call (`participantIds`) |
| `POST` | `/calls/{callId}/participants/{userId}/remove` | Remove a participant from a group call (host only) |
| `POST` | `/calls/livekit/webhook` | LiveKit server webhook, verified by LiveKit signature — Public |

Call responses include `type` (`DIRECT`/`GROUP`), `callType` (`AUDIO`/`VIDEO`), `status` (`ACTIVE`/`ENDED`/`CANCELLED`), participants, and viewer-specific flags `myRole`, `myStatus`, `canJoin`, `canEnd`, `canCancel`, and `canInvite`. Only accepted friends can be called or invited. LiveKit secrets never leave the backend; clients receive only the signed join token and `wss://` URL. Unanswered invitations expire after `LIVEKIT_INVITATION_TTL_SECONDS`, and a scheduled job cleans up stale calls.

### Health

| Method | Path | Description |
|---|---|---|
| `GET` | `/health` | Public health check — Public |

---

## Real-time Notifications

The server sends notifications over STOMP WebSocket.

- **WebSocket endpoint:** `ws://localhost:8080/api/v1/ws`
- **Subscribe to:** `/user/queue/notifications` for new notifications, `/user/queue/notification-events` for read-state sync (`READ` / `READ_ALL`), `/user/queue/messages` for chat messages, `/user/queue/chat-events` for presence, read-receipt, unread-sync (`UNREAD_SYNC`), and mute-change (`CONVERSATION_MUTED`) events, and `/user/queue/call-events` for `CALL_INVITATION`, `CALL_UPDATED`, and `CALL_ENDED` call events
- **Connect header:** `Authorization: Bearer <token>`

When these actions happen, an async event listener creates a notification and pushes it to the recipient in real time:

| Action | Notification type |
|---|---|
| Someone sends you a friend request | `FRIEND_REQUEST` |
| Someone accepts your friend request | `FRIEND_ACCEPTED` |
| An accepted friend publishes a new post | `FRIEND_POST` (skipped for `PRIVATE` posts; friends only) |
| A friend shares a post | `FRIEND_SHARE` |
| Someone likes your post | `POST_LIKE` |
| Someone comments on your post | `POST_COMMENT` |
| Someone replies to your comment | `COMMENT_REPLY` |
| Someone mentions you with `@nickname` in a comment (only if you can view the post) | `MENTION` |
| Someone shares your post | `POST_SHARE` |
| Someone sends you a direct or group chat message | `CHAT_MESSAGE` (reference ID is the conversation ID) |

Self-notifications are suppressed, notifications are de-duplicated with `dedupe_key`, and disabled preferences are respected separately for in-app and push delivery. In-app notifications are stored in `tbl_notification`; push notifications are dispatched asynchronously to all of the recipient's registered devices. Only accepted friends receive `FRIEND_POST` notifications, and post visibility (`PUBLIC`, `FRIENDS`, `PRIVATE`) is enforced for feed access and comment mentions.

Chat messages are sent with the REST endpoint above. After a message is saved, the server pushes the `ChatMessageResponse` payload to `/user/queue/messages` for both participants in real time. A `CHAT_MESSAGE` notification is also created for the recipient (never the sender) with the sender's display name/avatar, a short preview (text content or `sent an image` / `sent a file` / audio/video equivalents), and a push target of `/messages/{conversationId}`. The preview is only delivered to authorized conversation participants. Repeated messages in the same conversation share the push `tag` (`chat-{conversationId}`) so the service worker groups them.

Message notifications respect the recipient's `CHAT_MESSAGE` in-app/push preferences, per-conversation mute state, and active-conversation reporting: while a recipient is viewing that conversation in a visible tab, the server suppresses the duplicate notification/push. When they are online elsewhere, real-time delivery shows a browser notification in the app; when offline or the site is closed, multi-device Web Push delivers the alert. Online presence and read receipts are pushed to `/user/queue/chat-events`:

- `PRESENCE` events (`userId`, `online`, `lastSeenAt`) are sent to conversation partners when a user's WebSocket session connects or disconnects. Multiple sessions per user are tracked so a user only appears offline after their last session closes.
- `READ_RECEIPT` events (`conversationId`, `readerId`, `readAt`, `messageIds`) are sent to the other participant when `PATCH /chats/conversations/{id}/read` marks unread messages as read.
- `UNREAD_SYNC` events (`conversationId`, `unreadCount`) are sent to the current user's tabs/devices when messages are marked read so unread counts stay synchronized.
- `CONVERSATION_MUTED` events (`conversationId`, `muted`) are sent to the current user's tabs/devices when a conversation's mute state changes.

Notifications are saved in `tbl_notification`, so the client can also fetch them later with the REST endpoints above. Chat messages are persisted in `tbl_chat_message`, and per-conversation mutes in `tbl_chat_conversation_mute`.

Read-state changes (`READ` / `READ_ALL`) are also broadcast to the current user on `/user/queue/notification-events` so other tabs and devices stay in sync. Web Push messages are sent using VAPID with a service worker on the frontend; each payload is encrypted per subscription and contains only the display metadata for the intended recipient (including a short chat preview for `CHAT_MESSAGE`) and a navigation URL. Push subscriptions are stored in `tbl_push_subscription`, and invalid/expired endpoints are removed automatically after push-service rejection.

---

## Media Uploads

All files are uploaded to Cloudinary. The database stores the returned secure URL.

| Upload category | Allowed types | Max size |
|---|---|---|
| Profile photo | JPEG, PNG, WebP, GIF, AVIF | 5 MB |
| Post image | JPEG, PNG, WebP, GIF, AVIF | 10 MB |
| Post video | MP4, WebM, OGG | 100 MB |
| Story image | JPEG, PNG, WebP, GIF, AVIF | 10 MB |
| Story audio | MP3, WAV, OGG, M4A, AAC, FLAC, WebM | 10 MB |
| Company logo | JPEG, PNG, WebP, GIF, AVIF | 5 MB |
| Marketplace photo | JPEG, PNG, WebP, GIF, AVIF | 10 MB |
| Chat attachment | JPEG, PNG, WebP, GIF, AVIF, MP4, WebM, OGG, MP3, WAV, FLAC, M4A, AAC | 25 MB |

Request limits are set in `application.properties`:

```properties
spring.servlet.multipart.max-file-size=100MB
spring.servlet.multipart.max-request-size=120MB
```

---

## Testing

Run the test suite:

```bash
./gradlew test
```

Run the application:

```bash
./gradlew bootRun
```

Build the executable jar:

```bash
./gradlew clean bootJar
```

---

## Docker

### Start PostgreSQL only

```bash
docker compose up -d
```

### Build and run the API image

The `Dockerfile` uses a multi-stage build with Java 21 and exposes port `10000`.

```bash
docker build -t khmer-social-api .
docker run --rm -p 10000:10000 \
  -e PORT=10000 \
  -e DB_URL="jdbc:postgresql://host.docker.internal:5432/social" \
  -e DB_USER="vira" \
  -e DB_PASSWORD="vira" \
  -e JWT_SECRET="your-base64url-secret" \
  -e CLOUD_NAME="your-cloud-name" \
  -e API_KEY="your-api-key" \
  -e API_SECRET="your-api-secret" \
  khmer-social-api
```

Then open `http://localhost:10000/api/v1/health`.
