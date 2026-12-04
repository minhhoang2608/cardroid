# Cardroid – design references

These files are exported from the claude.ai design canvas "Màn hình Cardroid" (<https://claude.ai/artifact/As5j5zDPoy1pzHSU5BUntA>, exported 04/12/2026), so agents can use the real markup and colours. The canvas stays the source of truth; re-export when it changes.

## How to read the files

Each `screens/<Name>.dc.html` is one board, written as plain HTML with **inline CSS** inside `<x-dc>…</x-dc>`. Ignore the `support.js` line and the `<script type="text/x-dc">` block: they are canvas plumbing. `screens/canvas.json` holds the board titles, positions and the notes written beside them.

The app has no XML layouts: phone screens are built in code with `Ui` (`app/src/vn/cardroid/Ui.java`) and the car slot is drawn by `SlotArt`. Translate the CSS to those, do not copy it. Numbers in the boards are sample data. UI strings are Vietnamese, as shown.

## Proposed (version 2, not built yet)

From `docs/plan.md` backlog item 1 and the "Cần bàn" section. Build only what a ticket asks for.

| Board | File | Will touch |
| --- | --- | --- |
| Version 2: trang chính (new option "Tắt hẳn màn hình khi chạy" in place of "Khoá chạm ở màn hình đen") | `screens/V2Home.dc.html` | `MainActivity`, `Hub` |
| Version 2: màn hình tắt hẳn khi chạy (panel off, the bubble is still drawn and read) | `screens/V2Off.dc.html` | `Live`, `Screen` |
| Version 2: chạm hoặc bấm nguồn, máy hiện bình thường (home screen, patch under the bubble, no black screen) | `screens/V2Wake.dc.html` | `Live`, `Patch` |
| Cần bàn: bong bóng mọi chỗ, mọi cỡ (discussion only, no ticket) | `screens/V2Find.dc.html` | `Reader`, `Live` |

## Car screen (current, version 1)

| Board | File | Implemented by |
| --- | --- | --- |
| Version 1: khi chạy (Google Maps bản car + the 2×3 slot over the weather card) | `screens/V1Main.dc.html` | `SlotArt`, `SlotLayer` |
| Version 1: các trạng thái của ô 2×3 (limit, cameras, signs in force, red, AI mark, colours by distance, no signal) | `screens/V1States.dc.html` | `SlotArt`, `LiveAlert`, `Board` |
| Mở biểu tượng Cardroid trên xe để chạy lại | `screens/CarRetry.dc.html` | `CarEntryService` |
| Dự phòng: khi không vẽ được ô (notification card) | `screens/Start.dc.html` | `AlertService` |

## Phone screens (current)

| Board | File | Implemented by |
| --- | --- | --- |
| Trang chính | `screens/PhoneHome.dc.html` | `MainActivity` |
| Thiết lập | `screens/PhoneSetup.dc.html` | `SetupActivity` |
| Thử với số giả | `screens/PhoneTest.dc.html` | `TestActivity` |
| Màn hình đen: đang khoá | `screens/PhoneBlack.dc.html` | `BlackActivity`, `Lock` |
| Đang giữ để mở khoá | `screens/PhoneHold.dc.html` | `BlackActivity`, `Lock` |
| Đã mở khoá | `screens/PhoneUnlocked.dc.html` | `BlackActivity` |
| Màn hình đen: đang kết nối lại | `screens/PhoneRetry.dc.html` | `BlackActivity` |
| Khi bạn mở app khác (patch under the bubble) | `screens/PhoneOther.dc.html` | `Patch` |
| Logo | `screens/Logo.dc.html` | `app/res` icon, `CarEntryService` |

## Old boards (kept for history, not the current look)

| Board | File | Note |
| --- | --- | --- |
| Khi chạy (0.7.x single-card slot) | `screens/Main.dc.html` | Replaced by `V1Main` in 1.0.0 |
| Các trạng thái của ô tự vẽ (0.7.x) | `screens/States.dc.html` | Replaced by `V1States` in 1.0.0 |

## Colours used across the boards

| Use | Colour |
| --- | --- |
| Brand blue (buttons, icon background, AI mark is `#1F6FE0` in `SlotArt`) | `#0b56a8` |
| Limit ring red | `#d8232a` |
| Phone background / text | `#f5f8fb` / `#14202e` |
| Secondary text, dividers | `#526173`, `#d3dde7` |
| Done / to do | `#14703f` / `#8f5800` |
| Dim screen background, text | `#050a0f`, `#dce6ef` / `#9fb2c4` / `#7f93a6` |
| Car card background | `#1f2226` (slot), `#26282b` (Android Auto cards) |

Fonts: Barlow Semi Condensed (headlines, numbers) and Be Vietnam Pro (text), both in `app/res/font` (licences in `app/assets/licenses`).
