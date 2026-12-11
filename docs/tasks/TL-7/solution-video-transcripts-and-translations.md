# Giải pháp transcript và dịch của tính năng học qua video (TL-7)

Tài liệu dành cho người tiếp quản tính năng "học từ video YouTube". Nội dung gồm:

- cách hệ thống lấy transcript và bản dịch;
- ba repo giao tiếp với nhau ra sao;
- cách chạy, triển khai và mở rộng tính năng.

Kế hoạch và lịch sử quyết định nằm ở [plan-youtube-transcript-shadowing.md](plan-youtube-transcript-shadowing.md) và [plan-tab-listening-asr.md](plan-tab-listening-asr.md).

Ngày viết: 2026-12-10.

Code tương ứng:
- trellis-backend: nhánh `feat/TL-7-video-transcripts`, PR #7;
- trellis-ai: nhánh `feat/TL-7-video-transcript-worker`, PR #4;
- trellis-web: nhánh `feat/TL-7-video-study-mock`, PR #14.

## 1. Bài toán

Người học dán link YouTube rồi học theo từng câu: transcript bấm được, song ngữ, nhại theo, chép chính tả, điền từ. Muốn vậy cần ba thứ:

1. **Transcript có mốc thời gian** của video, đúng ngôn ngữ người học chọn.
2. **Bản dịch** từng câu sang ngôn ngữ người học hiểu.
3. **Lưu kết quả học**: câu đã lưu và câu trả lời luyện tập, để làm tiến độ và ôn tập về sau.

Có hai ràng buộc quyết định kiến trúc:

- **YouTube chặn IP máy chủ.** Spike TL-7 cho thấy `youtube-transcript-api` chạy từ IP datacenter bị chặn (`RequestBlocked`, `IpBlocked`), còn từ IP dân dụng thì vẫn chạy.
- **Không cho người học tải file lên.** Vì vậy với video không có phụ đề, ta tự tạo transcript ngay trên máy người học.

Từ đó có ba đường lấy transcript, và một đường dịch chạy trên máy người học:

| Nguồn transcript | Chạy ở đâu | Khi nào dùng |
| --- | --- | --- |
| Phụ đề YouTube qua worker | trellis-ai (worker) → backend | Mặc định, khi video có phụ đề |
| Chế độ nghe (Whisper) | Trình duyệt người học | Video không có phụ đề, hoặc worker bị chặn |
| File `.vtt`/`.srt` người học tải lên | Trình duyệt | Phương án dự phòng (chỉ có trên bản mock) |

## 2. Ba repo và vai trò

```text
            Trình duyệt (Next.js, trellis-web)
   ┌──────────────────────────────────────────────────────────┐
   │ /video, /video/[videoId]                                 │
   │ - REST qua BFF /api/... (cùng origin)                    │
   │ - Whisper trong Web Worker (chế độ nghe)                 │
   │ - Chrome Translator API (dịch trên máy)                  │
   │ - IndexedDB: bản chép lời của chế độ nghe, câu đã lưu    │
   └───────────────┬──────────────────────────────────────────┘
                   │ HTTPS same-origin /api/*
                   ▼
   ┌──────────────────────────────┐   outbox → Kafka    ┌────────────────────────────┐
   │ trellis-backend (Spring)     │ ──────────────────▶ │ trellis-ai worker          │
   │ trellis-learning-content     │ video.transcript.   │ apps/video-transcript      │
   │ feature video                │ requested v1        │ youtube-transcript-api     │
   │ Postgres: video_* tables     │ ◀────────────────── │ + oEmbed                   │
   └──────────────────────────────┘ PUT /result         └────────────────────────────┘
                                    (X-Internal-Key + X-User-Id)
```

- **trellis-backend** sở hữu dữ liệu, quy tắc nghiệp vụ và **contract** (OpenAPI, JSON Schema của event, các gói client sinh ra cho npm và Python).
- **trellis-web** là giao diện và đồng thời là BFF: trình duyệt chỉ gọi `/api/*` cùng origin, Next.js chuyển tiếp sang `TRELLIS_BACKEND_URL`. Trình duyệt không bao giờ biết địa chỉ backend.
- **trellis-ai** là worker Python. Nó nhận event qua Kafka và chỉ ghi trạng thái về backend qua REST. Nó không bao giờ đọc database của backend.

