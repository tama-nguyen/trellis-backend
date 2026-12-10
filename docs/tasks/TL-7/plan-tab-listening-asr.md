# TL-7 — Chế độ nghe: chép lời bằng Whisper trong trình duyệt

Trạng thái: đã làm trên trellis-web, branch `feat/TL-7-video-study-mock`, chưa commit khi viết.
Bổ sung cho [plan YouTube transcript và shadowing](plan-youtube-transcript-shadowing.md); không
thay thế plan đó.

## Vì sao

Worker lấy phụ đề YouTube (E3) bị chặn khi chạy từ IP máy chủ. Owner chọn (2026-12-10) thêm một
đường khác, không cần upload file:

- Trang ghi âm thanh của chính tab trong lúc video phát.
- Whisper chạy ngay trong trình duyệt và chép lời.
- Bản chép lời chỉ lưu trong trình duyệt (IndexedDB), không gửi lên backend.

## Luồng

1. Người học mở một video chưa có transcript. Có hai lối vào:
   - nút **Chép lời khi xem** trên màn hình lỗi `noCaptions`/`upstreamBlocked` của thư viện;
   - mở trực tiếp `/video/<id>?track=listen`.
2. Bấm **Bắt đầu nghe**.
   - `getDisplayMedia` ưu tiên tab hiện tại (`preferCurrentTab`); track hình bị dừng ngay, chỉ giữ track âm thanh.
   - Thanh "đang chia sẻ tab" của trình duyệt là dấu hiệu đang ghi.
3. Đọc âm thanh:
   - `MediaStreamTrackProcessor` đọc từng khung, gộp về mono.
   - `PhraseChunker` cắt thành đoạn 6–20 giây, ưu tiên cắt ở khoảng lặng.
   - Thời gian bắt đầu của mỗi đoạn lấy từ `getCurrentTime()` của player.
   - Đoạn bị đóng khi video dừng, tua, đổi tốc độ, hoặc tab im lặng (có watchdog 400 ms).
4. Web Worker chạy `@huggingface/transformers` 4.3.2 với `onnx-community/whisper-base`:
   - WebGPU nếu có (encoder fp32, decoder q4, tải khoảng 209 MB);
   - nếu không, WASM (q8).
   Kết quả có timestamp được đặt lên timeline video, nhân theo tốc độ phát.
5. Mỗi lần có kết quả, các segment mới thay phần đã nghe trong cùng khoảng thời gian, rồi lưu vào
   IndexedDB (`trellis-video-study` / `capturedTranscripts`, khoá `videoId`). Tua lại và phát lại
   một đoạn sẽ chép đè đoạn đó.

## Thay đổi chính (trellis-web)

| Khu vực | Nội dung |
| --- | --- |
| `features/learning/learner/video/capture/` | worker, giao thức message, đọc âm thanh tab, cắt đoạn, ghép segment, lưu IndexedDB, hook `useTabTranscription`, `CapturePanel` |
| `VideoStudyPage` | video id hợp lệ nhưng không có fixture hay file upload sẽ mở track `listen` (kind `captured`) |
| `useYouTubePlayer` | thêm `samplePlayback()` đọc vị trí và tốc độ ngay lúc gọi |
| `next.config.ts` | CSP riêng cho `/_next/static/*` (xem rủi ro); `display-capture=()` toàn site, `(self)` cho route video |
| `package.json` | `@huggingface/transformers` 4.3.2 (pin chính xác); `allowScripts` từ chối postinstall của `onnxruntime-node` và `protobufjs` |
| i18n | `videoStudy.capture.*`, `trackKinds.captured`, `failed.listen` (vi, en, zh) |

## Đã kiểm chứng (2026-12-10)

- `typecheck`, `lint`, `format:check`, `i18n:check`, `npm test`, `contracts:check` và
  `npm run build` (webpack) đều qua.
