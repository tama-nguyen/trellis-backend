# YouTube transcript và shadowing — mock UI và tích hợp end-to-end

Jira: [TL-7](https://tama-nguyen.atlassian.net/browse/TL-7) — [EPIC-06] Search & Content Ingestion.
Liên quan: [TL-9](https://tama-nguyen.atlassian.net/browse/TL-9) (practice),
[TL-58](https://tama-nguyen.atlassian.net/browse/TL-58) (pronunciation audio).

Trạng thái: **plan, chưa triển khai**. Ngày lập: 2026-12-08.

## 1. Mục tiêu

Người học dán một link YouTube và học ngay trên video đó:

1. Video phát bằng YouTube IFrame Player chính thức. Transcript hiện bên cạnh, câu đang phát
   được tô sáng.
2. Click vào câu thì video nhảy tới câu đó; click vào từ thì video dừng và mở popover cho từ.
3. Luyện theo câu: shadowing (nghe, nhại, ghi âm, so sánh), chép chính tả, điền từ, ghi chú
   theo timestamp, lưu từ kèm ngữ cảnh.
4. Hỗ trợ nhiều ngôn ngữ: ngôn ngữ học là track gốc của video, kèm phụ đề dịch (mặc định
   tiếng Việt).

Plan có hai phần nối tiếp nhau:

- **Phần M — mock UI trên trellis-web.** Dữ liệu lấy từ fixture, video thật nhúng qua IFrame
  API. Mục đích là để owner xem và chỉnh trải nghiệm trước khi có backend.
- **Phần E — tích hợp end-to-end** FE + BE + worker Python, **chưa cần đăng nhập**, để chạy
  thử toàn bộ đường đi trên máy local.

### Ngoài phạm vi

- Đăng nhập, quyền sở hữu dữ liệu của người học, lịch sử học. Để sang phase sau.
- Lưu ghi chú, từ đã lưu và file ghi âm lên server. Trong plan này chúng chỉ tồn tại trong bộ
  nhớ phiên trình duyệt.
- Từ điển thật, AI giải thích, chấm phát âm, Whisper cho video không có phụ đề. Những việc này
  thuộc repo AI, ở phase sau.
- Deploy production, chọn nhà cung cấp proxy chính thức.

## 2. Quyết định đã chốt

| Quyết định | Lý do |
| --- | --- |
| Phụ đề do **worker Python** (`trellis-ai`) lấy bằng `youtube-transcript-api` | Thư viện được bảo trì tốt nhất; có `translate()` dùng bản dịch của YouTube, không tốn phí dịch; cùng chỗ với Whisper sau này |
| Player là **YouTube IFrame Player API** chính thức | Hợp lệ; đủ cho `seekTo`, `pauseVideo`, `getCurrentTime`, `setPlaybackRate` |
| FE đọc danh sách track qua `player.getOption('captions', 'tracklist')` | Miễn phí, chạy trên trình duyệt. API này **không có trong tài liệu chính thức**, nên chỉ là phần cộng thêm: lỗi thì vẫn hỏi backend |
| Không đọc chữ phụ đề từ iframe | Iframe là cross-origin và không gửi chữ qua `postMessage`. Đã kiểm chứng 2026-12-08: chỉ thấy trạng thái phát và metadata |
| Transcript là **cache dùng chung**, khoá theo video + ngôn ngữ | 100 người dán cùng một video thì chỉ lấy một lần |
| Luồng lấy phụ đề **bất đồng bộ**: `PENDING → READY / FAILED` | Worker nhận việc qua Kafka. Giữ nguyên API khi sau này thay hay thêm nguồn phụ đề |
| Worker ghi kết quả qua **REST** của backend, không qua event trả về | Transcript video dài có thể vài trăm KB, gần giới hạn 1 MB mặc định của Kafka. Quy tắc của trellis-ai cũng là dùng client để đổi state do backend sở hữu |

## 3. Hiện trạng đã kiểm chứng

Baseline đã đọc:
- backend: working tree của `fix/TL-11-architecture-migration-safety` tại `5bf7a12`; `main` ở `37710e5`.
- web: `e502a3c`.
- ai: `8646ea3`.

| Khu vực | Hiện trạng | Hệ quả cho plan |
| --- | --- | --- |
| `trellis-learning-content` | Chỉ có aggregate `Course`; chưa có video, transcript hay client gọi ra ngoài | Thêm feature `video` theo T26, không tạo module mới |
| Events | Outbox + relay; dev mặc định `TRELLIS_EVENTS_TRANSPORT=inmemory`; `trellis.setup.topics: notification.published` | E2E phải chạy `kafka` và thêm topic mới |
| Xác thực service | `InternalKeyFilter` cần `X-Internal-Key` + `X-User-Id` của một user native `ACTIVE`, không được có `Authorization` | Worker cần một user dev riêng có quyền ghi kết quả |
| `trellis-sdk` | Chỉ hỗ trợ bearer token (`TRELLIS_API_TOKEN`) | Phải thêm chế độ xác thực internal key |
| `trellis-events` | Có sẵn transport `kafka`/`memory`, inbox, pipeline; mẫu là `apps/notification-stats` | Worker mới chép theo mẫu đó |
| Web CSP (`next.config.ts`) | `script-src 'self'`, không có `frame-src`, `img-src` không có `i.ytimg.com` | IFrame API, player và thumbnail đều bị chặn, phải mở có chọn lọc |
| Web `Permissions-Policy` | `microphone=()` | `MediaRecorder` bị chặn; phải cho phép `self` trên route video |
| Web player | `CoursePlayerPage` chỉ có `VideoStage` placeholder, chưa nhúng YouTube ở đâu | Phải viết wrapper player mới |
| Web routes | Màn hình learner nằm dưới `(protected)/learn` | Giai đoạn chưa đăng nhập cần route group công khai riêng |

## 3a. Giải pháp cho các điểm chặn

### B1 — Header bảo mật của web chặn YouTube

**Nguyên tắc:** không nới CSP toàn site. Chỉ route video có header riêng.

Trong `next.config.ts`, thêm rule header thứ hai **sau** rule `/:path*`, áp dụng cho
`/:locale/video` và `/:locale/video/:path*`. Theo tài liệu Next.js
(`node_modules/next/dist/docs/.../headers.md`): khi hai rule cùng khớp một path và đặt cùng một
key, rule sau ghi đè rule trước. Vì vậy không có header trùng, và các route khác giữ nguyên.

Policy của route video lấy policy chung làm gốc rồi thêm (dựng từ cùng một mảng, không chép
chuỗi):

| Directive | Thêm | Lý do |
| --- | --- | --- |
| `script-src` | `https://www.youtube.com` | `iframe_api` và `www-widgetapi.js` đều ở host này |
| `frame-src` | `https://www.youtube-nocookie.com` | Player chạy ở chế độ privacy-enhanced; không mở `youtube.com` nếu không cần |
| `img-src` | `https://i.ytimg.com` | Thumbnail ở thư viện video |
| `connect-src` | không đổi | Player nói chuyện qua `postMessage`; trang không gọi API YouTube |

Các host là hằng số trong `shared/constants/` (ví dụ `YOUTUBE_HOSTS`), dùng chung cho
`next.config.ts` và hook player.

**Referrer:** web đang đặt `Referrer-Policy: no-referrer` cho toàn site. Player nhúng của
YouTube từ 2025 cần biết trang nhúng; không có referrer thì có thể báo lỗi cấu hình player
(mã 152/153). Điểm này **cần xác minh ở M0**. Giải pháp:
- Route video đặt `Referrer-Policy: strict-origin-when-cross-origin`, nên YouTube chỉ nhận
  origin, không nhận path hay query.
- Hook tự tạo thẻ `<iframe>` với `referrerpolicy="strict-origin-when-cross-origin"` và `src`
  là `https://www.youtube-nocookie.com/embed/<id>?enablejsapi=1&origin=<origin>&cc_load_policy=0&rel=0`,
  rồi mới gắn vào `new YT.Player(iframeElement)`. Như vậy trang kiểm soát được thuộc tính của
  iframe.
- Thêm `allow="autoplay; encrypted-media; picture-in-picture; fullscreen"` cho iframe.

**Không đổi:** `X-Frame-Options: DENY` và `frame-ancestors 'none'` chỉ chặn trang của mình
bị người khác nhúng, không ảnh hưởng việc mình nhúng YouTube. `Cross-Origin-Opener-Policy:
same-origin` không ảnh hưởng iframe.

**Kiểm tra ở M0:**
- Player phát được, không có lỗi CSP trong console.
- Các route ngoài `/video` vẫn trả header cũ: so `curl -I` của `/vi` và `/vi/video`.

### B2 — `Permissions-Policy` chặn micro

- Rule header của route video (B1) đặt `camera=(), microphone=(self), geolocation=()`. Các
  route khác giữ `microphone=()`.
- Iframe YouTube **không** được cấp quyền micro (không có `microphone` trong `allow`).
- `useRecorder` chỉ gọi `getUserMedia` khi người dùng bấm "Ghi âm" (không xin quyền lúc tải
  trang). Bắt riêng `NotAllowedError` và `NotFoundError` để hiện thông báo phù hợp.
- Dừng mọi track ngay khi ghi xong, để đèn báo mic của trình duyệt tắt.
- Bản ghi chỉ nằm trong bộ nhớ (blob URL), gọi `revokeObjectURL` khi bỏ hoặc khi unmount;
  không ghi vào localStorage hay IndexedDB.
- `getUserMedia` cần secure context: `localhost` đã đủ; staging hay production phải là HTTPS.
- Nếu trình duyệt không có `MediaRecorder` thì ẩn nút ghi âm, vẫn giữ phần nghe–nhại.

### B3 — Worker xác thực với backend

**Dùng lại cơ chế có sẵn, không thêm cơ chế mới.** `InternalKeyFilter` được làm cho đúng tình
huống "service nội bộ tin cậy gọi thay một user" (test của nó dùng khoá tên
`local-ai-test-secret`). Worker gửi `X-Internal-Key` cùng `X-User-Id` của một user riêng cho
worker.

**Backend:**
1. Thêm role hệ thống `transcript-worker` và quyền `video-transcript:record` trong
   `db/changelog/learning-content/004-video-transcript-roles.sql`, cùng kiểu với
   `002-course-roles.sql`.
2. Thêm changeset **chỉ có trong dev**, ví dụ
   `db/changelog/learning-content/dev/001-transcript-worker-user.sql`, được include từ
   `db.changelog-dev.yaml` sau `identity/002-dev-users.sql`:
   - `INSERT INTO users` với email `transcript-worker@example.test`, trạng thái `ACTIVE`,
     không có dòng `user_password`, nên không thể đăng nhập bằng mật khẩu.
   - `INSERT INTO role_grant ('USER', <id>, transcript-worker, '*', '*', ..., 'liquibase:dev-seed')`.
     Chép đúng mẫu `identity-006-dev-user-grants`, kèm rollback.
3. `RecordVideoTranscriptResultUseCase` mang `@RequiresPermission(anyOf = VideoPermissions.RECORD)`.
   Endpoint này **không** phải `@PublicEndpoint`.
4. `TRELLIS_INTERNAL_KEY` hiện không có giá trị mặc định, và khi rỗng thì filter từ chối mọi
   request có header internal key. Không commit giá trị mặc định: runbook E5 đặt cùng một giá
   trị ngẫu nhiên cho backend và worker.

**trellis-ai:**
1. Thêm `InternalKeyProvider` vào `trellis_sdk/auth.py`. Provider này trả về hai header thay
   cho `Authorization`, và **không** chạy luồng refresh token khi nhận 401: lỗi xác thực là lỗi
   cấu hình, báo ngay.
2. Thêm vào `trellis_core/env_vars.py`:
   - `TRELLIS_API_INTERNAL_KEY`: `SecretStr`, đăng ký mask.
   - `TRELLIS_API_DELEGATED_USER_ID`: chuỗi số thập phân, validate là Long dương.
3. `TrellisClient.from_env()` chọn chế độ:
   - Có internal key: dùng `InternalKeyProvider`, bắt buộc phải có user ID.
   - Không có: giữ nguyên hành vi bearer token.
   - Đặt cả hai: báo `ConfigurationError`, vì backend cũng từ chối request có cả hai.
4. Lấy ID user worker cho runbook:
   ```bash
   docker compose -f build-logic/docker/compose.yml exec postgres psql -U trellis -d trellis -tAc "SELECT id FROM users WHERE email = 'transcript-worker@example.test'"
   ```
   Tên service trong compose cần xác nhận lúc làm E5.

**Phase deploy (ngoài plan này):** thay user dev bằng một service account thật. Hoặc tạo user
và grant qua runbook vận hành; hoặc dùng client credentials của Keycloak để backend nhận
`Actor.ServiceActor`. Phương án thứ hai thay đổi mô hình xác thực nên cần ADR.

### B4 — Endpoint công khai trong giai đoạn chưa đăng nhập

Đã chốt (xem mục 7): dùng `@PublicEndpoint` cho `POST` và `GET /api/video-transcripts`, kèm ba
lớp chặn:

1. **Feature flag** `videoTranscripts` trong `FeatureFlags` và `application.yml`: `owner:
   learning`, có `sunset`; mặc định `${TRELLIS_FEATURE_VIDEO_TRANSCRIPTS:false}`, profile dev
   đặt `true`. Use case mang `@RequiresFeature`. Flag tắt thì trả lỗi như endpoint không tồn
   tại.
2. **Giới hạn tần suất** `@RateLimited(policy = video-transcript-request)` trên controller,
   `10/PT1M`, theo IP (người gọi ẩn danh). Policy khai báo trong `config/rate-limit.yml`, hằng
   số trong `api/security/VideoRateLimitPolicies`.
3. **Validate** trong `validation/`: `videoId` khớp `^[A-Za-z0-9_-]{11}$`; `language` và
   `translateTo` là BCP-47 nằm trong danh sách cho phép; body nhỏ.

Javadoc của `@PublicEndpoint` được giữ nguyên. Controller có comment trỏ về plan này và ghi rõ
điều kiện gỡ: phase có đăng nhập.

## 4. Phần M — mock UI (trellis-web)

Làm theo `trellis-web/.agent-skills/mock-ui/SKILL.md` và `AGENTS.md` của web:
- Astryx là nguồn duy nhất cho control; `ui/` chỉ dùng cho layout.
- Chỉ dùng token ngữ nghĩa; phong cách phẳng (khối màu, viền, bo góc lớn, không shadow hay gradient).
- Mọi chữ hiển thị đi qua next-intl ở cả vi/en/zh.
- Đủ 5 trạng thái màn hình; kiểm tra ở 375px và dark mode.

Mock là code production chạy trên fixture, không phải bản vứt đi.

### M0 — Nền tảng (≈1 ngày)

- **Header của route video** theo B1 và B2 (mục 3a): CSP, `Referrer-Policy`,
  `Permissions-Policy`. Xác minh lỗi player 152/153 trước khi làm tiếp.
- **Feature flag** `videoStudy` trong `shared/lib/featureFlags.ts`, mặc định bật ở dev. Kiểm
  tra nhánh flag tắt.
- **Entity** `src/entities/learning/videoStudy/`:

  | File | Chứa |
  | --- | --- |
  | `videoStudy.constants.ts` | các mode, loại track (`manual`/`generated`/`translated`), trạng thái `pending`/`ready`/`failed`, mã lỗi, giới hạn |
  | `videoStudy.types.ts` | `VideoSource`, `CaptionTrack`, `TranscriptSegment { startMs, endMs, text, words? }`, `TranscriptView`, `StudyNote`, `SavedWord`, `ShadowingAttempt` |
  | `videoStudy.fixtures.ts` | 3–4 video mẫu kèm transcript **khớp thời gian thật** của video và một track dịch tiếng Việt |
  | `videoStudy.selectors.ts` | tìm câu đang phát (tìm nhị phân trên `startMs`), tách từ bằng `Intl.Segmenter`, ước lượng thời điểm từng từ khi track không có |
  | `videoStudy.dictation.ts` | so sánh câu gõ với câu gốc theo từng từ (NFC; bỏ qua hoa/thường và dấu câu) |
  | `videoStudy.cloze.ts` | chọn từ để ẩn theo quy tắc cố định (từ nội dung, dài ≥ 4 ký tự, cách đều), không dùng AI |
  | `videoStudy.vtt.ts` | đọc `.vtt`/`.srt` người dùng tải lên |

- **Fixture:** chỉ dùng video có license cho phép (Creative Commons BY hoặc tài liệu công).
  Ghi license và nguồn trong header của file fixture. Chỉ lấy đoạn ngắn (khoảng 2–3 phút) để
  tránh chép nguyên tác phẩm. Owner duyệt danh sách video trước khi commit.
- **i18n:** namespace mới `videoStudy` cho en/vi/zh, đăng ký trong `i18n/messages.ts` và
  `i18n/i18n.types.ts`.
- **Routes:**
  - `shared/constants/routes/videoStudy.routes.ts`.
  - Route group công khai `app/[locale]/(video-study)/video` cho thư viện video và
    `app/[locale]/(video-study)/video/[videoId]` cho màn hình học.
  - Đây là focus mode nằm ngoài shell learner, vì giai đoạn này chưa đăng nhập.
  - Khi có login (phase sau) thì chuyển vào `/learn`.

### M1 — Màn hình "Dán link" và thư viện video (≈1,5 ngày)

`features/learning/learner/video/pages/VideoLibraryPage` (xác nhận vị trí với rule
`local/source-organization`; đăng ký root mới nếu lint yêu cầu).

| Phần | Nội dung |
| --- | --- |
| Hero (`PageHero`, `bg-info-subtle`) | Tiêu đề, một câu mô tả, `TextInput` dán link cùng `Button` primary "Bắt đầu học". Nhận link watch, youtu.be, Shorts, embed hoặc ID 11 ký tự |
| Lỗi nhập | Link không hợp lệ thì báo ngay dưới ô nhập qua `status={fieldError(...)}` |
| Đang lấy phụ đề | Mock giả lập `pending` khoảng 1,5 giây: skeleton theo đúng hình màn hình học, kèm dòng "Đang lấy phụ đề…" |
| Chọn ngôn ngữ | Sau khi player đọc được tracklist: `Selector` ngôn ngữ học, `Badge` "tự động" cho phụ đề ASR, `Selector` ngôn ngữ dịch |
| Video gần đây | Lưới tile kiểu `CourseThumbnail` (thumbnail, thời lượng, tiêu đề, kênh, ngôn ngữ, tiến độ câu đã shadow) |
| 3 thẻ giới thiệu mode | `TintCard` amber/mint/rose cho Shadowing, Chép chính tả, Từ vựng |
| Trạng thái `failed` | `EmptyState` theo mã lỗi (không có phụ đề, video riêng tư, giới hạn tuổi, bị chặn tạm thời). Hai lối ra: "Tải phụ đề lên (.vtt/.srt)" và "Xem với phụ đề YouTube" (chế độ chỉ xem, không có tính năng tương tác) |

### M2 — Màn hình học (≈3 ngày)

`features/learning/learner/video/pages/VideoStudyPage`.

**Bố cục:**
- **Desktop (≥ `lg`):** player ở cột trái, dính khi cuộn, cùng thanh điều khiển học. Cột phải
  là panel có tab theo mode.
- **Mobile 375px:** player dính trên cùng, tab chọn mode ở giữa, nội dung bên dưới. Không
  được tràn ngang (`scrollWidth` phải bằng 375).

**Thanh điều khiển dưới player:**
- Tốc độ 0.5–1.25x.
- Lặp câu hiện tại; lặp đoạn A–B.
- Ẩn / làm mờ / hiện phụ đề.
- Bật phụ đề song ngữ.
- Tự cuộn theo video.
- Phím tắt: Space phát/dừng, ←/→ câu trước/sau, R lặp câu. Đều có nhãn aria.

**Các tab:**

| Tab | Mock thể hiện |
| --- | --- |
| **Transcript** | Mỗi câu một dòng: timestamp (`font-mono`, `text-fg-subtle`), câu gốc gồm các từ bấm được, câu dịch bên dưới (`text-fg-muted`). Câu đang phát có `bg-info-subtle` và viền trái `border-brand`; với track tự động thì tô thêm từng từ kiểu karaoke. Click câu thì `seekTo` câu đó; click từ thì `pauseVideo` và mở popover |
| **Popover từ** | Từ, câu chứa nó, nghĩa (glossary trong fixture cho vài từ; từ khác hiện "Chưa có từ điển"), các nút: Lưu từ, Ghi chú tại đây, Phát lại câu này |
| **Shadowing** | Câu hiện tại cỡ chữ lớn. Ba bước Nghe → Nhại → So sánh, kèm số lần lặp (1–5). Nút ghi âm (`MediaRecorder`, giữ blob trong bộ nhớ), thời lượng ghi, nút Nghe bản gốc / Nghe bản của tôi / Xen kẽ. Tự đánh giá Khó / Ổn / Tốt. Thanh tiến độ "12/48 câu". Nếu mic bị từ chối thì báo rõ và vẫn dùng được phần nghe-nhại |
| **Chép chính tả** | Ẩn câu, nút phát câu, `TextArea`, nút Kiểm tra. Kết quả tô từng từ: đúng `bg-success-subtle`, sai hoặc thiếu `bg-danger-subtle`, thừa thì gạch ngang. Hiện độ chính xác %, nút Câu tiếp |
| **Điền từ** | Câu có ô trống inline, Kiểm tra, Xem đáp án |
| **Ghi chú** | Danh sách ghi chú có timestamp; "Thêm ghi chú tại 02:14"; bấm vào ghi chú thì `seekTo`. Chỉ lưu trong bộ nhớ phiên |
| **Từ vựng** | Từ đã lưu kèm câu ngữ cảnh và timestamp. Nút "Ôn tập" mở `Dialog` flashcard: mặt trước là từ; mặt sau là câu kèm nút phát đúng đoạn gốc (`seekTo(start)` rồi dừng ở `end`) |

**Tóm tắt phiên** (`Card` phía trên tab): số câu đã shadow, độ chính xác chép chính tả, số từ
đã lưu, thời gian học.

**Hooks** (`features/learning/learner/video/hooks/`):
- `useYouTubePlayer`: tải `iframe_api` một lần, trả về các lệnh điều khiển và thời điểm hiện
  tại (đọc khoảng 200ms một lần khi đang phát, dừng đọc khi tạm dừng). Dọn dẹp khi unmount.
- `useCaptionTracks`: đọc tracklist từ player; lỗi thì dùng danh sách từ fixture hoặc backend.
- `useRecorder`: quanh `MediaRecorder`; gọi `revokeObjectURL` khi bỏ bản ghi; không lưu xuống
  storage.

**Hiệu năng:** video dài có thể vài nghìn câu. Đo trước với fixture 3.000 câu tạo ra trong
code; nếu chậm thì chỉ render các dòng quanh câu đang phát.

### M3 — Hoàn thiện và kiểm tra (≈1,5 ngày)

- Đủ 5 trạng thái: loading, empty (chưa có video gần đây), error, not found, ready.
- Dark mode; 375px; dùng hết được bằng bàn phím; `prefers-reduced-motion`.
- Chạy lần lượt:
  ```bash
  npm run typecheck
  npm run lint
  npm run format:check
  npm test
  npm run i18n:check
  npm run build
  npm run budget:check
  ```
- Route mới chưa có trong file budget: ghi budget bằng
  `npm run budget:check -- --update` trong một commit riêng, theo quy tắc của repo.
- Mở từng route trên trình duyệt, chụp màn hình desktop và 375px ở light/dark để owner duyệt.
- Không viết feature test (T5).

**Kết quả của phần M:** owner thấy và thao tác được toàn bộ trải nghiệm trên video thật với
transcript fixture.

## 5. Phần E — tích hợp end-to-end, chưa đăng nhập

### Luồng

```
FE dán link → (player đọc tracklist) → POST /api/video-transcripts {videoId, language, translateTo?}
BE: đã READY → 200 kèm câu
    chưa có  → tạo PENDING, outbox video.transcript.requested.v1 → 202 {id, status}
Kafka → worker video-transcript (inbox) → youtube-transcript-api (+ proxy nếu có) + oEmbed
      → PUT /api/video-transcripts/{id}/result (X-Internal-Key + X-User-Id) → BE: READY | FAILED
FE: GET /api/video-transcripts/{id} cứ 1,5 giây một lần cho tới khi hết PENDING
```

### E0 — Thử nghiệm thư viện (trellis-ai, ≈1 ngày)

- Cài `youtube-transcript-api` vào venv tạm, chưa thêm vào repo.
- Thử 30–50 video gồm en/vi/ja/ko/zh/es, cả phụ đề người làm lẫn tự động. Mỗi video: liệt kê
  track, tải transcript, dịch sang `vi`.
- Đo tỉ lệ thành công và thời gian. Ghi kết quả thành file bằng chứng trong thư mục task này.
- Chạy trên máy local (IP dân cư) chỉ chứng minh thư viện hoạt động. Lần đo bị chặn IP thật
  phải chạy trên môi trường server; nếu cần thì lặp lại khi chọn proxy.
- Chốt version thư viện, kèm comment lý do pin.

### E1 — Contract (trellis-backend, ≈0,5 ngày)

**Event** `contracts/events/video.transcript.requested/v1.schema.json`:

| Trường | Kiểu |
| --- | --- |
| `transcriptId` | string, decimal Long |
| `videoId` | string, 11 ký tự `[A-Za-z0-9_-]` |
| `language` | BCP-47 |
| `translateTo` | BCP-47 hoặc null |
| `requestedAt` | thời điểm |

Thêm example tương ứng trong `contracts/examples/`.

**REST** (xuất OpenAPI sau khi viết controller):

| Endpoint | Ai gọi | Trả về |
| --- | --- | --- |
| `POST /api/video-transcripts` | FE, công khai trong giai đoạn này | `200` khi đã `READY`, `202` khi `PENDING`. Gọi lại với cùng khoá trả về đúng bản ghi cũ (upsert tự nhiên) nên không cần `Idempotency-Key` |
| `GET /api/video-transcripts/{id}` | FE, công khai trong giai đoạn này | `TranscriptView`: `status`, `failureCode`, metadata video, track đã chọn (`kind`, `sourceLanguage`), `segments[] { startMs, endMs, text }`, `translation[]` |
| `PUT /api/video-transcripts/{id}/result` | Worker | Ghi `READY` kèm câu và metadata, hoặc `FAILED` kèm `failureCode`. Có kiểm tra `version`; gửi lại cùng kết quả thì không lỗi |

`failureCode` là enum trong `api/dto`: `NO_CAPTIONS`, `VIDEO_UNAVAILABLE`, `LOGIN_REQUIRED`,
`LANGUAGE_UNAVAILABLE`, `UPSTREAM_BLOCKED`, `UPSTREAM_ERROR`.

### E2 — Backend (≈4–5 ngày)

Feature `video` trong `trellis-learning-content`, theo layering của `AGENTS.md`:

| Tầng | Lớp |
| --- | --- |
| `api/` | `dto/TranscriptStatus`, `dto/TranscriptFailureCode`, `dto/CaptionTrackKind`; `event/VideoTranscriptRequestedV1`; `security/VideoPermissions` (`video-transcript:record`); `error/VideoErrorCode`, `VideoErrors` |
| `domain/video/` | `model/VideoTranscript`: immutable; `complete(...)` / `fail(...)` trả về trạng thái kế tiếp và từ chối chuyển trạng thái sai. `value/YoutubeVideoId`, `value/LanguageCode`, `value/TranscriptSegment` |
| `application/video/` | `usecase/requesting/RequestVideoTranscriptUseCase`, `usecase/reading/GetVideoTranscriptUseCase`, `usecase/recording/RecordVideoTranscriptResultUseCase`; `port/VideoTranscriptRepository`; `view/`; `validation/` (giới hạn số câu, độ dài câu, thứ tự thời gian, tổng kích thước) |
| `infrastructure/persistence/` | JPA entity và adapter; SQL native |
| `web/rest/` | `VideoTranscriptController` mỏng; DTO trong `dto/requesting`, `dto/reading`, `dto/recording` |

**Migration** `db/changelog/learning-content/003-video-transcript.sql`:
- Bảng `video_source`: `youtube_video_id` unique, title, channel, thời lượng.
- Bảng `video_transcript`:
  - `video_source_id`, `requested_language`, `translate_to`.
  - Unique `(video_source_id, requested_language, translate_to)`; `translate_to` null nghĩa là
    không dịch, cần unique index xử lý được null.
  - `status`, `failure_code`, `track_kind`, `source_language`.
  - `segments` và `translation` kiểu JSONB.
  - `requested_at`, `completed_at`, `version`.

Thêm `004-video-transcript-roles.sql` gán quyền `video-transcript:record` cho role
`transcript-worker`.

**User dev cho worker:** xem B3 (mục 3a).

**Thử lại:** `RequestVideoTranscriptUseCase` thấy bản ghi `FAILED` với `UPSTREAM_BLOCKED` hoặc
`UPSTREAM_ERROR` đã quá thời gian chờ thì chuyển lại `PENDING` và phát event mới. Các lỗi vĩnh
viễn trả về ngay.

**Truy cập không đăng nhập:** xem B4 (mục 3a), đã được owner duyệt (D2).

**Config:**
- Thêm `video.transcript.requested` vào `trellis.setup.topics`.
- Key cấu hình mới (ví dụ thời gian chờ trước khi thử lại) khai báo trong file `config/*.yml`
  tương ứng và phân loại trong `SensitiveProperties`.

**Kiểm tra:**
- Chạy `./gradlew spotlessApply`, rồi `./gradlew build`.
- Guardrail phải qua: ArchUnit, `ConfigClassificationTest`, `EnvelopeContractTest`,
  `checkApiContracts`.
- Theo T5, không viết feature test trừ khi owner yêu cầu. Đề xuất: owner cân nhắc cho phép một
  flow test kiểu `NotificationFlowTest` (request → outbox → result → READY).

Cuối cùng chạy `./gradlew :trellis-app:exportApiContracts` và commit contract đã sinh.

### E3 — trellis-ai (≈3–4 ngày)

- Chạy `scripts/update-contracts-snapshot.sh` và sinh lại SDK bằng `generate_sdk.py`; commit
  các file đã sinh.
- **SDK:** chế độ xác thực internal key theo B3 (mục 3a).
- **Worker `apps/video-transcript`**, chép theo mẫu `notification-stats`:
  - `config.py`: proxy URL (`SecretStr`, tuỳ chọn), timeout, giới hạn số câu, ngôn ngữ dịch
    mặc định.
  - `action.py`:
    1. Bọc trong `inbox.transaction(event_id, ...)`.
    2. Liệt kê track; chọn phụ đề người làm, không có thì tự động; gọi `translate()` nếu có
       `translateTo`.
    3. Lấy metadata qua oEmbed.
    4. Gọi `PUT .../result`.
  - **Xử lý lỗi:**
    - Lỗi vĩnh viễn (không có phụ đề, video không tồn tại, cần đăng nhập): gửi `FAILED` rồi
      coi event đã xử lý xong.
    - Bị chặn hoặc timeout: raise để framework thử lại với backoff. Hết số lần thử thì gửi
      `FAILED UPSTREAM_BLOCKED` trước khi event vào DLQ.
  - Đăng ký entry point; thêm vào `pyproject.toml` gốc. Dependency thêm vào package worker,
    không thêm vào root.
- **Kiểm tra:**
  ```bash
  uv run ruff format --check
  uv run ruff check
  uv run mypy
  uv run pytest
  uv run trellis worker run video-transcript --dry-run
  uv run trellis worker run video-transcript --input contracts-snapshot/examples/video.transcript.requested.v1.json
  ```
  Không viết feature test (T5); chỉ test contract như hiện có.

### E4 — Web nối backend thật (≈2–3 ngày)

- Entity thêm `videoStudy.api.ts`, đi qua client đã sinh từ OpenAPI và `http.ts`.
- Thêm `videoStudy.queries.ts`: query-key factory; `refetchInterval` khi `pending`, dừng khi
  `ready` hoặc `failed`.
- Thêm `MOCK_DOMAIN.VIDEO`, `mocks/video.handlers.ts` (giả lập `pending → ready` và từng mã
  lỗi qua HTTP) và đăng ký route nhóm này.
- Thay phần đọc fixture ở M1/M2 bằng hook query. Fixture được giữ lại làm dữ liệu cho mock
  handler.
- Chạy `npm run contracts:generate` rồi `npm run contracts:check`; chạy lại toàn bộ gate ở M3.

### E5 — Chạy thử end-to-end trên local (≈1 ngày)

Hạ tầng:
```bash
build-logic/scripts/dev/trellis-dev.sh up --profile full
```

Backend (trong `trellis-backend`):
```bash
TRELLIS_EVENTS_TRANSPORT=kafka TRELLIS_INTERNAL_KEY=<khoá-dev-local> ./gradlew :trellis-app:bootRun
```

Worker (trong `trellis-ai`):
```bash
TRELLIS_EVENTS_TRANSPORT=kafka TRELLIS_KAFKA_BOOTSTRAP_SERVERS=localhost:19092 TRELLIS_API_URL=http://localhost:8080 TRELLIS_API_INTERNAL_KEY=<khoá-dev-local> TRELLIS_API_DELEGATED_USER_ID=<id-user-worker> uv run trellis worker run video-transcript
```

Web (trong `trellis-web`): đặt `.env.local` với `TRELLIS_BACKEND_URL=http://localhost:8080` và
`NEXT_PUBLIC_MOCK_DOMAINS` bỏ `video`, rồi chạy:
```bash
npm run dev
```

Kịch bản chấp nhận:

| # | Kịch bản | Kỳ vọng |
| --- | --- | --- |
| 1 | Dán video tiếng Anh có phụ đề người làm | `pending` rồi `ready` trong vài giây; transcript đồng bộ, click câu và click từ hoạt động |
| 2 | Dán lại cùng video ở tab khác | Trả `ready` ngay, không phát event mới |
| 3 | Video chỉ có phụ đề tự động (ví dụ tiếng Việt) | Có `Badge` "tự động"; tô sáng từng từ |
| 4 | Học tiếng Nhật kèm dịch `vi` | Hai dòng song ngữ; tách từ tiếng Nhật đúng bằng `Intl.Segmenter` |
| 5 | Video không có phụ đề | `failed NO_CAPTIONS`; hiện lối ra tải `.vtt` và chế độ chỉ xem |
| 6 | Tắt worker rồi dán link | Vẫn `pending`; bật worker lên thì tự `ready` |
| 7 | Gửi lại cùng một event (replay) | Inbox bỏ qua; không ghi đè kết quả |
| 8 | Shadowing có ghi âm | Trình duyệt hỏi quyền mic; ghi, nghe lại, xen kẽ được; tải lại trang thì mất bản ghi (đúng thiết kế) |
| 9 | Gọi dồn > 10 request/phút từ cùng IP | `429` theo RFC 7807 |

## 6. Ước lượng

| Phần | Thời gian |
| --- | --- |
| M0–M3 mock UI | ≈7 ngày |
| E0 thử nghiệm thư viện | ≈1 ngày |
| E1–E2 contract và backend | ≈5 ngày |
| E3 worker và SDK | ≈3–4 ngày |
| E4–E5 nối web và chạy end-to-end | ≈3–4 ngày |
| **Tổng** | **≈4–4,5 tuần cho 1 người** |

Phần M không phụ thuộc E0–E3 nên có thể làm song song.

## 7. Quyết định của owner và rủi ro còn lại

Owner đồng ý ngày 2026-12-08 làm theo các đề xuất sau:

| # | Quyết định | Cách thực hiện |
| --- | --- | --- |
| D1 | Plan đặt dưới epic **TL-7**, không tạo ticket mới | Nếu sau này có story riêng thì chuyển thư mục và cập nhật README |
| D2 | **`@PublicEndpoint` có kèm biện pháp bảo vệ** cho giai đoạn chưa đăng nhập | Theo B4: flag tắt ở prod, rate limit theo IP, validate chặt; gỡ ở phase login |
| D3 | **Fixture chỉ dùng video license CC BY hoặc tài liệu công**, mỗi video lấy đoạn 2–3 phút | Người làm M0 chọn 3–4 video và ghi license, nguồn, link trong header fixture. Video không rõ license thì không dùng |
| D4 | **Chưa có từ điển** | Popover hiện glossary nhỏ trong fixture; từ khác hiện "Chưa có từ điển" và cho người học tự ghi nghĩa khi lưu từ. Nguồn từ điển thật (hoặc AI) quyết ở phase sau |
| D5 | **Worker xác thực bằng internal key + user dev riêng** | Theo B3; service account thật để phase deploy |
| D6 | **Proxy:** E0–E5 chạy local không cần proxy | Worker vẫn đọc cấu hình proxy tuỳ chọn; chọn nhà cung cấp ở phase deploy dựa trên kết quả E0 |

Rủi ro còn lại:

1. **YouTube chặn IP server.** Local sẽ qua; môi trường server cần proxy dân cư (D6).
2. **Điều khoản YouTube.** Lấy phụ đề qua endpoint không công khai là vùng xám. Transcript chỉ
   dùng để học cá nhân, không công khai hay chia sẻ lại.
3. **`getOption('captions', …)` không có trong tài liệu chính thức** và có thể mất bất cứ lúc
   nào. FE phải chạy được khi không có nó.
4. **Player cần referrer** (B1): chưa xác minh trên trellis-web. Nếu `strict-origin-when-cross-origin`
   vẫn chưa đủ thì dừng ở M0 và báo owner trước khi nới thêm header.

## 8. Phase sau (không thuộc plan này)

- Đăng nhập: ghi chú, từ đã lưu, tiến độ shadowing gắn với người học và lưu lên server; chuyển
  route vào `/learn`; gỡ `@PublicEndpoint`.
- Upload ghi âm lên S3, có quota và thời hạn lưu.
- Flashcard ôn tập ngắt quãng; giáo viên giao bài video cho lớp.
- AI: giải thích theo ngữ cảnh, sinh quiz vào ngân hàng câu hỏi, chấm phát âm (TL-58/TL-59),
  Whisper cho video không có phụ đề.