Quy tắc chung (quyết định T21/T22): **không repo nào import source của repo khác**. Ba repo nói chuyện với nhau chỉ qua contract do backend sinh ra:

| Contract | Nguồn sự thật | Ai dùng | Cách đồng bộ hiện tại |
| --- | --- | --- | --- |
| OpenAPI (`contracts/openapi/openapi.json`) | Backend export: `./gradlew :trellis-app:exportApiContracts` | web (kiểu dữ liệu), ai (SDK) | Web: `TRELLIS_BACKEND_DIR=… npm run contracts:generate` chép `openapi.ts`. Ai: chép `contracts/packages/python/.../api` vào `trellis_sdk/generated` (tạm thời, xem §7) |
| Event schema (`contracts/events/video.transcript.requested/v1.schema.json`) | Backend | worker | `scripts/update-contracts-snapshot.sh` bên trellis-ai |
| Gói client Python (`trellis_contracts`) | Backend: `build-logic/scripts/contracts/generate.sh` | trellis-ai | Như trên |

Gói client Python được sinh theo từng OpenAPI tag:

- `api/models/<tag>.py`;
- `api/resources/<tag>.py`;
- `api/endpoints/paths.py`: mọi đường dẫn API, mỗi tag một class (ví dụ `VideoTranscriptPaths.GET_TRANSCRIPT`);
- `api/endpoints/http_names.py`: `HttpMethod`, `HeaderName`, `QueryParam`;
- `api/resource_registry.py`.

Không ai sửa tay các file sinh: muốn đổi thì sửa `contracts/codegen/python/generate_sdk.py`.

## 3. Luồng 1: phụ đề YouTube qua worker

### 3.1 Trình tự

```text
Web                     Backend                               Kafka              Worker
 │ POST /api/video-transcripts {videoId, language}             │                  │
 │──────────────────────▶│ validate, createIfAbsent             │                  │
 │                       │ (unique: video, language, translateTo)                  │
 │                       │ outbox.append(video.transcript.requested v1) ─────────▶ │
 │◀── 202 PENDING {id} ──│ (cùng transaction)                   │                  │
 │                       │                                      │── consume ──────▶│
 │ GET …/{id} mỗi 1,5 s  │                                      │  inbox (idempotent)
 │──────────────────────▶│                                      │  youtube-transcript-api
 │◀── PENDING ───────────│                                      │  oEmbed (title, channel)
 │                       │◀── PUT …/{id}/result {READY|FAILED} ─────────────────── │
 │ GET …/{id}            │   X-Internal-Key + X-User-Id                            │
 │◀── READY + segments ──│                                      │                  │
```

### 3.2 Backend (`trellis-learning-content`, feature `video`)

- **Bảng:**
  - `video_source`: mỗi video YouTube một dòng, gồm title và channel.
  - `video_transcript`: mỗi bộ (video, ngôn ngữ, ngôn ngữ dịch) một dòng.
  - Transcript là **bộ nhớ đệm dùng chung**: một trăm người dán cùng một link chỉ tốn một lần gọi YouTube.
  - Segment lưu dạng JSONB.
  - Migration: `learning-content/003-video-transcript.sql`, `004-video-transcript-roles.sql`, `dev/001-transcript-worker-user.sql`.
- **Endpoint:**
  - `POST /api/video-transcripts`: trả 202 khi PENDING, 200 khi đã có kết quả.
  - `GET /api/video-transcripts/{id}`.
  - `PUT /api/video-transcripts/{id}/result`: chỉ dành cho worker, cần quyền `video-transcript:record`.
