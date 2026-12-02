# Cardroid – AI Software Factory

Cập nhật: 02/12/2026 · Trạng thái: **đã dựng, chờ bật** (`FACTORY_ENABLED`). Hướng dẫn cài đặt và vận hành cho người nằm ở `docs/factory-setup.md`; quy tắc cho agent nằm ở `CLAUDE.md`. Cách tổ chức giống MoneyMates, khác ở chỗ **chỉ có nhánh `main`** và **không có bản build hằng đêm**.

## Ý tưởng

Người chỉ chuẩn bị đầu vào (`docs/`, ca golden), còn 4 AI agent — **BA, Tech Lead, Dev, Tester** — tự tạo ticket, code, review, merge và kiểm tra trên GitHub. Mỗi role là một agent với prompt riêng (`.claude/agents/`) và các skill dùng chung (`.claude/skills/`).

- Tất cả agent chạy bằng **Claude Code GitHub Actions** dưới một danh tính GitHub (app Claude), xác thực bằng **gói Claude Pro** của chủ repo.
- **Agent chỉ đọc, viết code và ghi kết quả vào `.factory/result.json`.** Việc đổi label, đặt commit status, merge và đóng ticket do script của workflow làm (`scripts/factory/`). Mỗi script xong việc thì gọi workflow của bước tiếp theo (`workflow_dispatch`).
- **Dev chia theo phần của app**: **Dev App** (màn hình điện thoại, dịch vụ nền, logic cảnh báo, vẽ ô trên xe), **Dev Reader** (bộ đọc bong bóng chạy qua Shizuku), **Dev Fullstack** (ticket chạm cả hai, hạ tầng build và test, nhận thêm việc). Mặc định 2 Dev chạy song song (`MAX_PARALLEL_DEVS`), vì code ít file nên dễ conflict.
- **Mô hình:** BA và bước lên plan của Dev dùng **Opus**; bước code, Tech Lead và Tester dùng **Sonnet**. Đổi trong `.github/factory.env`.

## Hai cấp ticket

| Cấp | Ai tạo | Nội dung | Ai làm |
| --- | --- | --- | --- |
| **Ticket tính năng** | BA | Người dùng thấy gì trên xe hoặc điện thoại; tiêu chí chấp nhận từ đầu đến cuối | Sau triage thành **ticket cha** (`type:epic`), không giao cho Dev |
| **Sub-ticket** | Tech Lead | Một PR cho một khu vực (`area:app` / `area:reader` / `area:infra`, hoặc cả hai) có `Parent: #N`, `Depends on #N` | Dev App, Reader hoặc Fullstack |

BA chỉ tạo ticket cho mục **"Việc tiếp theo"** trong `docs/plan.md`; mục "Đã có (1.0.1)" không tạo ticket. Khi mọi sub-ticket đã đóng, **BA kiểm tra ticket cha từ đầu đến cuối** rồi mới đóng (đổi bằng `BA_VERIFIES_FEATURES`).

### App làm trước với số giả, ticket tích hợp làm sau

Khi tính năng cần bộ đọc đọc thêm một thứ mới, Dev App không phải chờ Dev Reader:

| Ticket | Khu vực | Phụ thuộc | Nội dung |
| --- | --- | --- | --- |
| **Reader** | `area:reader` | ca golden người thêm trước | Bộ đọc nhận thứ mới, chứng minh bằng ca golden |
| **App** | `area:app` | **không phụ thuộc ticket Reader** | Logic và hình vẽ chạy với bảng số giả (`LiveAlert.fake`, trang "Thử với số giả") |
| **Tích hợp** | cả hai (Dev Fullstack) | **cả App và Reader** | Nối số đọc thật vào, kiểm tra đường "?" và "Mất tín hiệu" |

## Vai trò

| Agent | Kích hoạt khi | Việc làm |
| --- | --- | --- |
| **BA** (Opus) | Push thay đổi yêu cầu trong `docs/` (không tính `factory-setup.md`, `ai-software-factory.md`, `design/`), hoặc chạy tay | Tạo ticket tính năng còn thiếu từ backlog, không trùng, tối đa `MAX_BA_ISSUES_PER_RUN` mỗi lần; kiểm tra ticket cha khi xong |
| **Tech Lead – Triage** (Sonnet) | Có issue `status:triage` | Làm rõ, chia sub-ticket theo khu vực, gắn phụ thuộc, loại, ưu tiên |
| **Tech Lead – Phân công** (Sonnet) | Có Dev rảnh hoặc ticket mới `ready`; quét dự phòng 30 phút | Giao ticket đúng chuyên môn, không trùng file với việc đang làm |
| **Dev App / Reader / Fullstack** | Được giao, cần sửa, CI đỏ, conflict | Plan (Opus), code + test (Sonnet), mở PR vào `main`, sửa theo review, rebase |
| **Tech Lead – Review** (Sonnet) | CI chạy xong trên PR | CI đỏ thì trả về; xanh thì review theo tiêu chí và quy tắc; ổn thì đặt check `tech-lead-review` xanh và squash merge vào `main` |
| **Tester** (Sonnet) | Sau mỗi merge vào `main` | Chạy CI trên `main`, đối chiếu từng tiêu chí với code và kết quả test; đạt thì đóng, lỗi thì tạo bug, cần máy thật thì ghi vào checklist |