- Chạy trong trình duyệt tích hợp, với `getDisplayMedia` được thay bằng một luồng giọng nói tạo
  bằng `say`, vì trình duyệt này không có hộp thoại chia sẻ tab:
  - mô hình tải qua CSP mới và chạy trên WebGPU;
  - hai câu được chép đúng ở mốc 0:01 và 0:06 khi video đang phát;
  - tải lại trang vẫn còn bản chép lời; nút Xoá hoạt động;
  - nút trên màn hình lỗi của thư viện dẫn tới `?track=listen`.
- **Chưa kiểm** với hộp thoại chia sẻ tab thật trên Chrome/Edge, nên chưa biết Chrome có gửi
  khung im lặng hay không. Watchdog xử lý được cả hai trường hợp.
- Cũng chưa kiểm: đường WASM, và độ trễ trên máy yếu.

## Rủi ro và việc còn lại

- **Host bên ngoài khi chạy:**
  - model tải từ `huggingface.co` và `*.hf.co`;
  - runtime ONNX tải từ `cdn.jsdelivr.net`.

  CSP của worker cho phép đúng các host này, cộng `blob:` và `'wasm-unsafe-eval'`. Header này
  gắn cho mọi file dưới `/_next/static/*`, nhưng chỉ có tác dụng với worker. Muốn bỏ host ngoài
  thì tự host file `.wasm`/`.mjs` và model (cần quyết định chỗ lưu khoảng 200 MB).
- Chỉ hoạt động trên Chrome/Edge máy tính. Firefox, Safari và điện thoại sẽ thấy thông báo
  "không hỗ trợ".
- Whisper base chép tốt tiếng Anh rõ, kém hơn với nhạc nền và giọng chồng nhau. Đoạn chỉ chứa nhạc
  hoặc im lặng bị bỏ.
- Bundle budget đang thất bại ở các route không liên quan và chưa có mục cho route video. File
  budget đã cũ từ trước thay đổi này. Việc cập nhật budget là một thay đổi riêng theo AGENTS.md.
- Không có test tính năng (T5).

## Cập nhật 2026-12-10: E4/E5, phản hồi trực tiếp, dịch trên máy, CJK

### E4 — web nối backend thật

- `entities/learning/videoStudy/`:
  - `videoStudy.api.ts`: `POST /api/video-transcripts` và `GET /api/video-transcripts/{id}`.
  - `videoStudy.queries.ts`: tự hỏi lại mỗi 1,5 giây khi còn `PENDING`.
  - `videoStudy.mapping.ts`: chuyển `TranscriptView` của backend sang mô hình màn hình học.
- Thêm mock domain `video` (`mocks/video.handlers.ts`), giả lập `pending → ready` và các mã lỗi.
  Chế độ mock và backend thật dùng chung một đường code.
- Trang thư viện:
  - gửi `{videoId, language}` (thêm ô chọn ngôn ngữ);
  - hiện READY hoặc màn hình lỗi;
  - mở trang học bằng `?transcript=<id>`.
- Thêm mã lỗi web `languageUnavailable` và `upstreamError`. Hai mã này cùng `noCaptions` và
  `upstreamBlocked` có thêm lối vào chế độ nghe.
- Ngôn ngữ học thêm `zh`, `ja`, `ko`; backend đã chấp nhận sẵn các mã này.

### E5 — chạy thử end-to-end trên local (Chrome 158 thật)

Hạ tầng:
- Postgres và Kafka từ `compose.yml`, chạy trong Docker.
- Backend nhánh `feat/TL-7-video-transcripts`, dùng database riêng `trellis_tl7`.
- Topic Kafka tạo bằng job setup: `TRELLIS_SETUP_ENABLED=true TRELLIS_SETUP_KAFKA_TOPICS=true`.
- Worker chạy với `TRELLIS_API_DELEGATED_USER_ID=4`.
- Web dùng `.env.local`: `TRELLIS_BACKEND_URL` trỏ tới backend, `NEXT_PUBLIC_MOCK_DOMAINS=false`.