- **Trạng thái:** `PENDING → READY | FAILED`. Mỗi lần cập nhật kèm điều kiện `version` (optimistic concurrency). Kết quả đầu tiên được giữ: worker gửi lại hay hai worker cùng trả lời thì lần sau chỉ nhận lại trạng thái hiện tại.
- **Thử lại:**
  - FAILED vì lỗi tạm thời (`UPSTREAM_BLOCKED`, `UPSTREAM_ERROR`) sẽ được yêu cầu lại sau `trellis.video.transcript.retry-delay` (PT15M).
  - PENDING quá `pending-timeout` (PT30M), ví dụ khi event bị mất, sẽ được phát event lần nữa.
- **Mã lỗi** (`failureCode`): `NO_CAPTIONS`, `VIDEO_UNAVAILABLE`, `LOGIN_REQUIRED`, `LANGUAGE_UNAVAILABLE`, `UPSTREAM_BLOCKED`, `UPSTREAM_ERROR`.
- **Bảo vệ:**
  - Feature flag `videoTranscripts`: tắt mặc định, chỉ bật ở profile dev.
  - Rate limit theo IP: `video-transcript-request` 10/phút.
  - Kiểm tra dữ liệu qua `ValidationPipeline`: video id 11 ký tự; ngôn ngữ nằm trong danh sách `LanguageCode`; tối đa 10.000 segment, 1.000 ký tự mỗi segment, 1.000.000 ký tự tổng.
- **Tạm thời:** `POST` và `GET` đang là `@PublicEndpoint`, vì các route video chưa có đăng nhập. Phải bỏ khi làm giai đoạn đăng nhập (xem §8).

### 3.3 Worker (`trellis-ai/apps/video-transcript`)

- **Nhận** `video.transcript.requested` v1. Trường bắt buộc: `transcriptId`, `videoId`, `language`, `translateTo`, `requestedAt`. Dùng inbox để không xử lý trùng.
- **Chọn track:** đúng ngôn ngữ trước, rồi tới ngôn ngữ gốc (`zh` khớp `zh-CN`). Phụ đề do người làm được ưu tiên hơn phụ đề tự động.
- **Lấy metadata** (title, channel) qua oEmbed.
- **Gửi kết quả** bằng `PUT /result` qua SDK `trellis_sdk`, dùng `InternalKeyProvider`. Header `X-Internal-Key` là khoá dùng chung với backend. Header `X-User-Id` là user dịch vụ `transcript-worker@example.test`, có role `transcript-worker`.
- **Xử lý lỗi:**
  - Lỗi không thể thử lại (không có phụ đề, video không tồn tại) được báo FAILED ngay.
  - Lỗi tạm thời được thử lại theo backoff. Đến lần thử cuối thì báo FAILED để transcript không kẹt ở PENDING.
  - Nếu backend từ chối một kết quả READY (4xx), worker báo `UPSTREAM_ERROR` rồi mới đưa message vào DLQ.
- **Cấu hình** (`VideoTranscriptConfig`):
  - `proxy_url`: để dành cho production, xem §6.3;
  - `request_timeout_s` (15);
  - `max_segments` (5000, tối đa 10.000).

## 4. Luồng 2: chế độ nghe (Whisper trong trình duyệt)

Dùng khi video không có phụ đề, hoặc server không lấy được. Người học mở `/video/<id>?track=listen`, hoặc bấm "Chép lời khi xem" trên màn hình lỗi.

1. `getDisplayMedia` xin chia sẻ **chính tab đang mở**, có kèm âm thanh. Track hình bị dừng ngay; thanh "đang chia sẻ tab" của Chrome là dấu hiệu đang ghi.
2. `MediaStreamTrackProcessor` đọc từng khung âm thanh và gộp về mono. `PhraseChunker` cắt thành các đoạn 3–10 giây, ưu tiên cắt ở chỗ im lặng 300 ms, và gắn mốc thời gian theo `getCurrentTime()` của player. Đoạn đang ghi bị đóng khi video dừng, tua, đổi tốc độ, hoặc tab im lặng.
3. Một **Web Worker** chạy `@huggingface/transformers` 4.3.2 với model `onnx-community/whisper-base`:
   - có WebGPU thì encoder fp32, decoder q4, tải khoảng 209 MB;
   - không có thì chạy WASM, q8.

   Kết quả có mốc thời gian được đặt lên timeline của video. Câu ảo khi có nhạc hoặc im lặng ("you", "thank you"…) bị bỏ.