## Flow một tính năng

```mermaid
flowchart TD
    D["Push docs/ hoặc chạy tay"] --> BA["BA: ticket tính năng<br/>status:triage"]
    BA --> TL1["Tech Lead triage: chia sub-ticket App / Reader / infra"]
    TL1 -->|"status:ready"| TL2["Tech Lead phân công"]
    TL1 -->|"ticket gốc"| PAR["Ticket cha type:epic"]
    TL2 --> DEV["Dev: plan + code + test<br/>PR vào main"]
    DEV --> CI["CI: build APK, unit, golden, ci-gate"]
    CI -->|"đỏ"| DEV
    CI -->|"xanh"| TL3{"Tech Lead review"}
    TL3 -->|"cần sửa"| DEV
    TL3 -->|"ổn"| M["Squash merge vào main<br/>status:testing"]
    M --> T{"Tester kiểm tra trên main"}
    T -->|"đạt"| DONE["Đóng sub-ticket"]
    T -->|"lỗi"| BUG["Bug status:triage"] --> TL1
    T -->|"cần điện thoại hoặc xe"| HUM["Ghi vào Real-device checklist"]
    DONE --> ALL{"Mọi sub-ticket đã đóng?"}
    ALL -->|"rồi"| TP["BA kiểm tra ticket cha"] --> PD["Đóng ticket cha"]
```

## Kiểm tra thế nào

| Mức | Chạy ở đâu | Phạm vi |
| --- | --- | --- |
| Build APK | CI, mỗi PR và sau merge | `app/build.sh` với khoá debug; APK đính kèm vào lần chạy (`cardroid-apk`, giữ 14 ngày) |
| Unit test | CI | `Board`, `Kinds` và logic thuần Java khác |
| Golden test | CI | Ảnh bong bóng thật và tổng hợp trong `tests/golden/bubble` (người sở hữu) |
| Máy thật | Người | Bong bóng Vietmap thật, ô trên xe hoặc màn hình xe giả lập, Shizuku, màn hình đen, cuộc gọi, nối lại xe |

Không có E2E trên máy ảo: bộ đọc cần Shizuku và Vietmap đang chạy, ô vẽ lên màn hình ảo của Android Auto. Các việc chỉ kiểm tra được trên máy thật được gom vào **một issue "Real-device checklist"**; người cài APK từ lần CI mới nhất trên `main` rồi đánh dấu.

## Nhánh và phát hành

- Chỉ có `main`. Mọi PR (của agent và của người) vào `main`. Không push thẳng.
- Nhánh làm việc: `feat/<số>-<slug>`, `fix/<số>-<slug>`.
- Phát hành do người làm: tăng `versionCode`/`versionName`, `bash app/build.sh release` với khoá ký trên máy, tạo GitHub Release kèm APK.

## Rào chắn

- Giới hạn trong `.github/factory.env` (vòng review, lần sửa CI, lần rebase, lần lỗi, số Dev song song, số lượt mỗi ngày, mô hình). Vượt thì gắn `needs-human`.
- **Ca golden** (`tests/golden/`) agent không được sửa. Bộ đọc không được đoán: không nới ngưỡng để qua test.
- **Hook** (`.claude/settings.json`): agent không sửa `docs/`, `tests/golden/`, `release/`; trong CI không sửa `.github/`, `.claude/`; không đọc khoá, `*.pass`, `.env`; không push thẳng `main`; không tự merge hay đổi label trạng thái.
- **Không để lại dấu AI**: không `Co-Authored-By`, không "Generated with Claude Code". Hook và CI cùng kiểm tra.
- Định dạng: Prettier cho Markdown, YAML, JSON và hook.

## Gói Claude Pro

Agent dùng hạn mức gói Pro, chung với claude.ai và Claude Code trên máy. Hết hạn mức thì lần chạy kết thúc ở trạng thái "tạm dừng" (không tính lỗi), reset thì lượt quét 30 phút chạy tiếp. Muốn tốn ít hơn thì giảm `MAX_PARALLEL_DEVS` hoặc `MAX_DEV_RUNS_PER_DAY`.

## Chi phí GitHub Actions

Repo public nên phút Actions miễn phí. Một lần CI (build APK + test) mất vài phút; không có E2E nên rẻ hơn MoneyMates nhiều.
