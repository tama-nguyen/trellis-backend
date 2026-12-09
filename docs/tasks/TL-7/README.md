# TL-7 — [EPIC-06] Search & Content Ingestion

Jira: [TL-7](https://tama-nguyen.atlassian.net/browse/TL-7)

Observed 2026-12-08: Jira **To Do**. Không có story nào cho YouTube transcript hay shadowing,
nên plan tạm đặt dưới epic này. Liên quan: TL-9 (practice), TL-58 (pronunciation audio).
Không thay đổi trạng thái Jira, không tạo ticket.

| Document | Purpose and status | Affected areas | Relevant commits |
| --- | --- | --- | --- |
| [YouTube transcript và shadowing](plan-youtube-transcript-shadowing.md) | Plan hiện hành: giải pháp cho các điểm chặn (B1–B4), quyết định owner D1–D6 (2026-12-08), mock UI (M0–M3), rồi tích hợp end-to-end chưa đăng nhập (E0–E5); chưa triển khai | trellis-web: route `(video-study)/video`, entity `learning/videoStudy`, header riêng cho route video (CSP `frame-src`/`script-src`/`img-src`, `Referrer-Policy`, `Permissions-Policy` microphone), flag `videoStudy`, i18n `videoStudy`, mock domain `video`. trellis-backend: `trellis-learning-content` feature `video`, bảng `video_source`/`video_transcript`, REST `/api/video-transcripts`, event `video.transcript.requested` v1, quyền `video-transcript:record`, flag `videoTranscripts`, rate-limit `video-transcript-request`, user dev `transcript-worker`. trellis-ai: worker `apps/video-transcript`, SDK internal-key auth (`TRELLIS_API_INTERNAL_KEY`, `TRELLIS_API_DELEGATED_USER_ID`), `youtube-transcript-api` | Evidence baseline: backend `5bf7a12` (main `37710e5`), web `e502a3c`, ai `8646ea3`; web: mock M0–M3 đã làm, chưa commit, trên branch local `feat/TL-7-video-study-mock` (base `e502a3c`) |