4. Transcript được lưu trong **IndexedDB** của trình duyệt (`trellis-video-study`, kho `capturedTranscripts`). Hiện chưa lưu lên backend.
5. **CSP:** worker có chính sách riêng, gắn vào các file `/_next/static/*`. Chính sách này cho phép `huggingface.co`, `*.hf.co`, `*.huggingface.co`, `cdn.jsdelivr.net`, cùng `blob:` và `'wasm-unsafe-eval'`. Ngoài ra `display-capture` chỉ được cấp cho các route video.

**Hỗ trợ trình duyệt:** chạy trên Chrome và Edge máy tính. Firefox, Safari và điện thoại không ghi được âm thanh của tab, nên trang hiện thông báo "không hỗ trợ".

## 5. Luồng 3: dịch

### 5.1 Vì sao không dịch qua YouTube

Spike cho thấy bản dịch tự động của YouTube (`translate()`) gần như luôn bị chặn hoặc lỗi. Worker vẫn giữ trường `translateTo` trong contract, nhưng **nguồn dịch chính là trình duyệt**.

### 5.2 Dịch trên máy bằng Translator API của Chrome (138+)

- Ô "Dịch" có các mục "Dịch ngay trên máy" cho 12 ngôn ngữ: vi, en, es, zh, ja, ko, fr, de, pt, ru, id, th. Tên ngôn ngữ lấy từ `Intl.DisplayNames`.
- Mỗi câu chỉ dịch một lần. Bộ dịch được dùng chung cho cả trang và **không được truyền signal huỷ của effect**: Chrome sẽ huỷ luôn bộ dịch khi signal đó bị huỷ.
- Lần đầu dùng một cặp ngôn ngữ, Chrome phải tải gói ngôn ngữ, và chỉ cho tải sau một **thao tác của người dùng**. Nếu không có thao tác đó, Chrome báo `NotAllowedError`, khi ấy trang hiện nút "Tải gói dịch".
- Không có chữ nào rời khỏi máy người học, và không tốn tiền.

### 5.3 Lưu bản dịch lên backend để dùng chung

Khi một transcript của backend được dịch xong trên máy, web gửi bản dịch lên:

- `PUT /api/video-transcripts/{id}/translations/{language}`:
  - công khai, rate limit `video-transcript-translation` 20/phút;
  - **bản đầu tiên của mỗi ngôn ngữ được giữ**, lần gửi sau nhận lại bản đã lưu;
  - transcript phải ở trạng thái READY (nếu không: 409 `VIDEO_TRANSCRIPT_NOT_READY`);
  - ngôn ngữ đích phải khác ngôn ngữ gốc (nếu không: 400 `SAME_AS_SOURCE`);
  - segment phải khớp mốc thời gian của transcript từng cái một (nếu không: 400 `TIMELINE_MISMATCH`).
- `GET …/translations/{language}` trả bản đã lưu. `TranscriptView.availableTranslations` liệt kê các ngôn ngữ đã có bản lưu.
- Bảng `video_transcript_translation`: migration `005`; `engine` hiện chỉ có `BROWSER_ON_DEVICE`.
- Trên web, ngôn ngữ đã có bản lưu được gắn nhãn "Đã có bản dịch lưu sẵn". Bản đó **đọc được ở mọi trình duyệt**, kể cả trình duyệt không có Translator API.

## 6. Lưu kết quả học

### 6.1 Câu đã lưu và bài học

- Mỗi dòng transcript có nút lưu câu. Câu đã lưu nằm trong IndexedDB (kho `savedSentences`).
- Tab Luyện tập → "Câu đã lưu" dựng bài **điền một từ**. Mô hình bài học ở `lesson/sentenceLesson.ts`: danh sách bài tập, mỗi bài có một `kind`.
- Với tiếng Trung, Nhật, Hàn, từ chỉ cần dài 2 ký tự trở lên là có thể được chọn để ẩn.