| Kịch bản | Kết quả |
| --- | --- |
| Video TED `arj7oStGLkU`, tiếng Anh | PENDING rồi READY sau vài giây; 315 câu; bấm mốc 0:30 thì tua đúng; tô sáng câu đang phát khớp phụ đề YouTube |
| Cùng video, `zh` / `ja` / `ko` | READY. Worker chọn track `zh-CN`, `ja`, `ko`; màn hình hiện tiếng Nhật |
| Id không tồn tại `zzzzzzzzzzz` | `VIDEO_UNAVAILABLE`, màn hình "Video này không xem được" |
| Chế độ nghe, chia sẻ tab thật (owner bấm Chia sẻ) | Whisper chép câu theo mốc thời gian video |
| Dịch trên máy en→vi, ja→vi | Translator API của Chrome tải gói ngôn ngữ rồi dịch song ngữ |

Ghi chú:
- Worker lấy được phụ đề từ IP dân dụng. IP máy chủ vẫn bị chặn như trong spike.
- Bấm vào một câu **trước** lần phát đầu tiên thì YouTube bỏ qua lệnh tua. Lỗi này có từ trước,
  chưa sửa.

### Phản hồi khi nghe, theo góp ý của owner

- Đoạn cắt ngắn hơn: 3–10 giây (trước là 6–20), khoảng lặng 300 ms.
- Bỏ câu ảo Whisper hay sinh ra khi nhạc hoặc im lặng ("you", "thank you"…), nhưng chỉ khi đó là
  toàn bộ kết quả của một đoạn.
- Thanh mức âm thanh 5 vạch.
- Cuối transcript có các dòng trực tiếp: "Đang chép 0:25–0:31" (chấm nhảy) và "Đang nghe… N giây".
- Có thông báo khi chưa nghe thấy âm thanh.
- Chỉnh lại kiểu dáng:
  - số liệu phiên học thành các thẻ có icon;
  - ô chọn "Học → Dịch" có mũi tên;
  - bảng nghe gọn thành một hàng khi đã có câu.

### Dịch bằng Translator API (Chrome 138+)

- Tuỳ chọn "Dịch ngay trên máy" trong ô Dịch, cho 12 ngôn ngữ đích.
- Tên ngôn ngữ lấy từ `Intl.DisplayNames`.
- Mỗi câu chỉ dịch một lần; câu mới của chế độ nghe được dịch ngay khi xuất hiện.
- Chrome chỉ tải gói ngôn ngữ sau một thao tác của người dùng. Vì vậy khi mở thẳng bằng URL, trang
  hiện nút "Tải gói dịch".
- Bản dịch chỉ nằm trong bộ nhớ của trang, chưa được lưu.

### Trình duyệt hỗ trợ

| Trình duyệt | Phụ đề từ backend | Chế độ nghe (ghi âm tab + Whisper) | Dịch trên máy |
| --- | --- | --- | --- |
| Chrome máy tính | Có | Có | Có (138+) |
| Edge máy tính | Có | Có (cùng nhân Chromium); chưa thử | Chưa chắc: API dịch của Edge còn thử nghiệm |
| Brave, Opera, Arc | Có | Có thể (nhân Chromium); chưa thử | Không chắc |
| Firefox | Có | Không: không ghi được âm thanh tab và không có `MediaStreamTrackProcessor` | Không |
| Safari, mọi trình duyệt trên điện thoại | Có | Không | Không |

## Cập nhật 2026-12-10: lưu bản dịch lên backend (bước 1 của đề xuất)

Owner chọn làm theo đề xuất:
- **Bước 1, làm ngay:** lưu bản dịch máy lên backend.
- **Bước 2, khi đã có đăng nhập:** lưu bản chép lời Whisper.

Bước 1 đã xong.

