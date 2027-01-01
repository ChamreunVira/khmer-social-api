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
- **Chats:** one-to-one direct chats between any two users, marketplace customer-seller chats tied to a listing, text or media messages, read receipts, unread counts, and real-time delivery over WebSocket.
- **Notifications:** notification list, unread count, mark read, mark all read, and Web Push subscription storage.
- **Real-time:** STOMP WebSocket notifications for friend requests, accepted requests, friends' new posts, and new chat messages.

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
| `tbl_user` | `tbl_notification` | One user can be recipient or actor in many notifications |
| `tbl_user` | `tbl_push_subscription` | One user has many push subscriptions |
| `tbl_post` | `tbl_comment` | One post has many comments |
| `tbl_post` | `tbl_like` | One post has many likes |
| `tbl_post` | `tbl_post_images` | One post has many image URLs (ordered) |
| `tbl_marketplace_listing` | `tbl_marketplace_listing_image` | One listing has many image URLs (ordered) |
| `tbl_marketplace_listing` | `tbl_chat_conversation` | One listing can be the optional context of many customer-seller chats |
| `tbl_chat_conversation` | `tbl_chat_message` | One conversation has many messages |

> `tbl_notification.reference_id` is a soft reference. Its meaning depends on `type`: a post ID, a friend request ID, or a user ID.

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
| `PORT` | No | Server port (default `8080`) |

Generate a suitable JWT secret:

```bash
openssl rand -base64 48 | tr '+/' '-_' | tr -d '='
```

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

Message responses include `type` (`TEXT`, `IMAGE`, `AUDIO`, `VIDEO`), optional attachment fields, `isRead`, and `readAt`.
Conversation responses include the other participant, `otherParticipantOnline`, `otherParticipantLastSeenAt`, an optional listing summary, the last message preview/time, and the current user's `unreadCount`.

### Notifications

| Method | Path | Description |
|---|---|---|
| `GET` | `/notifications?page=0&size=20` | List current user's notifications |
| `GET` | `/notifications/unread-count` | Get unread notification count |
| `PATCH` | `/notifications/{id}/read` | Mark one notification as read |
| `PATCH` | `/notifications/read-all` | Mark all notifications as read |
| `POST` | `/notifications/push/subscribe` | Save a Web Push subscription |
| `DELETE` | `/notifications/push/unsubscribe` | Remove a Web Push subscription |

### Health

| Method | Path | Description |
|---|---|---|
| `GET` | `/health` | Public health check — Public |

---

## Real-time Notifications

The server sends notifications over STOMP WebSocket.

- **WebSocket endpoint:** `ws://localhost:8080/api/v1/ws`
- **Subscribe to:** `/user/queue/notifications` for notifications, `/user/queue/messages` for chat messages, and `/user/queue/chat-events` for presence and read-receipt events
- **Connect header:** `Authorization: Bearer <token>`

When these actions happen, an async event listener creates a notification and pushes it to the recipient in real time:

| Action | Notification type |
|---|---|
| Someone sends you a friend request | `FRIEND_REQUEST` |
| Someone accepts your friend request | `FRIEND_ACCEPTED` |
| A friend publishes a new post | `FRIEND_POST` |
| Someone sends you a chat message | `CHAT_MESSAGE` (reference ID is the conversation ID) |

Chat messages are sent with the REST endpoint above. After a message is saved, the server pushes the `ChatMessageResponse` payload to `/user/queue/messages` for both participants in real time. A `CHAT_MESSAGE` notification is also created for the recipient.

Online presence and read receipts are pushed to `/user/queue/chat-events`:

- `PRESENCE` events (`userId`, `online`, `lastSeenAt`) are sent to conversation partners when a user's WebSocket session connects or disconnects. Multiple sessions per user are tracked so a user only appears offline after their last session closes.
- `READ_RECEIPT` events (`conversationId`, `readerId`, `readAt`, `messageIds`) are sent to the other participant when `PATCH /chats/conversations/{id}/read` marks unread messages as read.

Notifications are saved in `tbl_notification`, so the client can also fetch them later with the REST endpoints above. Chat messages are persisted in `tbl_chat_message`.

> Push subscriptions (`tbl_push_subscription`) are stored for later use. This backend does not send Web Push messages to browser push services yet; real-time delivery currently uses WebSocket.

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