### 6.2 Câu trả lời luyện tập

- Nút "Trả lời" có ở Điền từ, Chép chính tả và Câu đã lưu. Ở Nhại theo, việc tự chấm Khó / Ổn / Tốt được tính là trả lời (quy ra điểm 30 / 70 / 100). Không trả lời thì không gửi gì.
- `POST /api/video-practice/answers` ghi thêm vào `video_practice_answer` (migration `006`, không sửa dòng cũ). Bảng có index theo `(user_id, answered_at)` và `(learner_key, answered_at)`.
- **Người học là ai:**
  1. user native đã đăng nhập;
  2. chỉ ở dev: `userId` do web gửi, khi `trellis.video.practice.accept-client-user-id=true` (hiện web gửi user giả `"1"`);
  3. nếu không có cả hai: mã ẩn danh `learnerKey` do trình duyệt tự tạo.
- Web gom câu trả lời theo từng bài và gửi qua `useDebouncedCallback` (800 ms). Bấm nhiều lần liên tiếp chỉ gửi một lần; rời trang thì những câu đang chờ được gửi ngay.

### 6.3 Bản ghi âm

Bản ghi âm chỉ nằm trong bộ nhớ của lần học. Nó bị xoá khi người học chấm điểm, bỏ bản ghi, ghi lại, rời video, hoặc sau 30 phút.

`shared/recordingCache.ts` ghi rõ cờ admin cho tương lai (`videoRecordingStorage`):
- bật: tải bản ghi lên R2 qua URL do backend cấp sẵn;
- tắt: giữ cách lưu tạm rồi xoá như hiện nay.

## 7. Cách chạy và triển khai

### 7.1 Chạy toàn bộ trên máy

```bash
# trellis-backend: Postgres + Kafka
docker compose -f build-logic/docker/compose.yml --profile full up -d --wait postgres kafka
# Tạo topic (một lần)
TRELLIS_SETUP_ENABLED=true TRELLIS_SETUP_KAFKA_TOPICS=true SPRING_MAIN_WEB_APPLICATION_TYPE=none \
  TRELLIS_EVENTS_TRANSPORT=kafka ./gradlew :trellis-app:bootRun
# Backend
TRELLIS_EVENTS_TRANSPORT=kafka TRELLIS_INTERNAL_KEY=<khoá-dev> ./gradlew :trellis-app:bootRun
```

```bash
# trellis-ai: worker (user dev transcript-worker có id 4 trên database mới)
TRELLIS_EVENTS_TRANSPORT=kafka TRELLIS_KAFKA_BOOTSTRAP_SERVERS=localhost:19092 \
TRELLIS_API_URL=http://localhost:8080 TRELLIS_API_INTERNAL_KEY=<khoá-dev> \
TRELLIS_API_DELEGATED_USER_ID=<id user transcript-worker> \
uv run trellis worker run video-transcript
```

```bash
# trellis-web: .env.local
TRELLIS_BACKEND_URL=http://localhost:8080
NEXT_PUBLIC_MOCK_DOMAINS=false
npm run dev
```

Không có backend thì web chạy với mock: `NEXT_PUBLIC_MOCK_DOMAINS=true`, có domain `video` giả lập transcript, bản dịch và câu trả lời.

### 7.2 Biến môi trường và cấu hình

| Repo | Khoá | Ý nghĩa |
| --- | --- | --- |
| backend | `TRELLIS_FEATURE_VIDEO_TRANSCRIPTS` | Bật tính năng (mặc định `false`, dev `true`) |
| backend | `TRELLIS_INTERNAL_KEY` | Khoá dùng chung với worker (bí mật) |
| backend | `TRELLIS_VIDEO_TRANSCRIPT_RETRY_DELAY`, `…_PENDING_TIMEOUT` | PT15M, PT30M |
| backend | `TRELLIS_VIDEO_PRACTICE_ACCEPT_CLIENT_USER_ID` | **Chỉ dev**, mặc định `false` |
| backend | `trellis.rate-limit.policies.video-*` | 10, 20, 60 lần/phút theo IP |
| worker | `TRELLIS_API_URL`, `TRELLIS_API_INTERNAL_KEY`, `TRELLIS_API_DELEGATED_USER_ID` | Gọi backend với tư cách user dịch vụ |
| worker | `TRELLIS_EVENTS_TRANSPORT`, `TRELLIS_KAFKA_BOOTSTRAP_SERVERS`, `TRELLIS_DATABASE_URL` | Kafka và inbox |
| web | `TRELLIS_BACKEND_URL`, `NEXT_PUBLIC_MOCK_DOMAINS` | BFF và mock |

