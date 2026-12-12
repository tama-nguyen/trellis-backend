# TL-7 — Tài khoản người học, dữ liệu học trên server, tiến độ và ôn tập cho khu học video

Jira: [TL-7](https://tama-nguyen.atlassian.net/browse/TL-7) (epic, **To Do** khi đọc lại 2026-12-11).
Liên quan: [TL-155](https://tama-nguyen.atlassian.net/browse/TL-155) (trang đăng nhập web, To Do),
[TL-114](https://tama-nguyen.atlassian.net/browse/TL-114) (nối UI đăng nhập native với API phiên, In Progress),
[TL-112](https://tama-nguyen.atlassian.net/browse/TL-112) (đối chiếu xác thực native, In Progress),
[TL-13](https://tama-nguyen.atlassian.net/browse/TL-13) (đăng nhập qua Keycloak, To Do),
[TL-9](https://tama-nguyen.atlassian.net/browse/TL-9) (epic luyện tập, cá nhân hoá, phân tích),
[TL-58](https://tama-nguyen.atlassian.net/browse/TL-58) / [TL-59](https://tama-nguyen.atlassian.net/browse/TL-59) (phát âm).

Trạng thái: **plan, chưa triển khai, chờ owner quyết các câu hỏi ở §9.** Không đổi Jira, không tạo ticket.

Thứ tự đã được owner duyệt: (1) đăng nhập cho khu học video → (2) dữ liệu học lên backend →
(3) tiến độ → (4) ôn tập ngắt quãng (SRS); sau đó các việc tuỳ chọn ở §8.

Kiến trúc hiện tại: [solution-video-transcripts-and-translations.md](solution-video-transcripts-and-translations.md).
Plan cũ: [plan-youtube-transcript-shadowing.md](plan-youtube-transcript-shadowing.md),
[plan-tab-listening-asr.md](plan-tab-listening-asr.md). Quy tắc chung: `AGENTS.md`, ADR 0002/0003/0004/0005.

## 0. Baseline đã kiểm chứng (2026-12-11)

| Repo | Branch / commit đã đọc |
| --- | --- |
| trellis-backend | worktree `trellis-backend-tl7`, `feat/TL-7-video-transcripts` @ `94790b0` |
| trellis-web | video: `feat/TL-7-video-study-mock` @ `27d1c5b`; auth: `feat/TL-155-auth-pages` @ `610fb6a` |
| trellis-ai | `feat/TL-7-video-transcript-worker` @ `5751642` |

### 0.1 Hiện trạng liên quan (đọc từ code, không từ plan cũ)

| Khu vực | Hiện trạng | Hệ quả |
| --- | --- | --- |
| `VideoTranscriptController` | `POST /api/video-transcripts`, `GET /{id}`, `PUT/GET /{id}/translations/{language}` là `@PublicEndpoint`; `PUT /{id}/result` cần `video-transcript:record` | Pha 1 bỏ `@PublicEndpoint` ở 4 endpoint; `/result` giữ nguyên |
| `VideoPracticeController` | `POST /api/video-practice/answers` `@PublicEndpoint`, rate limit theo `ClientAddress` | Pha 1 bỏ public, khoá rate limit theo actor |
| `RecordPracticeAnswerRequest` | có `userId`, `learnerKey` do client gửi | Pha 1 xoá hai trường (thay đổi contract) |
| `PracticeLearners` | lấy `user_id` từ `Actor.UserActor` **chỉ khi** `IdentityOrigin.NATIVE`; dev nhận `userId` client gửi khi `trellis.video.practice.accept-client-user-id=true` (`config/video.yml`, `application-dev.yml` bật) | Người dùng OIDC (TL-13) hiện bị coi là ẩn danh. Pha 1 xoá cờ và nhánh client user id |
| `video_practice_answer` (migration `006`) | `user_id BIGINT` (chỉ native), `learner_key UUID`, CHECK ít nhất một; index `(user_id, answered_at DESC)` và `(learner_key, answered_at DESC)` có điều kiện; không có `study_date` | Khoá chủ sở hữu phải quyết lại (Q1); tiến độ cần index theo video |
| Cờ backend `videoTranscripts` | `application.yml` mặc định `false`, chỉ `application-dev.yml` bật; owner `learning`, sunset `2027-06-30` | **Ngoài dev chưa môi trường nào có dữ liệu ẩn danh** (trừ khi ai đó đặt `TRELLIS_FEATURE_VIDEO_TRANSCRIPTS=true`) — xem §0.2 |
| Rate limit (`config/rate-limit.yml`) | `video-transcript-request` 10/PT1M, `video-transcript-translation` 20/PT1M, `video-practice-answer` 60/PT1M, đều theo IP | Đổi sang theo actor (mặc định của `@RateLimited`) |
| Quyền | `VideoPermissions.RECORD = video-transcript:record` (role `transcript-worker`, migration `004`). Role `learner` (`0193a5c0-0001-7000-8000-000000000002`) là `trellis.identity.default-role`, hiện chỉ có `course:read` | Thêm quyền `video-study:use` cho `learner` |
| Định danh | Native: `users.id BIGINT`, phiên opaque `user_session` (ADR 0003); OIDC: `OidcPrincipalIdEncoder` → `oidc-user:<sha256>` không có dòng `users`. `course.owner_id` là `VARCHAR(200)` chứa `Actor.id()` | Có tiền lệ khoá theo actor id chuỗi |
| Múi giờ | Không có ở `users`, không có ở `RequestContext` (chỉ `locale`, `requestTime`) | Tiến độ/streak cần nơi lưu múi giờ người học (§4) |
| Kiến trúc module | `trellis-learning-content` không được phụ thuộc `trellis-identity` (ArchUnit); không có event "đăng nhập" | Việc gắn dữ liệu ẩn danh phải là API riêng do web gọi sau khi đăng nhập |
| Web route | `src/app/[locale]/(video-study)/video/page.tsx`, `video/[videoId]/page.tsx`, ngoài `(protected)`; `VideoFocusShell` không dùng layout vì bundle budget | Pha 1 chuyển vào `(protected)/(video-study)/…`, URL `/video` giữ nguyên |
| Web auth | `(protected)/layout.tsx` bọc `RequireAuth` (guard phía client); token trong localStorage (`auth.session.ts`, key `trellis.session`); `setTokens(null)` chỉ xoá cache React Query; `LoginForm.tsx` hiện chỉ có form email + mật khẩu (chưa có nút Google) | Dữ liệu video trong IndexedDB/localStorage **không bị xoá khi đăng xuất** và không tách theo user; cần đọc cấu hình phương thức đăng nhập từ `GET /api/app-config` trước khi đăng nhập |
| Admin Settings (web) | `/admin-preview/settings` (`AdminSettingsPage.tsx`, `adminWorkspace.{constants,types,fixtures,preview}.ts`, `WorkspaceActionDialog.tsx`) đã có mô hình `PlatformSetting` (`SETTING_KINDS.BOOLEAN` dùng `Switch`, `expectedRevision`, `reason`, `history`, `audit`, rollback) và `/admin-preview/settings/maintenance` có `MaintenanceAdminLogin.tsx`; `/admin` thật hiện mới là placeholder (`notification:manage`) | Đã có sẵn khung UI & quy ước Admin Settings (TL-124), chưa có cài đặt phương thức đăng nhập (mật khẩu / Google) và chưa nối API backend |
| Web dữ liệu cục bộ | IndexedDB `trellis-video-study` v2: `capturedTranscripts` (khoá `videoId`), `savedSentences` (khoá `<videoId>:<startMs>`); localStorage `trellis.videoStudy.recentVideos` (tối đa 12), `trellis.videoStudy.learnerKey` | Nguồn cần nhập lên server ở Pha 2 |
| Từ đã lưu, ghi chú | **Chỉ trong bộ nhớ** (`useVideoStudySession`, `useReducer`), mất khi tải lại trang; từ khử trùng theo `(lower(word), startMs)` | Không có gì để di chuyển; Pha 2 lưu thẳng lên server |
| Dev mock user | `practice/mockLearner.ts` gửi `MOCK_PRACTICE_USER_ID = "1"` = `reader@example.test` (seed `identity/002-dev-users.sql`) | Câu trả lời dev đang bị gắn nhầm vào reader; dọn dữ liệu dev ở Pha 1 |
| Cờ web | `videoStudy` = `process.env.NODE_ENV !== "production"` (`shared/lib/featureFlags.ts`) | Sản phẩm chưa mở ở production |
| Worker (trellis-ai) | chỉ gọi `PUT /api/video-transcripts/{id}/result` (`sink.py`) | Không bị ảnh hưởng khi bỏ public; chỉ cần làm mới SDK sinh ra |
| Test | Không có test nào cho feature video trong `trellis-app/src/test` | Theo T5: không thêm test feature trừ khi owner yêu cầu |

### 0.2 Những điểm code mâu thuẫn với giả định

1. **Dữ liệu `learnerKey` trên server gần như chỉ có ở dev.** Cờ `videoTranscripts` tắt mặc định, nên
   production/staging không có câu trả lời ẩn danh (cần owner xác nhận không môi trường nào bật cờ).
   Việc "chuyển dữ liệu ẩn danh sang tài khoản" chủ yếu là **dữ liệu trong trình duyệt**, không phải
   bảng `video_practice_answer`.
2. Ở dev, câu trả lời mang **cả** `user_id = 1` lẫn `learner_key`; gắn theo `learnerKey` sẽ không đụng
   các dòng này (đã có user), nhưng chúng thuộc sai người (`reader@example.test`).
3. **Từ đã lưu và ghi chú không nằm ở IndexedDB/localStorage** mà chỉ trong bộ nhớ.
4. `capturedTranscripts.ts` ghi "owner chọn không gửi lên backend, người học khác tự làm lại", trong khi
   plan-tab-listening ghi "bước 2, khi có đăng nhập: lưu bản chép lời Whisper". Hai câu này khác nhau ở
   chỗ **riêng tư hay dùng chung** (Q4).
5. `video_practice_answer.user_id` là `BIGINT` native: người đăng nhập bằng Keycloak (TL-13) không có chỗ.
6. **TL-13 là "Sign in through Keycloak"**, không phải đăng nhập native; đăng nhập native web là TL-114/TL-155.
   **TL-140 là "Instructor assessment delivery and exam operations"** (epic TL-5), không phải "giao bài từ
   video/lớp học". Hai liên kết này cần owner chỉnh lại khi tách ticket.
7. Comment trong `VideoTranscriptController` và `application.yml` nói "bỏ cờ `videoTranscripts` khi có
   login". Plan này đề nghị **giữ cờ làm cờ phát hành** tới khi GA (Q8), chỉ sửa comment.

## 1. Quyết định thiết kế xuyên suốt

| # | Quyết định đề xuất | Lý do |
| --- | --- | --- |
| X1 | Mọi dữ liệu học thuộc về một **`video_learner`** (khoá thay thế `BIGINT`), ánh xạ 1–1 với `Actor.id()` (`subject VARCHAR(200)`: id native dạng thập phân hoặc `oidc-user:…`) | Chạy được cho cả native và OIDC (cùng cách `course.owner_id`), nhưng các bảng lớn chỉ mang một `BIGINT`; là nơi lưu múi giờ và cài đặt SRS mà module không được ghi vào `users` |
| X2 | Server là nguồn sự thật sau khi đăng nhập; web **online-first** (React Query + cập nhật lạc quan), IndexedDB chỉ còn dùng cho lần nhập một lần | Tránh đồng bộ hai chiều và xung đột offline (Q5) |
| X3 | Mọi lệnh tạo dùng **khoá tự nhiên** (`ON CONFLICT DO NOTHING/UPDATE`) hoặc `Idempotency-Key` (`@Idempotent`) | Bấm lặp, gửi lại khi mạng chập chờn, nhập lại đều vô hại |
| X4 | Đọc tài nguyên của người khác trả **404**, không 403: mọi truy vấn có `learner_id = :me` trong `WHERE` | Theo quy ước course/notification |
| X5 | Không khoá ngoại giữa aggregate (ADR 0004), SQL native, `JdbcClient` cho keyset page | `AGENTS.md` |
| X6 | Không thêm Gradle module: tất cả nằm trong feature `video` của `trellis-learning-content` (T26) | Cùng vòng đời nội dung học video |
| X7 | Không phát event mới ở Pha 1–4 | Không có consumer; thêm khi trellis-ai cần cá nhân hoá |

Package (T16/T17, feature `video`): use case mới dưới `application/video/usecase/{identifying,collecting,progress,reviewing,importing}`;
collaborator dùng chung trong `application/video/support` (`VideoLearners` thay `PracticeLearners`);
port trong `application/video/port`; domain thuần trong `domain/video/{model,value,policy}` (FSRS ở
`domain/video/policy`); JPA/JdbcClient trong `infrastructure/persistence`; controller trong `web/rest`
với DTO dưới `web/rest/dto/<capability>/`.

Thứ tự AOP trên use case (theo bảng T8): `@RequiresFeature` → `@RequiresPermission(VideoPermissions.STUDY)`
→ `@Idempotent` (nếu có) → `@Transactional` → `@Audited` (chỉ việc gắn dữ liệu, Q3) → `@Observed`.
`@RateLimited` đặt trên method controller.

## 2. Pha 1 — Đăng nhập cho khu học video

### Mục tiêu
`/video` và `/video/[videoId]` chỉ dùng được khi đã đăng nhập; mọi API video lấy người học từ phiên;
xoá `@PublicEndpoint`, `learnerKey`, `userId` giả và `accept-client-user-id`; gắn câu trả lời ẩn danh
còn lại vào tài khoản một lần, có kiểm soát.

### Backend (`trellis-learning-content`, `trellis-app`)

| Thay đổi | Chi tiết |
| --- | --- |
| Quyền mới | `VideoPermissions.STUDY = "video-study:use"` trong `@PermissionCatalog VideoPermissions`; cấp cho role `learner` (và `platform-admin`) bằng changeset `008` |
| Bỏ public | Xoá `@PublicEndpoint` ở `requestTranscript`, `getTranscript`, `saveTranslation`, `getTranslation` (`VideoTranscriptController`) và `recordAnswer` (`VideoPracticeController`). Thêm `@RequiresPermission(VideoPermissions.STUDY)` vào `RequestVideoTranscriptUseCase`, `GetVideoTranscriptUseCase`, `SaveTranscriptTranslationUseCase`, `GetTranscriptTranslationUseCase`, `RecordPracticeAnswerUseCase` |
| Đọc cache dùng chung | Transcript và bản dịch vẫn **dùng chung** giữa người học (không có chủ sở hữu), nhưng cần đăng nhập để đọc (Q2) |
| Rate limit | Bỏ `key = "#address.value()"` và tham số `ClientAddress` → mặc định theo actor. Giữ tên policy, sửa comment trong `rate-limit.yml`. `ClientAddress` (platform-web) giữ lại cho chỗ khác |
| `VideoLearners` (support) | Thay `PracticeLearners`: `resolve(ctx)` → tìm hoặc tạo `video_learner` theo `Actor.id()` của `UserActor` (native hoặc OIDC); `ServiceActor`/anonymous → `ForbiddenException`. Tạo bằng `INSERT … ON CONFLICT (subject) DO NOTHING` rồi `SELECT` (an toàn khi hai request đầu tiên chạy song song) |
| DTO | `RecordPracticeAnswerRequest`/`Command`: xoá `userId`, `learnerKey`. Use case ghi `learner_id` và `study_date` (§4) |
| Cấu hình | Xoá `trellis.video.practice.accept-client-user-id` khỏi `config/video.yml`, `application-dev.yml` và phân loại trong `SensitiveProperties` (`ConfigClassificationTest` sẽ bắt nếu sót) |
| Gắn dữ liệu ẩn danh | `ClaimLearnerKeyUseCase` + `POST /api/video-study/learner-key-claims` (xem §2.1) |
| Ghi nhận người gửi bản dịch | Cột `contributed_by_learner_id` trong `video_transcript_translation` (changeset `009`) để kiểm duyệt/khoá sau này |
| Lỗi | `VideoErrorCode` thêm `VIDEO_LEARNER_REQUIRED` (actor không phải user) |

Endpoint sau Pha 1:

| Endpoint | Ai gọi | Bảo vệ |
| --- | --- | --- |
| `POST /api/video-transcripts` | người học | `video-study:use`, flag, rate limit theo actor 10/PT1M |
| `GET /api/video-transcripts/{id}` | người học | `video-study:use` |
| `PUT /api/video-transcripts/{id}/result` | worker | `video-transcript:record` (không đổi) |
| `PUT/GET /api/video-transcripts/{id}/translations/{language}` | người học | `video-study:use`, PUT rate limit 20/PT1M theo actor |
| `POST /api/video-practice/answers` | người học | `video-study:use`, 60/PT1M theo actor |
| `POST /api/video-study/learner-key-claims` | người học | `video-study:use`, policy mới `video-learner-key-claim` 5/PT1H theo actor |
| `GET /api/video-study/me` | người học | trả `{learnerId, timeZone, dailyNewLimit, dailyReviewLimit}`; tạo `video_learner` nếu chưa có |
| `PUT /api/video-study/me/settings` | người học | đổi múi giờ (IANA, kiểm bằng `ZoneId.of`) và giới hạn SRS |

### Dữ liệu — migration

**`learning-content/007-video-learner.sql`**

```sql
CREATE SEQUENCE video_learner_id_seq INCREMENT BY 1;
CREATE TABLE video_learner (
    id                 BIGINT DEFAULT nextval('video_learner_id_seq') PRIMARY KEY,
    subject            VARCHAR(200) NOT NULL,          -- Actor.id(): native decimal id or oidc-user:<sha256>
    time_zone          VARCHAR(64)  NOT NULL,          -- IANA, validated by ZoneId in the application
    daily_new_limit    INTEGER      NOT NULL DEFAULT 20,
    daily_review_limit INTEGER      NOT NULL DEFAULT 200,
    current_streak     INTEGER      NOT NULL DEFAULT 0, -- maintained in Phase 3
    longest_streak     INTEGER      NOT NULL DEFAULT 0,
    last_study_date    DATE,
    created_at         TIMESTAMPTZ  NOT NULL,
    updated_at         TIMESTAMPTZ  NOT NULL,
    version            BIGINT       NOT NULL,
    CONSTRAINT uq_video_learner_subject UNIQUE (subject),
    CONSTRAINT ck_video_learner_limits CHECK (daily_new_limit BETWEEN 0 AND 500 AND daily_review_limit BETWEEN 0 AND 2000),
    CONSTRAINT ck_video_learner_streaks CHECK (current_streak >= 0 AND longest_streak >= current_streak)
);
ALTER TABLE video_practice_answer ADD COLUMN learner_id BIGINT;
ALTER TABLE video_practice_answer ADD COLUMN study_date DATE;
-- backfill: one video_learner per distinct native user_id (subject = user_id::text, time_zone 'UTC'),
-- then learner_id and study_date (answered_at AT TIME ZONE 'UTC') for rows that have a user_id.
CREATE INDEX ix_video_practice_answer_learner ON video_practice_answer (learner_id, answered_at DESC, id DESC)
    WHERE learner_id IS NOT NULL;
CREATE INDEX ix_video_practice_answer_learner_video
    ON video_practice_answer (learner_id, youtube_video_id, answered_at DESC) WHERE learner_id IS NOT NULL;
```

Index: thứ nhất cho lịch sử/keyset (`id` làm tie-breaker); thứ hai cho màn tiến độ theo video (Pha 3).
Bảng hiện rất nhỏ nên `CREATE INDEX` thường trong changeset là đủ; ghi chú trong changeset rằng một
bảng lớn sẽ cần `CONCURRENTLY` ngoài transaction. CHECK `ck_video_practice_answer_learner` giữ nguyên
trong giai đoạn chuyển tiếp; thêm `ck_video_practice_answer_owner CHECK (learner_id IS NOT NULL OR learner_key IS NOT NULL)`
dạng `NOT VALID` rồi `VALIDATE`.

**`008-video-study-roles.sql`**: `role_permission` (`learner`, `video-study:use`), (`platform-admin`, `video-study:use`); `ON CONFLICT DO NOTHING`.

**`009-video-learner-key-claim.sql`**: bảng `video_learner_key_claim (learner_key UUID PRIMARY KEY, learner_id BIGINT NOT NULL, claimed_at TIMESTAMPTZ NOT NULL, answer_count INTEGER NOT NULL)`;
`ALTER TABLE video_transcript_translation ADD COLUMN contributed_by_learner_id BIGINT` (NULL cho dữ liệu cũ).

**Thu gọn sau (changeset riêng, Pha 2 hoặc khi hết cửa sổ gắn dữ liệu):** xoá các dòng chỉ có
`learner_key` chưa được gắn, `learner_id SET NOT NULL`, bỏ `user_id`, `learner_key`, hai index cũ và
CHECK cũ. Dữ liệu dev `user_id = 1` do mock: xoá bằng changeset trong `db.changelog-dev.yaml` hoặc reset
DB dev (Q3).

### 2.1 Gắn dữ liệu của `learnerKey` vào tài khoản

> **Đã bỏ (owner chốt Q3 = B, 2026-12-11).** Không làm API gắn; khi phát hành Pha 1 xoá các dòng ẩn danh và reset DB dev. Phần dưới giữ lại để tham khảo nếu sau này cần.

Luồng: sau khi đăng nhập, nếu localStorage còn `trellis.videoStudy.learnerKey`, web gọi
`POST /api/video-study/learner-key-claims {learnerKey}` một lần rồi xoá key (kể cả khi kết quả là 0 dòng).

Quy tắc trong `ClaimLearnerKeyUseCase` (một transaction):
1. `INSERT INTO video_learner_key_claim … ON CONFLICT (learner_key) DO NOTHING` — **ai gắn trước thì giữ**;
   nếu key đã được gắn (kể cả bởi chính mình) thì không làm gì.
2. `UPDATE video_practice_answer SET learner_id = :me, study_date = … WHERE learner_key = :key AND learner_id IS NULL AND user_id IS NULL AND answered_at >= :windowStart`.
3. Lưu `answer_count`; `@Audited` hành động `video.learner-key.claimed`.
4. Luôn trả `204` cùng hình dạng, để không thành "máy dò" key nào tồn tại.

Rủi ro lạm dụng và cách chặn:

| Rủi ro | Chặn |
| --- | --- |
| Ai đó biết key của trình duyệt khác (máy dùng chung, extension, XSS) và gắn câu trả lời của người kia vào mình | Key là UUID ngẫu nhiên 122 bit, chỉ đọc được trong cùng origin; chỉ gắn dòng chưa có chủ; cửa sổ thời gian (`trellis.video.study.claim-window`, đề xuất P30D tính từ ngày phát hành Pha 1); rate limit 5/PT1H; audit. Giá trị dữ liệu thấp (câu trả lời luyện tập) |
| Kẻ xấu gắn trước key của nạn nhân để nạn nhân mất lịch sử | Hệ quả: mất lịch sử luyện tập trước khi đăng nhập; chấp nhận được. Có audit để hỗ trợ khôi phục bằng tay |
| Đoán key hàng loạt | Không khả thi với UUIDv4 + rate limit; phản hồi giống nhau |
| Dòng dev `user_id = 1` | Bị loại bởi `user_id IS NULL` |

Vì §0.2(1), phương án rẻ hơn là **bỏ hẳn bước gắn** và xoá dữ liệu ẩn danh (Q3).

### Web (`trellis-web`)

| Thay đổi | Chi tiết |
| --- | --- |
| Route | Chuyển `src/app/[locale]/(video-study)/…` thành `src/app/[locale]/(protected)/(video-study)/video/…`; URL vẫn `/video`. `(protected)/layout.tsx` đã có `RequireAuth` (chuyển về login với `redirect`). Chạy `npm run build && npm run budget:check` vì route đổi nhóm layout |
| Xoá | `practice/mockLearner.ts`; `userId`, `learnerKey` khỏi body ở `usePracticeAnswers.ts` |
| Gắn key | `practice/learnerKey.ts` đổi thành `claimLearnerKey()` chạy một lần sau khi `useMe()` có dữ liệu; mutation `useClaimLearnerKey` trong `entities/learning/videoStudy/videoStudy.queries.ts` |
| Dọn khi đăng xuất | Khi `setTokens(null)`: xoá `trellis.videoStudy.*` trong localStorage và `indexedDB.deleteDatabase("trellis-video-study")` sau khi đã nhập (Pha 2). Cần một hook đăng xuất trong `entities/auth` mà feature video đăng ký (không để `entities` import `features`) |
| Header | `VideoFocusHeader` thêm `AuthMenu` (tài khoản, đăng xuất) |
| Quyền | `PERMISSIONS.VIDEO_STUDY_USE`; `RequirePermission` hiện màn "không có quyền" thay vì lỗi API |
| Mock | `mocks/video.handlers.ts` dùng `guard(request, path, PERMISSIONS.VIDEO_STUDY_USE)` cho mọi route video; `mocks/auth.seed.ts` cấp quyền cho member và admin; thêm handler claim |
| Lỗi | 401 → `http.ts` đã refresh/đưa về login; 403 thiếu quyền → `RequirePermission` |

### 2.2 Cấu hình phương thức đăng nhập trong Admin Settings (Mật khẩu & Google)

Bổ sung điều khiển bật/tắt hai cơ chế đăng nhập ở màn **Admin Settings** để quản trị viên quyết định người dùng được đăng nhập bằng:
1. **Tài khoản & mật khẩu** (native email + password)
2. **Google** (OAuth2 / OIDC)

#### Hiện trạng & nguyên tắc an toàn
- `trellis-web` đã có khung Admin Settings tại `/admin-preview/settings` (`AdminSettingsPage.tsx`, `adminWorkspace`, `WorkspaceActionDialog.tsx` hỗ trợ `SETTING_KINDS.BOOLEAN` với `Switch`, nhập lý do bắt buộc, kiểm soát xung đột `expectedRevision`, lịch sử phiên bản, rollback và audit log).
- **Không chỉ ẩn nút trên UI**: backend phải từ chối mọi yêu cầu đăng nhập theo phương thức đang tắt (đúng nguyên tắc phân quyền ở server).
- **Chống tự khoá (anti-lockout)**:
  - **Không cho phép tắt cả hai phương thức cùng lúc** (ít nhất một phương thức phải bật; kiểm tra ở cả UI lẫn backend).
  - **Không cho bật Google khi backend chưa cấu hình nhà cung cấp Google** (thiếu client ID/issuer hợp lệ → trả lỗi rõ ràng ở backend và khoá/cảnh báo ở UI).
  - **Cảnh báo tác động khi tắt mật khẩu**: ghi rõ ảnh hưởng tới luồng đăng ký/quên mật khẩu native và màn đăng nhập khôi phục (`MaintenanceAdminLogin.tsx` hiện chỉ dùng email/mật khẩu), tránh tình huống admin mất lối vào.

#### Backend (`trellis-identity`, `trellis-app`)

| Thay đổi | Chi tiết |
| --- | --- |
| Lưu cấu hình | Bảng `auth_method_setting` (hoặc `platform_setting` trong `trellis-identity` / platform config): lưu trạng thái `password_login_enabled` (mặc định `true`), `google_login_enabled` (mặc định `false`), `updated_at`, `updated_by`, `version` (optimistic locking) + lịch sử thay đổi để khớp UI lịch sử/rollback |
| Quyền Admin | `settings:read` và `settings:write` (khớp `CAPABILITIES.SETTINGS_READ` / `CAPABILITIES.SETTINGS_WRITE` của Admin UI; cấp cho `platform-admin`) |
| Endpoint công khai (trước khi đăng nhập) | Mở rộng `GET /api/app-config` trả thêm `authMethods: { password: boolean, google: boolean }` (anonymous, cache ngắn, không lộ secret/client config nội bộ) |
| Endpoint Admin | `GET /api/admin/settings/auth-methods` (trả giá trị hiện tại, mặc định an toàn, `googleConfigured: boolean`, `revision`, lịch sử); `PUT /api/admin/settings/auth-methods` (`If-Match` / `expectedRevision`, bắt buộc `reason`, `@Audited` hành động `auth.methods.updated`). Từ chối `422` (`AUTH_LAST_METHOD_REQUIRED`) nếu cả hai đều `false`, và `422` (`AUTH_PROVIDER_NOT_CONFIGURED`) nếu bật Google khi chưa cấu hình |
| Chặn ở tầng xác thực | Khi `password = false`: `POST /api/auth/login` (và các luồng mật khẩu liên quan theo Q12) trả `403` `AUTH_METHOD_DISABLED`. Khi `google = false`: khởi tạo/callback đăng nhập Google trả `403` `AUTH_METHOD_DISABLED` |
| Chống khoá (đã triển khai) | `trellis.identity.google-idp-configured` (`TRELLIS_IDENTITY_GOOGLE_IDP_CONFIGURED`, mặc định `false`) phải bật thì mới bật được Google (kèm có nguồn khoá JWT), nên không thể tắt mật khẩu để chuyển sang một phương thức chưa chạy. `trellis.identity.break-glass-emails` (`TRELLIS_IDENTITY_BREAK_GLASS_EMAILS`, phân tách bằng dấu phẩy) là danh sách email vẫn đăng nhập được bằng mật khẩu khi mật khẩu đang tắt; register/forgot/reset vẫn bị khoá. Với `google = false`, token Keycloak vẫn hợp lệ ở backend (Keycloak tự quyết Google IdP); chỉ phương thức mật khẩu được backend chặn trực tiếp |
| Tích hợp Google | Dùng **Google IdP qua Keycloak OIDC** (gắn TL-13, `kc_idp_hint=google` để chuyển thẳng sang Google; `Actor.id()` dạng `oidc-user:<sha256>` đã khớp X1; đã chốt ở Q12) |

#### Web (`trellis-web`)

| Thay đổi | Chi tiết |
| --- | --- |
| Admin Settings UI | Trong `adminWorkspace` (`SETTING_IDS`: thêm `AUTH_PASSWORD_LOGIN`, `AUTH_GOOGLE_LOGIN` với `SETTING_KINDS.BOOLEAN`, `isFlag: false`) và `AdminSettingsPage.tsx` (cả `/admin-preview/settings` lẫn đường nối lên `/admin/settings` thật khi mở): hiển thị 2 toggle bật/tắt cơ chế đăng nhập **Tài khoản & mật khẩu** và **Google** kèm trạng thái cấu hình, mô tả tác động người dùng (`docs/guide/admin-ui-content.md`), nhập lý do, `expectedRevision`, lịch sử & rollback. Chặn lưu nếu tắt cả hai (hiện lỗi rõ ràng) |
| Đọc cấu hình trước đăng nhập | Mở rộng `AppConfig` trong `shared/lib/featureFlags.ts` (hoặc `entities/auth/authConfig`) đọc `authMethods` từ `GET /api/app-config` với safe default `{ password: true, google: false }`; cập nhật `mocks/config.handlers.ts` |
| Màn đăng nhập (`LoginForm.tsx`) | Render theo `authMethods`: chỉ hiện form email/mật khẩu (và link đăng ký/quên mật khẩu tương ứng) khi `password = true`; chỉ hiện nút "Tiếp tục với Google" khi `google = true`; map mã lỗi `AUTH_METHOD_DISABLED` trong `AUTH_ERROR_MESSAGES` (đủ 3 locale `vi`, `en`, `zh`) |
| Mock & Preview | Trong `adminWorkspace.preview.ts` thêm luật kiểm tra không cho tắt cả hai phương thức đăng nhập (`WORKSPACE_ERRORS`); đồng bộ mock `auth.handlers.ts` từ chối login khi phương thức tương ứng đang tắt |

### Contract
OpenAPI thay đổi (bỏ hai trường request, thêm endpoint, các endpoint cần bearer). Đây là **thay đổi
phá vỡ** cho client gọi ẩn danh → commit `feat(learning-content)!:` và mục trong `docs/how/breaking-changes.md`.
Các bước: `./gradlew :trellis-app:exportApiContracts` → `build-logic/scripts/contracts/generate.sh` (gói npm/python)
→ web `TRELLIS_BACKEND_DIR=… npm run contracts:generate && npm run contracts:check` → trellis-ai làm mới
`trellis_sdk/generated` theo bố cục mới (đổi import `client.py` → `GeneratedResources`, `sink.py`)
và `scripts/update-contracts-snapshot.sh`. Không có event mới.

### Phụ thuộc
- Web: TL-155 (trang đăng nhập) phải merge trước hoặc rebase cùng; TL-114 (phiên native) đã In Progress.
- Lưu token trong localStorage vẫn là mô hình hiện tại của mọi route `(protected)`; quyết định cookie
  HttpOnly của TL-112 **không chặn** pha này nhưng chặn production browser rollout (theo TL-112).
- OIDC (TL-13): backend sẵn sàng nhờ X1; web chưa có callback SSO.

### Rollout
Production chưa bật cờ, nên **không cần giai đoạn chạy song song ẩn danh + đăng nhập**: backend và web
phát hành cùng nhau dưới cờ `videoTranscripts` (backend) và `videoStudy` (web). Trước khi deploy:
xác nhận không môi trường nào đặt `TRELLIS_FEATURE_VIDEO_TRANSCRIPTS=true`.

### Tiêu chí chấp nhận
1. Mở `/video` khi chưa đăng nhập → trang đăng nhập, sau đó quay lại đúng URL (kể cả query `track`, `transcript`).
2. Gọi 5 endpoint người học không có bearer → 401; với user không có `video-study:use` → 403; `PUT /result` của worker vẫn chạy.
3. Câu trả lời mới có `learner_id` của phiên, không có `user_id`/`learner_key`; body có `userId` cũ bị bỏ qua.
4. `accept-client-user-id` không còn trong code, YAML, `SensitiveProperties`.
5. Gắn key: lần đầu gắn các dòng ẩn danh; gọi lại hoặc từ tài khoản khác → không đổi gì, cùng phản hồi 204; có bản ghi audit.
6. Đăng xuất → localStorage/IndexedDB của video bị xoá; người đăng nhập sau trên cùng trình duyệt không thấy dữ liệu cũ.
7. Người dùng OIDC (token Keycloak test) gọi được API và có `video_learner` với subject `oidc-user:…`.
8. Admin Settings hiển thị 2 toggle bật/tắt **Tài khoản & mật khẩu** và **Google**; bật/tắt cập nhật được `GET /api/app-config` và màn `/login` hiển thị đúng các phương thức đang bật; không cho tắt cả hai phương thức cùng lúc; backend trả `403 AUTH_METHOD_DISABLED` nếu client gọi trực tiếp vào phương thức đang tắt; thao tác đổi cấu hình có audit log.

### Ước lượng
Backend 2,5–3 ngày (cộng ~1,5–2 ngày cho bảng/API cấu hình phương thức đăng nhập & enforcement; chưa gồm triển khai Google OAuth nếu làm mới); web 2–2,5 ngày (cộng ~1–1,5 ngày cho Admin Settings toggles + `LoginForm` + i18n/mock); ai 0,5 ngày (làm mới SDK).

## 3. Pha 2 — Đưa dữ liệu học lên backend

### Mục tiêu
Câu đã lưu, từ đã lưu, ghi chú, video gần đây và bản chép lời của chế độ nghe nằm trên server, theo
tài khoản, dùng được trên mọi thiết bị; dữ liệu cũ trong trình duyệt được nhập một lần.

### Mô hình dữ liệu — `learning-content/010-video-study-items.sql`

| Bảng | Cột chính | Ràng buộc / index | Truy cập |
| --- | --- | --- | --- |
| `video_saved_sentence` | `id`, `learner_id`, `youtube_video_id VARCHAR(11)`, `language VARCHAR(35)`, `segment_start_ms`, `segment_end_ms`, `text VARCHAR(1000)`, `translation VARCHAR(2000) NULL`, `saved_at` | `UNIQUE (learner_id, youtube_video_id, segment_start_ms)` (khớp khoá web `<videoId>:<startMs>`); CHECK đoạn hợp lệ | Theo video (unique index phục vụ luôn); danh sách mọi câu: `ix (learner_id, saved_at DESC, id DESC)` |
| `video_saved_word` | `id`, `learner_id`, `youtube_video_id`, `language`, `word VARCHAR(100)`, `word_key VARCHAR(100)` (lower + NFC, do application tính), `meaning VARCHAR(500)`, `sentence VARCHAR(1000)`, `segment_start_ms`, `segment_end_ms`, `saved_at`, `updated_at`, `version` | `UNIQUE (learner_id, youtube_video_id, segment_start_ms, word_key)` (khớp luật khử trùng của web) | Theo video; sổ từ toàn bộ: `ix (learner_id, saved_at DESC, id DESC)` |
| `video_study_note` | `id`, `learner_id`, `youtube_video_id`, `at_ms`, `text VARCHAR(2000)`, `created_at`, `updated_at`, `version` | `ix (learner_id, youtube_video_id, at_ms)` | Theo video, theo mốc thời gian |
| `video_learner_video` (video gần đây + tóm tắt) | `learner_id`, `youtube_video_id`, `transcript_id NULL`, `track VARCHAR(16)` (`SERVER`/`LISTEN`), `language`, `title VARCHAR(500)`, `channel_name VARCHAR(300)`, `duration_seconds`, `sentence_count`, `first_opened_at`, `last_opened_at` | `PRIMARY KEY (learner_id, youtube_video_id)`; `ix (learner_id, last_opened_at DESC, youtube_video_id)` | Thư viện "video gần đây" keyset |
| `video_captured_transcript` | `id`, `learner_id`, `youtube_video_id`, `language`, `model VARCHAR(100)`, `segments JSONB`, `updated_at`, `version` | `UNIQUE (learner_id, youtube_video_id)` (web hiện một bản mỗi video); CHECK `jsonb_typeof = 'array'`; giới hạn như kết quả worker (10.000 segment, 1.000.000 ký tự) kiểm ở validator | Đọc theo video |

Tiêu đề trong `video_learner_video` là bản chụp (video chế độ nghe không có `video_source`); khi có
`transcript_id` thì view lấy tiêu đề mới nhất từ `video_source`. "Video gần đây" không còn giới hạn 12
ở server; màn hình lấy trang đầu. Lưu giữ: giữ đến khi người học xoá hoặc xoá tài khoản (chưa có luồng
xoá tài khoản — ghi vào §9 Q10).

### Use case và endpoint

| Capability | Use case | Endpoint |
| --- | --- | --- |
| collecting | `SaveSentenceUseCase` (upsert theo khoá tự nhiên), `RemoveSavedSentenceUseCase`, `ListSavedSentencesUseCase` | `PUT /api/video-study/saved-sentences/{videoId}/{startMs}` → 200; `DELETE …` → 204 (idempotent); `GET /api/video-study/saved-sentences?videoId=&first=&after=` |
| collecting | `SaveWordUseCase` (upsert theo khoá tự nhiên, trả id), `UpdateWordMeaningUseCase` (`If-Match`, `VersionETags`), `RemoveSavedWordUseCase`, `ListSavedWordsUseCase` | `POST /api/video-study/words` → 201/200; `PATCH /api/video-study/words/{id}`; `DELETE …/{id}`; `GET /api/video-study/words?videoId=&first=&after=` |
| collecting | `AddNoteUseCase` (`@Idempotent`, header `Idempotency-Key`), `EditNoteUseCase` (`If-Match`), `RemoveNoteUseCase`, `ListNotesUseCase` | `POST /api/video-study/notes`; `PUT/DELETE /api/video-study/notes/{id}`; `GET /api/video-study/notes?videoId=` |
| collecting | `RecordVideoOpenedUseCase` (upsert `last_opened_at`), `ListRecentVideosUseCase` | `PUT /api/video-study/videos/{videoId}` (gọi khi mở video, debounce); `GET /api/video-study/videos?first=&after=` |
| collecting | `SaveCapturedTranscriptUseCase` (upsert, `version`), `GetCapturedTranscriptUseCase`, `RemoveCapturedTranscriptUseCase` | `PUT/GET/DELETE /api/video-study/captured-transcripts/{videoId}`; rate limit `video-captured-transcript` 20/PT1M |
| importing | `ImportBrowserStudyDataUseCase` (`@Idempotent`) | `POST /api/video-study/imports` (§3.1) |

Id trả về là chuỗi thập phân (`EntityIds`). Đọc/sửa/xoá theo id luôn có `AND learner_id = :me` → không
thấy thì 404 (`VideoErrorCode.SAVED_WORD_NOT_FOUND`, `NOTE_NOT_FOUND`).

### Đồng thời và idempotency
- Lưu trùng (bấm hai lần, hai tab): khoá tự nhiên + `ON CONFLICT DO UPDATE` cho câu/từ/video; `Idempotency-Key` cho ghi chú (không có khoá tự nhiên).
- Sửa ghi chú/nghĩa từ từ hai tab: `version` + `If-Match`; xung đột → 412, web tải lại và hỏi người học.
- Bản chép lời: chế độ nghe có thể lưu nhiều lần trong một buổi; web debounce và gửi `version` đã đọc, server `UPDATE … WHERE version = :v`; xung đột → 412 và web lấy bản mới rồi gộp phần vừa nghe thêm (`transcriptMerge.ts` đã có logic gộp theo mốc thời gian).
- Xoá rồi lưu lại cùng câu: hai lệnh idempotent riêng, không cần tombstone vì không đồng bộ offline (X2).

### 3.1 Nhập dữ liệu trình duyệt (lần đầu đăng nhập)
1. Sau khi `useMe()` thành công, web đọc `savedSentences`, `capturedTranscripts` (IndexedDB) và `recentVideos` (localStorage).
2. Nếu có dữ liệu, hiện hộp thoại: "Tìm thấy N câu đã lưu, M bản chép lời trên trình duyệt này. Thêm vào tài khoản <email>?" — **Thêm** / **Bỏ**. Lý do: trên máy dùng chung, dữ liệu có thể của người khác (§0.1: không tách theo user).
3. **Thêm**: `POST /api/video-study/imports` với `Idempotency-Key` cố định cho lô (lưu tạm trong localStorage tới khi xong): `{savedSentences ≤ 1000, recentVideos ≤ 12}`; bản chép lời gửi từng cái qua `PUT /captured-transcripts/{videoId}` với `ifAbsent=true` (server giữ bản đã có).
4. Server: `ON CONFLICT DO NOTHING` cho từng mục (dữ liệu server thắng), trả `{imported, skipped}`.
5. Xong (hoặc **Bỏ**): xoá database IndexedDB và các key localStorage; từ đó không ghi IndexedDB nữa.

### Web
- Entity mới `src/entities/learning/videoStudyLibrary/` (`.types.ts`, `.constants.ts` đường dẫn API, `.api.ts`, `.queries.ts`). Query key:
  `videoStudyKeys.all`, `.savedSentences(videoId)`, `.words(videoId?)`, `.notes(videoId)`, `.recentVideos()`, `.capturedTranscript(videoId)`, `.me()`.
- Thay `lesson/savedSentences.ts`, `capture/capturedTranscripts.ts`, `shared/recentVideos.ts` + `hooks/useRecentVideos.ts`, phần `notes`/`words` của `useVideoStudySession` bằng hook React Query (cập nhật lạc quan, rollback khi lỗi).
- `shared/studyDatabase.ts` chỉ còn phục vụ nhập; xoá sau một bản phát hành.
- `RecentVideoTile`: `shadowedCount` lấy từ tiến độ Pha 3 (tới lúc đó ẩn).
- Mock: handler cho mọi endpoint trên trong `mocks/video.handlers.ts`, dùng `guard`.

### Bảo mật
- Mọi endpoint cần `video-study:use`; dữ liệu riêng tư theo `learner_id`.
- Bản chép lời của chế độ nghe **riêng tư** (Q4), không vào cache dùng chung `video_transcript`.
- Giới hạn kích thước ở validator (`ValidationPipeline`), body nhập ≤ 1 MB.

### Tiêu chí chấp nhận
1. Lưu câu/từ/ghi chú trên máy A, mở máy B cùng tài khoản → thấy giống hệt.
2. Bấm lưu hai lần, hai tab cùng lưu → một dòng.
3. Nhập lần đầu: dữ liệu cũ xuất hiện; chạy lại nhập (mạng lỗi giữa chừng) không tạo trùng; chọn "Bỏ" thì không gửi gì và trình duyệt được dọn.
4. Id của người khác → 404.
5. Tải lại trang không mất từ và ghi chú.

### Ước lượng
Backend 4–5 ngày; web 4–5 ngày; ai 0,5 ngày (SDK).

## 4. Pha 3 — Tiến độ học

### Định nghĩa chỉ số

| Chỉ số | Định nghĩa |
| --- | --- |
| Câu trả lời | Một dòng `video_practice_answer` (chỉ khi bấm "Trả lời"/chấm nhại; xem solution §6.2) |
| Lượt ôn | Một dòng `video_review_log` (Pha 4) |
| Ngày học (`study_date`) | Ngày theo lịch **trong múi giờ của người học tại thời điểm ghi** (`video_learner.time_zone`, tính bằng `ZoneId` và `Clock`/`ctx.requestTime()`), có ≥ 1 câu trả lời **hoặc** ≥ 1 lượt ôn. Lưu cố định vào dòng lúc ghi: đổi múi giờ không viết lại lịch sử |
| Độ chính xác | `sum(correct_count) / sum(total_count)` cho `FILL_BLANK` và `DICTATION`; `SHADOWING` báo riêng bằng điểm trung bình (`score` 30/70/100) |
| Câu đã luyện của video | Số `segment_start_ms` khác nhau có ít nhất một câu trả lời |
| Câu đã thuộc | Câu mà câu trả lời **gần nhất** (mọi loại bài) có `score ≥ 80` (ngưỡng là hằng số domain, Q7) |
| Tổng số câu của video | `video_learner_video.sentence_count` (web gửi khi mở video: số segment của transcript đang dùng) |
| Chuỗi hiện tại | Số ngày học liên tiếp kết thúc ở **hôm nay**, hoặc ở **hôm qua** nếu hôm nay chưa học (chưa tính là đứt cho tới hết ngày) |
| Chuỗi dài nhất | Giá trị lớn nhất từng đạt |
| Thời gian xem | **Không đo** ở pha này (không có dữ liệu; cần heartbeat từ player — để sau) |

Cập nhật chuỗi (trong cùng transaction với câu trả lời/lượt ôn, khoá dòng `video_learner` bằng `UPDATE … RETURNING`):
- `d = study_date`; nếu `last_study_date` null → chuỗi = 1;
- `d = last_study_date` → giữ nguyên; `d = last_study_date + 1` → +1; `d > last_study_date + 1` → 1;
- `d < last_study_date` (đổi múi giờ lùi, đồng hồ lệch) → không đổi chuỗi;
- `longest_streak = max(longest_streak, current_streak)`.
Khi đọc: nếu `today − last_study_date > 1` thì chuỗi hiện tại hiển thị 0 (không cần job ban đêm).

### Mô hình dữ liệu — `learning-content/011-video-study-day.sql`

`video_study_day (learner_id, study_date, answer_count, correct_sum, total_sum, shadowing_score_sum, shadowing_count, review_count, first_at, last_at, PRIMARY KEY (learner_id, study_date))`.
Ghi bằng `INSERT … ON CONFLICT (learner_id, study_date) DO UPDATE SET answer_count = video_study_day.answer_count + 1, …`
trong cùng transaction với `RecordPracticeAnswerUseCase` → không mất cập nhật khi hai câu trả lời đến
song song (khoá dòng của upsert). Lịch theo ngày đọc bằng khoá chính (range `study_date`).

Cùng changeset thêm vào `video_learner_video`: `answer_count`, `last_answered_at` (cập nhật trong use case ghi câu trả lời) để danh sách video theo tiến độ không phải quét bảng câu trả lời.
Backfill từ dữ liệu hiện có bằng một `INSERT … SELECT … GROUP BY` trong changeset (dữ liệu nhỏ).

Chi tiết theo câu của một video: tính khi đọc từ `video_practice_answer` qua
`ix_video_practice_answer_learner_video` (`DISTINCT ON (segment_start_ms) … ORDER BY segment_start_ms, answered_at DESC`);
một người một video chỉ vài trăm dòng. Kiểm bằng `EXPLAIN (ANALYZE, BUFFERS)` trên dữ liệu dev đã nhân bản.

### Use case và endpoint (capability `progress`)

| Use case | Endpoint | Trả về |
| --- | --- | --- |
| `GetProgressSummaryUseCase` | `GET /api/video-study/progress/summary?from=&to=` (mặc định 30 ngày, tối đa 366) | `{timeZone, today, currentStreak, longestStreak, days:[{date, answers, accuracy, shadowingAverage, reviews}]}` |
| `ListVideoProgressUseCase` | `GET /api/video-study/progress/videos?first=&after=` (keyset theo `last_answered_at DESC, youtube_video_id`) | `{items:[{videoId, title, sentenceCount, practicedCount, answerCount, lastAnsweredAt}], nextCursor, hasNext}` |
| `GetVideoProgressUseCase` | `GET /api/video-study/progress/videos/{videoId}` | theo câu: `startMs`, câu, điểm gần nhất/cao nhất theo loại bài, số lần, đã thuộc |
| `ListPracticeAnswersUseCase` | `GET /api/video-practice/answers?videoId=&first=&after=` | lịch sử câu trả lời (keyset `answered_at DESC, id DESC`) |

`practicedCount` cho danh sách: đề xuất cột `practiced_segments` tăng khi câu trả lời đầu tiên của một
câu xuất hiện (`NOT EXISTS` trước khi chèn, trong cùng transaction; sai số khi hai câu trả lời đầu cùng
lúc là chấp nhận được và tự sửa được bằng `GetVideoProgress`) — hoặc bỏ khỏi danh sách và chỉ hiện ở chi tiết (Q7).

GraphQL: không cần; màn tiến độ là đọc thường (REST, theo `AGENTS.md`). Nếu sau này cần một màn ghép
(thư viện + tiến độ + hàng ôn) thì cân nhắc GraphQL.

### Web
- Route: `/video/progress` (tổng quan: chuỗi, lịch nhiệt 30 ngày, độ chính xác) và chi tiết video trong tab "Tiến độ" của `/video/[videoId]`.
- Entity `src/entities/learning/videoProgress/` với `videoProgressKeys.all/summary(range)/videos()/video(videoId)/answers(videoId)`; mutation ghi câu trả lời invalidate `videoProgressKeys.all`.
- Thư viện `/video`: `RecentVideoTile` hiện `practicedCount / sentenceCount` thay cho `shadowedCount` từ bộ nhớ.
- Lần đầu mở: nếu `video_learner.time_zone` khác `Intl.DateTimeFormat().resolvedOptions().timeZone` thì hỏi một lần có cập nhật không (`PUT /me/settings`).
- Ngày dùng `shared/lib/format.ts`, không cố định locale.

### Rollout
Cờ backend `videoStudyProgress` (`client-visible: true`, owner `learning`, sunset), web đọc qua `useFeatureFlag`. Ghi `video_study_day` chạy ngay từ khi deploy (không sau cờ) để không mất dữ liệu; cờ chỉ ẩn màn hình.

### Tiêu chí chấp nhận
1. Trả lời 3 câu lúc 23:50 và 2 câu lúc 00:10 (giờ người học) → 2 ngày học, chuỗi 2.
2. Không học hôm nay nhưng học hôm qua → chuỗi vẫn hiện; bỏ một ngày → 0.
3. Đổi múi giờ → ngày cũ không đổi.
4. Hai câu trả lời song song → `answer_count` đúng.
5. Keyset không trùng/sót khi có câu trả lời mới chen giữa hai trang.

### Ước lượng
Backend 3–4 ngày; web 3–4 ngày.

## 5. Pha 4 — Ôn tập lặp lại ngắt quãng (SRS)

### Thuật toán: FSRS (khuyến nghị) thay vì SM-2

| Tiêu chí | SM-2 | FSRS |
| --- | --- | --- |
| Mô hình | Hệ số dễ (EF) + khoảng cách nhân dần; không mô hình hoá xác suất nhớ | Mô hình nhớ DSR (độ khó, độ ổn định, khả năng nhớ); lên lịch theo **độ nhớ mục tiêu** (ví dụ 0,9) |
| Hiệu quả | Chuẩn cũ, ôn thừa nhiều | Ít lượt ôn hơn cho cùng mức nhớ (benchmark công khai của dự án open-spaced-repetition); mặc định trong Anki từ 23.10 |
| Ôn trễ | Xử lý kém | Tính theo thời gian đã trôi thật — hợp với người học video không đều |
| Cài đặt | ~30 dòng | ~150–200 dòng hàm thuần + bộ tham số mặc định; có thể tối ưu tham số theo người học sau này từ `video_review_log` |

Đề xuất: **FSRS (phiên bản 5 hoặc 6, ghim phiên bản và bộ tham số mặc định trong một ADR ngắn)**, cài
đặt thuần Java trong `domain/video/policy/FsrsScheduler` (không Spring, không SQL), có `scheduler_version`
trên thẻ để đổi thuật toán sau mà không lẫn dữ liệu. Không thêm thư viện ngoài trừ khi owner duyệt
(Q6). Độ nhớ mục tiêu mặc định 0,9, lưu trên `video_learner` nếu sau cho người học chỉnh.

Quy đổi điểm → đánh giá FSRS (`ReviewRating`): `score < 50` → Again; `< 70` → Hard; `< 90` → Good; `≥ 90` → Easy.
Nhại theo tự chấm Khó/Ổn/Tốt (30/70/100) → Again/Good/Easy. Thẻ từ (lật thẻ) có bốn nút trực tiếp.

### Thẻ đến từ đâu
| Nguồn | Khi nào tạo thẻ | Loại thẻ |
| --- | --- | --- |
| Câu trả lời sai | `RecordPracticeAnswerUseCase` khi `score < 70` (cùng transaction) | `SENTENCE` (điền từ hoặc chép chính tả đoạn đó) |
| Câu đã lưu | `SaveSentenceUseCase` | `SENTENCE` |
| Từ đã lưu | `SaveWordUseCase` | `WORD` (mặt trước: từ + câu ngữ cảnh; mặt sau: nghĩa) |
Khử trùng: `UNIQUE (learner_id, card_kind, youtube_video_id, segment_start_ms, word_key)` (`word_key = ''` cho thẻ câu) và `ON CONFLICT DO NOTHING`. Bỏ lưu câu/từ → thẻ bị `suspended_at` (giữ lịch sử).
Dữ liệu cũ: backfill thẻ từ câu đã lưu/từ đã lưu và câu trả lời sai trong 30 ngày gần nhất (changeset hoặc lần đầu mở màn ôn).

### Mô hình dữ liệu — `learning-content/012-video-review.sql`

`video_review_card`: `id`, `learner_id`, `card_kind` (`SENTENCE`/`WORD`), `youtube_video_id`, `language`, `segment_start_ms`, `segment_end_ms`, `word_key`, `prompt_text VARCHAR(1000)` (bản chụp câu/từ), `state` (`NEW`/`LEARNING`/`REVIEW`/`RELEARNING`), `due_at`, `stability DOUBLE PRECISION`, `difficulty DOUBLE PRECISION`, `reps`, `lapses`, `last_reviewed_at`, `scheduler_version VARCHAR(16)`, `suspended_at`, `created_at`, `version`.
CHECK: state hợp lệ, `difficulty BETWEEN 1 AND 10`, `stability > 0` khi không NEW.
Index: `ix_video_review_card_due ON (learner_id, due_at, id) WHERE suspended_at IS NULL` — truy vấn chính "thẻ đến hạn trước cuối ngày, sắp theo hạn, giới hạn N".

`video_review_log` (chỉ ghi thêm): `id`, `card_id`, `learner_id`, `client_review_id UUID`, `rating`, `reviewed_at`, `study_date`, `elapsed_days`, `scheduled_days`, `state_before`, `stability_after`, `difficulty_after`.
`UNIQUE (learner_id, client_review_id)` cho idempotency; `ix (learner_id, study_date)` để đếm thẻ mới/lượt ôn trong ngày và cho tối ưu tham số sau này.
Lưu giữ: log giữ vô thời hạn trong khi tài khoản còn (dữ liệu nhỏ, cần cho tối ưu FSRS); Q10.

### Use case và endpoint (capability `reviewing`)

| Use case | Endpoint | Ghi chú |
| --- | --- | --- |
| `GetReviewQueueUseCase` | `GET /api/video-study/reviews/queue?limit=` | Thẻ đến hạn trước cuối ngày theo múi giờ người học, tối đa `daily_review_limit − đã ôn hôm nay`, thêm thẻ NEW tối đa `daily_new_limit − thẻ mới hôm nay`; trả kèm `dueCount`, `newCount` |
| `ReviewCardUseCase` | `POST /api/video-study/reviews` `{cardId, clientReviewId, rating \| score, answers?}` | Tải thẻ `WHERE id AND learner_id` (404 nếu không), tính FSRS, `UPDATE … WHERE version = :v`, ghi log, cập nhật `video_study_day.review_count` và chuỗi. Gửi lại cùng `clientReviewId` → trả kết quả cũ |
| `SuspendCardUseCase` | `DELETE /api/video-study/reviews/cards/{id}` | Ẩn thẻ |
| `GetReviewForecastUseCase` | `GET /api/video-study/reviews/forecast?days=7` | Số thẻ đến hạn theo ngày (màn lịch ôn) |

Đồng thời: hai tab ôn cùng thẻ → lần thứ hai gặp `version` cũ; nếu khác `clientReviewId` thì trả 409
`REVIEW_CARD_CHANGED`, web bỏ thẻ đó khỏi hàng đợi. Câu trả lời ôn **không** ghi vào `video_practice_answer`
(tách nguồn để tiến độ luyện và ôn đọc được riêng), nhưng đều tính là ngày học.

### Web
- Route `/video/review` (ôn hôm nay) và mục "Ôn tập" trong thư viện với số thẻ đến hạn.
- Thẻ câu: tái dùng `ClozePanel`/`DictationPanel` và phát đoạn video (`PlayerFrame` + `seekTo`); video phải nhúng được → nếu video bị gỡ, hiện câu chữ và cho chấm tay.
- Thẻ từ: tái dùng chế độ lật thẻ đang có trong `WordsPanel` (4 nút Again/Hard/Good/Easy).
- Entity `src/entities/learning/videoReview/` với `videoReviewKeys.all/queue()/forecast(days)`; sau mỗi lượt ôn invalidate `videoReviewKeys.queue()` và `videoProgressKeys.summary`.
- Cờ backend `videoStudyReview` (client-visible).

### Tiêu chí chấp nhận
1. Trả lời sai một câu → hôm nay có thẻ mới; trả lời đúng ở lần ôn → hạn tiếp theo xa hơn; quên → `lapses + 1`, hạn gần lại.
2. Giới hạn thẻ mới/ngày được tôn trọng theo ngày của người học.
3. Gửi lại cùng `clientReviewId` không tạo log thứ hai.
4. Lịch 7 ngày khớp với `due_at` trong DB.
5. FSRS: với bộ tham số đã ghim, các ví dụ của dự án tham chiếu cho cùng kết quả (kiểm tay hoặc test đơn vị nếu owner đồng ý — xem §7).

### Ước lượng
Backend 5–6 ngày (gồm ADR FSRS); web 4–5 ngày.

## 6. Phụ thuộc, cờ và thứ tự phát hành

```text
TL-155/TL-114 (đăng nhập web) ─▶ Pha 1 ─▶ Pha 2 ─▶ Pha 3 ─▶ Pha 4
                                   │                  ▲         ▲
                                   └─ X1 video_learner ┘ (múi giờ, chuỗi) ─┘
```

| Pha | Cờ | Ghi chú |
| --- | --- | --- |
| 1 | backend `videoTranscripts` (giữ, sửa comment "removed with the login phase" thành cờ phát hành), web `videoStudy` | Không có giai đoạn song song (production chưa bật) |
| 2 | dùng chung cờ trên | Hộp thoại nhập chỉ hiện khi có dữ liệu cục bộ |
| 3 | `videoStudyProgress` (client-visible) | Ghi số liệu luôn chạy; cờ chỉ ẩn màn |
| 4 | `videoStudyReview` (client-visible) | Tạo thẻ luôn chạy từ khi deploy để hàng đợi có sẵn |

Pha 3 phần ghi (`study_date`, `video_study_day`) nên vào cùng Pha 1/2 nếu được, để lịch sử bắt đầu sớm.

## 7. Kiểm chứng (theo T5)

Không viết test feature mới trừ khi owner yêu cầu. Guardrail phải qua sau mỗi pha:
`./gradlew spotlessApply`, rồi `./gradlew build` — gồm `ArchitectureTest` (layering, `Instant.now()` cấm,
AOP chỉ ở application), `ContextLoadTest`, `ConfigClassificationTest` (khoá mới/xoá), `AspectOrderingTest`,
`EnvelopeContractTest`, `checkApiContracts`, `NotificationFlowTest`; các suite được owner duyệt về identity/security
(`NativeAuthenticationTest`, `InternalKeySecurityTest`, `OidcIdentityIsolationTest`) để chắc bỏ public không phá xác thực.
Web: `npm run contracts:check && npm run typecheck && npm run lint && npm run format:check && npm test && npm run i18n:check && npm run build && npm run budget:check`.
ai: `uv run ruff check && uv run mypy && uv run pytest`.

Kiểm tay (Postgres + backend + web thật, như E5):
- Pha 1: curl không token → 401; với token learner → 2xx; worker `PUT /result` vẫn chạy; luồng đăng nhập/quay lại; gắn key (lần 1, lần 2, tài khoản khác); đăng xuất dọn IndexedDB (DevTools → Application).
- Pha 2: hai trình duyệt cùng tài khoản; nhập lần đầu, chạy lại, "Bỏ"; truy cập id người khác → 404.
- Pha 3: đặt múi giờ khác nhau, chèn câu trả lời qua API với `Clock` dev quanh nửa đêm (hoặc sửa `study_date` trên DB dev), xem chuỗi; `EXPLAIN (ANALYZE, BUFFERS)` cho 3 truy vấn đọc.
- Pha 4: bộ ví dụ FSRS tính tay; hai tab ôn cùng thẻ.
Nên xin owner cho phép test đơn vị cho `FsrsScheduler` và quy tắc chuỗi — hai chỗ logic thuần dễ sai mà kiểm tay khó.

## 8. Việc tuỳ chọn sau Pha 4 (phạm vi, phụ thuộc, câu hỏi)

| Việc | Phạm vi | Phụ thuộc | Câu hỏi mở |
| --- | --- | --- | --- |
| Giáo viên giao bài từ video | Giáo viên chọn video + câu trong Studio, giao cho nhóm/lớp, xem kết quả học sinh (đọc `video_practice_answer` theo nhóm); cần khái niệm lớp/nhóm ở backend (chưa có) | Pha 1–3; mô hình lớp học (web có mock `studio/cohorts`, `studio/assignments`) | **TL-140 không phải ticket này** (là assessment delivery). Cần story mới dưới TL-3 hoặc TL-9? Quyền đọc kết quả học sinh theo scope nhóm (grant `cohort`) |
| Từ điển thật | Popover tra từ; nguồn: từ điển mở (Wiktionary/CC-CEDICT cho zh), API trả phí, hoặc LLM qua trellis-ai; cache theo `(language, word_key)` dùng chung | Pha 2 (từ đã lưu) | Giấy phép dữ liệu; chi phí; có cho LLM sinh nghĩa không (D4 cũ: chưa có) |
| Chấm phát âm (TL-58/TL-59) | Cờ admin `videoRecordingStorage` (comment trong `shared/recordingCache.ts`): bật thì tải bản ghi lên R2 qua presigned URL do backend cấp, vòng đời xoá ở bucket; chấm bởi worker trellis-ai (event `video.recording.submitted`) | Pha 1; S3/R2 (`trellis.setup.create-s3-bucket` đã có) | Đồng ý ghi âm và thời gian lưu (dữ liệu sinh trắc học nhạy cảm); mô hình chấm; chi phí |
| Thư viện video tuyển chọn + proxy/cache server | Admin chọn video (license rõ, D3), worker lấy transcript một lần qua proxy dân dụng rồi lưu; người học duyệt thư viện thay vì dán link tự do | Pha 1; quyết định proxy (D6) | Có còn cho dán link tự do không; nhà cung cấp proxy; điều khoản YouTube |
| Kiểm duyệt bản dịch | Báo cáo, khoá/thay bản dịch; dùng `contributed_by_learner_id` (Pha 1) | Pha 1 | Ai kiểm duyệt (quyền `video-transcript:moderate`) |

## 9. Câu hỏi cho owner

**Owner đã chốt ngày 2026-12-11: theo đúng cột "Đề xuất" cho mọi câu.** Với Q3 chọn **B**: cờ `videoTranscripts` mặc định tắt, chỉ profile `dev` bật, và chưa có môi trường triển khai nào. Cụ thể:

| # | Quyết định |
| --- | --- |
| Q1 | C: bảng `video_learner` ánh xạ `Actor.id()` |
| Q2 | A: đọc transcript và bản dịch cần đăng nhập |
| Q3 | B: không gắn `learnerKey`, xoá dòng ẩn danh khi phát hành Pha 1, reset DB dev (gồm câu trả lời `user_id = 1`) |
| Q4 | A: bản chép lời chế độ nghe riêng theo người học; sửa comment trong `capturedTranscripts.ts` cho khớp |
| Q5 | A: online-first, nhập dữ liệu trình duyệt một lần |
| Q6 | FSRS, tự cài đặt, ghim phiên bản trong ADR |
| Q7 | Ngưỡng 80; cột đếm trong `video_learner_video` |
| Q8 | B: giữ `videoTranscripts` làm cờ phát hành đến GA |
| Q9 | Giữ `/video` |
| Q10 | Giữ dữ liệu đến khi người học xoá; thêm `DELETE /api/video-study/me` ở Pha 2 |
| Q11 | Đăng nhập native là TL-114/TL-155 (TL-13 là Keycloak); "giáo viên giao bài từ video" chưa có ticket (TL-140 là thi cử của giảng viên); owner tạo key khi bắt đầu từng pha |
| Q12 | **Đã chốt (2026-12-12)**: Tạm dùng **Keycloak OIDC** cho Google login (Google IdP qua Keycloak, `kc_idp_hint=google`, gắn TL-13, khớp X1); khi tắt đăng nhập mật khẩu thì khoá luôn `/register`, `/forgot-password`, `/reset-password` cho người dùng thường và giữ cơ chế khôi phục break-glass qua biến môi trường/CLI |

Bảng câu hỏi gốc:

| # | Câu hỏi | Lựa chọn | Đề xuất |
| --- | --- | --- | --- |
| Q1 | Khoá chủ sở hữu dữ liệu học | A: `user_id BIGINT` native (như `006`), người OIDC không dùng được; B: `learner_id VARCHAR(200)` = `Actor.id()` trên mọi bảng (như `course.owner_id`); C: bảng `video_learner` (BIGINT) ánh xạ `Actor.id()` | **C**: chạy cho cả native và Keycloak (TL-13), bảng lớn chỉ mang BIGINT, có chỗ cho múi giờ/cài đặt SRS |
| Q2 | Đọc transcript/bản dịch dùng chung có cần đăng nhập? | A: cần đăng nhập; B: GET công khai (chia sẻ link, SEO) | **A**: tránh thành API lấy phụ đề YouTube miễn phí; mọi màn video đã cần đăng nhập |
| Q3 | Dữ liệu `learnerKey` trên server | A: API gắn có kiểm soát (§2.1); B: không gắn, xoá dòng ẩn danh khi phát hành Pha 1 | **B nếu** owner xác nhận không môi trường nào ngoài dev bật `videoTranscripts` (tiết kiệm ~0,5 ngày mỗi repo và bỏ hẳn rủi ro chiếm key); ngược lại **A**. Dữ liệu dev `user_id = 1`: reset DB dev |
| Q4 | Bản chép lời chế độ nghe | A: riêng tư theo người học; B: góp vào cache dùng chung `video_transcript` (nguồn `BROWSER_ASR`) | **A** ở Pha 2 (chất lượng Whisper base không đều, dễ bị spam); B để sau khi có kiểm duyệt |
| Q5 | Offline | A: online-first, chỉ nhập một lần; B: hàng đợi offline trong IndexedDB + đồng bộ | **A**; câu trả lời luyện tập có thể thêm hàng đợi nhỏ sau nếu thấy mất dữ liệu |
| Q6 | Thuật toán SRS | SM-2 / FSRS | **FSRS**, tự cài đặt, ghim phiên bản trong ADR |
| Q7 | Ngưỡng "đã thuộc" và `practicedCount` trong danh sách | 80 điểm; cột đếm gần đúng / chỉ ở chi tiết | 80; cột đếm trong `video_learner_video` |
| Q8 | Cờ `videoTranscripts` | A: bỏ khi có login (như comment hiện tại); B: giữ làm cờ phát hành đến GA | **B**, sửa comment và sunset |
| Q9 | URL | `/video` (focus mode) hay chuyển vào `/learn/video` như plan cũ | **Giữ `/video`** (đã có header CSP riêng theo `VIDEO_STUDY_PATH_SEGMENT`); chỉ đổi nhóm route |
| Q10 | Lưu giữ và xoá tài khoản | Chưa có luồng xoá tài khoản/yêu cầu riêng tư ở backend | Giữ dữ liệu học đến khi người học xoá; thêm "xoá toàn bộ dữ liệu học video" (`DELETE /api/video-study/me`) ở Pha 2 để sẵn cho luồng privacy sau này |
| Q11 | Ticket | Ticket đăng nhập/Keycloak/lớp học trong yêu cầu không khớp nội dung (§0.2.6) | Owner chọn key ở §10 |
| Q12 | Cơ chế Google login & phạm vi khi tắt mật khẩu (mới bổ sung §2.2) | (1) Google qua **Keycloak IdP (TL-13)** hay **Google OAuth2 trực tiếp** trong `trellis-identity`? (2) Khi tắt đăng nhập mật khẩu: có khoá luôn `/register`, `/forgot-password`, `/reset-password` không, và giữ cơ chế khôi phục admin (`MaintenanceAdminLogin`) thế nào? | (1) Dùng Google qua OIDC/Keycloak (khớp TL-13 & X1) hoặc tách story Google OAuth riêng nếu làm trực tiếp; (2) Khoá luôn `/register`, `/forgot-password`, `/reset-password` cho người dùng thường, chỉ giữ break-glass qua biến môi trường/CLI nếu admin bị khoá |

## 10. Đề xuất chia Jira (chỉ là tiêu đề gợi ý; owner quyết key)

| Cấp | Tiêu đề gợi ý | Repo |
| --- | --- | --- |
| Epic (hoặc giữ TL-7 / chuyển sang TL-9) | [EPIC] Học qua video: tài khoản, dữ liệu học, tiến độ, ôn tập | — |
| Story | [BE] Require sign-in for video study APIs and introduce the video learner | backend (+ ai: làm mới SDK) |
| Story | [WEB] Move /video behind sign-in, clear local study data on sign-out | web |
| Story | [BE+WEB] Admin Settings toggles for login methods (password & Google) and server-side enforcement | backend, web |
| Story | [BE] Store saved sentences, words, notes, recent videos and listening transcripts per learner | backend |
| Story | [WEB] Use server-side study data and import browser data on first sign-in | web |
| Story | [BE] Study days, streaks and per-video progress API | backend |
| Story | [WEB] Video study progress screens | web |
| Task | [DOCS] ADR: FSRS scheduler version and parameters | backend |
| Story | [BE] Spaced-repetition review cards, queue and review logging (FSRS) | backend |
| Story | [WEB] Daily video review session | web |
| Story (sau) | Teacher assigns video lessons to a group | backend, web |
| Story (sau) | Dictionary lookup for video words | backend, web, ai |
| Story (sau) | Optional pronunciation recording storage and scoring (gắn TL-58/TL-59) | backend, web, ai |
| Story (sau) | Curated video library with server-side transcript cache | backend, ai, web |

## 11. Ước lượng tổng (ngày công)

| Pha | Backend | Web | trellis-ai |
| --- | --- | --- | --- |
| 1 Đăng nhập | 2,5–3 (2–2,5 nếu Q3=B) | 2–2,5 | 0,5 |
| 2 Dữ liệu học | 4–5 | 4–5 | 0,5 |
| 3 Tiến độ | 3–4 | 3–4 | — |
| 4 SRS | 5–6 | 4–5 | — |
| **Tổng** | **14,5–18** | **13–16,5** | **1** |

Chưa tính kiểm tay end-to-end (~0,5 ngày mỗi pha) và review.