**Backend** (`trellis-learning-content`, feature `video`):
- Migration `005-video-transcript-translation.sql` tạo bảng `video_transcript_translation`:
  - mỗi bản ghi là một cặp (transcript, ngôn ngữ đích), có ràng buộc unique trên cặp này;
  - `engine` hiện chỉ nhận `BROWSER_ON_DEVICE`;
  - `segments` lưu dạng JSONB;
  - không có khoá ngoại (theo ADR 0004).
- Hai endpoint mới:
  - `PUT /api/video-transcripts/{id}/translations/{language}`: công khai, giới hạn theo IP qua
    policy `video-transcript-translation` 20/PT1M.
  - `GET /api/video-transcripts/{id}/translations/{language}`: công khai.
- Quy tắc lưu:
  - bản dịch **đầu tiên** của mỗi ngôn ngữ được giữ; lần gửi sau nhận lại bản đã lưu;
  - transcript phải ở trạng thái READY (nếu không: 409 `VIDEO_TRANSCRIPT_NOT_READY`);
  - ngôn ngữ đích phải khác ngôn ngữ gốc (nếu không: 400 `SAME_AS_SOURCE`);
  - các segment phải khớp mốc thời gian của transcript từng cái một (nếu không: 400
    `TIMELINE_MISMATCH`);
  - giới hạn kích thước giống kết quả của worker.
- `TranscriptView` có thêm `availableTranslations`.
- Các gói contract (openapi, npm, python) đã sinh lại.
- `./gradlew build` qua.

**Web:**
- Khi một transcript của backend được dịch xong trên máy, trang tự gửi bản dịch lên backend.
- Ô Dịch đánh dấu ngôn ngữ đã có bản lưu là "Đã có bản dịch lưu sẵn". Chọn ngôn ngữ đó thì trang
  đọc từ backend, nên dùng được cả ở trình duyệt không có Translator.
- Bản dịch của chế độ nghe vẫn chỉ nằm trong trình duyệt, vì bản chép lời đó chưa được lưu lên
  backend.
- Mock domain `video` có thêm hai route GET/PUT bản dịch.

**Đã kiểm chứng:**
- Gọi API bằng curl: sai mốc thời gian → 400; lưu → 200; gửi lần hai → nhận lại bản đầu; trùng
  ngôn ngữ gốc → 400; không có bản dịch → 404.
- Trên Chrome: transcript tiếng Trung được dịch sang tiếng Việt rồi tự lưu (242 câu); tải lại trang
  thì đọc từ backend, không dịch lại.
- Trình duyệt tích hợp của app hiện ngay bản đã lưu mà không cần tải gói ngôn ngữ.

**Rủi ro còn lại:**
- Người gửi đầu tiên có thể là spam. Mốc thời gian bắt buộc khớp làm việc gửi rác khó hơn, nhưng
  không chặn được nội dung sai.
- Chưa có cách xoá hay thay một bản dịch xấu, trừ khi sửa thẳng trong database.
- Cả hai điểm trên cần có đăng nhập, quyền kiểm duyệt hoặc cơ chế báo cáo.
- Bản mirror contract trong trellis-ai (`contracts-snapshot`, SDK đã sinh) chưa được làm mới. Worker
  không dùng endpoint dịch, và model đọc bỏ qua trường lạ, nên hiện không có lỗi.

## Cập nhật 2026-12-10: lưu câu thành bài học, bộ nhớ tạm cho bản ghi âm

**Lưu câu** (`features/learning/learner/video/lesson/`):
- Mỗi dòng transcript có nút đánh dấu: hiện khi rê chuột, luôn hiện khi câu đã được lưu.
- Trong các bài luyện có nút "Lưu câu".
- Câu đã lưu nằm trong IndexedDB của trình duyệt (`trellis-video-study` phiên bản 2, kho
  `savedSentences`, khoá `<videoId>:<startMs>`), kèm bản dịch đang hiện lúc lưu.