### 7.3 Lưu ý khi đưa lên production

- **IP bị YouTube chặn:**
  - cấu hình `proxy_url` của worker (proxy dân dụng);
  - hoặc chuyển sang thư viện video do admin tuyển chọn, lấy transcript một lần rồi lưu đệm.
- **Model và runtime tải từ máy chủ ngoài** (Hugging Face, jsDelivr): nếu chính sách bảo mật không cho phép, hãy tự host các file `.wasm`/`.mjs` và model (khoảng 200 MB), rồi rút gọn CSP của worker.
- **Khoá nội bộ** `TRELLIS_INTERNAL_KEY` phải đặt trong secret store và dùng chung giữa backend và worker.
- **Topic Kafka** `video.transcript.requested` được tạo bằng job setup (`trellis.setup.topics`).
- **Gói contract:** bản sao `trellis_sdk/generated` bên trellis-ai là giải pháp tạm. Khi `trellis-contracts` được phát hành lên PyPI thì thay bản sao này bằng dependency có ghim phiên bản.

## 8. Giới hạn hiện tại và việc tiếp theo

| Việc | Vì sao | Ghi chú |
| --- | --- | --- |
| Đăng nhập cho route video | Endpoint công khai, user giả và mã ẩn danh đều là giải pháp tạm | Bỏ `@PublicEndpoint`; gắn dữ liệu của `learnerKey` vào tài khoản |
| Đưa dữ liệu học lên backend | Câu đã lưu, bản chép lời của chế độ nghe và video gần đây mới chỉ nằm trong trình duyệt | "Bước 2" trong plan |
| API đọc tiến độ và ôn tập | `video_practice_answer` đã có index sẵn | Màn tiến độ, ôn tập lặp lại ngắt quãng |
| Kiểm duyệt bản dịch | Người gửi đầu tiên có thể gửi nội dung sai | Cần đăng nhập, quyền kiểm duyệt hoặc báo cáo |
| Proxy hoặc thư viện tuyển chọn | YouTube chặn IP máy chủ | §7.3 |

## 9. Bản đồ code

| Repo | Đường dẫn | Nội dung |
| --- | --- | --- |
| backend | `trellis-learning-content/src/main/java/io/trellis/learningcontent/{api,application/video,domain/video,infrastructure/persistence,web/rest}` | Toàn bộ feature `video` |
| backend | `trellis-learning-content/src/main/resources/db/changelog/learning-content/003…006` | Migration |
| backend | `contracts/events/video.transcript.requested/v1.schema.json`, `contracts/openapi/openapi.json` | Contract |
| backend | `contracts/codegen/python/generate_sdk.py` | Script sinh client Python (`endpoints/`, `models/`, `resources/`) |
| ai | `apps/video-transcript/src/trellis_video_transcript/{action,youtube,oembed,sink,worker}.py` | Worker |
| ai | `packages/trellis-sdk/src/trellis_sdk/{auth.py,generated/}` | Xác thực bằng khoá nội bộ, SDK sinh ra |
| web | `src/entities/learning/videoStudy/videoStudy.{api,queries,mapping}.ts` | Lớp dữ liệu |
| web | `src/features/learning/learner/video/{capture,translation,lesson,practice}/` | Chế độ nghe, dịch, bài học, câu trả lời |
| web | `src/features/learning/learner/video/pages/Video{Library,Study}Page.tsx` | Hai màn hình |
| web | `next.config.ts`, `src/shared/constants/speechModel.constants.ts` | CSP của worker và route video |