- Khi có đăng nhập, phần này chuyển lên backend cùng các dữ liệu học khác.
- Module IndexedDB dùng chung được tách ra `shared/studyDatabase.ts`; bản chép lời của chế độ nghe
  cũng dùng module này.

**Mô hình bài học** (`sentenceLesson.ts`):
- Bài học gồm danh sách bài tập, mỗi câu đã lưu là một bài tập.
- Hiện chỉ có loại `fillBlank`: ẩn một từ, người học nghe đoạn đó trong video rồi gõ lại.
- Câu không có từ nào đủ dài để ẩn sẽ bị bỏ qua.
- Thêm loại bài khác (chép chính tả, nhại theo câu đã lưu) thì chỉ cần thêm `kind`.
- Luyện tập có thêm chế độ thứ tư, "Câu đã lưu": thanh tiến độ, bản dịch làm gợi ý, bài điền từ,
  và danh sách câu kèm nút tua và bỏ lưu.
- `buildCloze` sửa thêm hai điểm:
  - từ tiếng Trung, Nhật, Hàn chỉ cần dài 2 ký tự trở lên (trước đây 4, nên câu CJK không có ô
    trống nào);
  - nhận tham số `maxBlanks`.

**Bản ghi âm** (`shared/recordingCache.ts`):
- Không tải bản ghi lên đâu cả. Bản ghi được giữ trong bộ nhớ của lần học này, theo từng câu.
- Bản ghi bị xoá khi người học:
  - chấm điểm lần nhại (bước cuối);
  - bỏ bản ghi hoặc ghi lại;
  - rời video;
  - hoặc sau 30 phút nếu quên tab.
- Comment trong file ghi rõ cờ admin sau này (ví dụ `videoRecordingStorage`, mặc định tắt):
  - bật: tải bản ghi lên R2 qua URL do backend cấp sẵn, và để rule vòng đời của backend lo việc
    xoá;
  - tắt: giữ nguyên cách tạm giữ rồi xoá như hiện nay.
- `ACTIVE_RECORDING_STORAGE` hiện cố định là `cache`.

**Đã kiểm chứng trên Chrome:**
- Lưu 3 câu tiếng Trung; tải lại trang vẫn còn.
- Bài "Câu đã lưu" ẩn từ "问题"; điền đúng thì báo "Đúng 1/1".

**Chưa kiểm:** ghi âm thật (cần cấp quyền micro).

## Cập nhật 2026-12-10: lưu câu trả lời luyện tập lên backend

**Owner yêu cầu:**
- Câu trả lời luyện tập được lưu lên backend, để dùng cho việc học của người dùng sau này.
- Chỉ lưu khi người học thật sự trả lời, qua một nút "Trả lời" rõ ràng; phía web có debounce.
- Bản chất dữ liệu thuộc về `user_id`. Luồng đăng nhập cho phần này chưa có, nên tạm thời web gửi
  một user giả.

**Backend:**
- Migration `006-video-practice-answer.sql` tạo bảng `video_practice_answer`:
  - gồm `user_id`, `learner_key` (UUID, ít nhất một trong hai phải có), `youtube_video_id`,
    `transcript_id` (có thể trống với bản chép lời của chế độ nghe), `language`, `exercise_kind`
    (`FILL_BLANK`, `DICTATION`, `SHADOWING`), đoạn câu, `sentence`, `answers` (JSONB),
    `correct_count`, `total_count`, `score` (0–100), `answered_at`;
  - chỉ ghi thêm, không sửa;
  - có index theo `(user_id, answered_at)` và `(learner_key, answered_at)`.
- Endpoint `POST /api/video-practice/answers`: công khai, giới hạn theo IP qua
  `video-practice-answer` 60/PT1M; trả 201.
- Kiểm tra dữ liệu gửi lên:
  - phải có ít nhất một câu trả lời không trống (nếu không: `UNANSWERED`);
  - giới hạn kích thước và số lượng;
  - ngôn ngữ phải nằm trong danh sách hỗ trợ;
  - `transcriptId`, nếu có, phải là transcript có thật.
- `user_id` được lấy theo thứ tự:
  1. user native đã đăng nhập;
  2. **chỉ ở dev**: `userId` web gửi lên, khi `trellis.video.practice.accept-client-user-id=true`
     (mặc định false, chỉ profile dev bật);
  3. nếu không có cả hai: dùng `learnerKey`.
- Cả hai cách tạm thời (`userId` do web gửi và `learnerKey`) đều bỏ khi có luồng đăng nhập.

**Web:**
- Nút "Kiểm tra" của Điền từ, Chép chính tả và bài Câu đã lưu đổi thành **"Trả lời"**, bị khoá khi
  chưa nhập gì.
- Ở bài Nhại theo, chọn Khó / Ổn / Tốt được tính là trả lời, quy ra điểm 30 / 70 / 100.
- `practice/usePracticeAnswers.ts` gom câu trả lời theo từng bài (loại bài và câu), rồi gửi qua
  `useDebouncedCallback` sau 800 ms.
- Rời trang thì những câu trả lời còn đang chờ debounce được gửi ngay.
- `practice/mockLearner.ts` gửi `MOCK_PRACTICE_USER_ID = "1"`, có ghi điều kiện để bỏ;
  `practice/learnerKey.ts` giữ mã ẩn danh trong localStorage.
- Bỏ qua câu trả lời của file phụ đề tải lên, vì không biết ngôn ngữ.
- Mock domain `video` có route `POST` tương ứng.

**Đã kiểm chứng:**
- Gọi API bằng curl: câu trả lời trống → 400; không có user lẫn key → 400; `userId` giả → 201 và
  `user_id = 1`.
- Trên Chrome: nút Trả lời bị khoá khi trống; bấm 3 lần liên tiếp chỉ tạo **một** dòng, với
  `user_id = 1` và có `learner_key`.
- `./gradlew build` qua; các kiểm tra của web qua.

**Chưa có:** API đọc lịch sử câu trả lời và màn hình tiến độ; khi làm sẽ dùng hai index trên.

## Cập nhật 2026-12-10: tách gói Python sinh từ contract

Theo góp ý của owner: các file trong `contracts/packages/python/src/trellis_contracts/api` đang ôm
quá nhiều việc. Trước đây `models.py` có 525 dòng (51 class) và `resources.py` có 467 dòng.

Đã sửa `contracts/codegen/python/generate_sdk.py`; các file sinh ra không sửa tay:
- `api/models/<tag>.py`: model mà các thao tác của một tag dùng tới, tính cả trực tiếp lẫn gián
  tiếp (enum nội tuyến cũng được tính).
- `api/models/common.py`: model dùng chung cho nhiều tag, hoặc không tag nào dùng.
- `api/resources/<tag>.py`: mỗi tag một resource class.
- `api/resource_registry.py`: `GeneratedResources`. `client.py` (viết tay) giờ import từ file này.

File lớn nhất giờ còn 159 dòng (`models/video_transcript.py`).

**Đã kiểm chứng:**
- `generate.sh --check` báo các file đã khớp ("up to date").
- Import được cả 19 module; đọc thử một `TranscriptView` qua `TrellisApi`.
- `mypy --strict` không có lỗi.

**Sửa thêm:** `pyproject.toml` khai báo `pydantic[email]`. Model có dùng `EmailStr`, nên trước đây
gói bị lỗi khi import nếu máy thiếu `email-validator`.

**Việc tiếp theo (trellis-ai):** bản sao SDK của trellis-ai vẫn theo bố cục cũ (`generated/models.py`,
`generated/resources.py`). Khi làm mới bản sao đó, cần đổi các import:
- `trellis_sdk/client.py`: `GeneratedResources`;
- `apps/video-transcript/.../sink.py`: `models` và `VideoTranscriptResource`.
