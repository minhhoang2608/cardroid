# Cardroid

## Video hướng dẫn cài đặt

[![Xem video hướng dẫn cài đặt và sử dụng Cardroid](video/bia.png)](video/Cardroid-huong-dan.mp4)

Video 4 phút 38 giây, có chữ, không tiếng: bật Shizuku, bong bóng Vietmap, Android Auto, cài app, thử và dùng hằng ngày. Các bước cài đặt máy vẽ lại theo Galaxy M15 (One UI 8.5); máy khác có thể khác tên mục.

## Giới thiệu

Hiện cảnh báo giới hạn tốc độ và camera của **Vietmap Live** trên Android Auto, ngay cạnh **Google Maps bản xe**.

Cardroid đọc bong bóng của Vietmap trên điện thoại và vẽ một ô cảnh báo riêng đè lên ô thời tiết của Android Auto. Không cần root, không sửa Vietmap hay Android Auto.

> **Bản thử nghiệm.** Mới thử trên Galaxy M15 (Android 16) với màn hình giả lập của Android Auto, ô tự vẽ chưa thử trên xe. Số có thể sai hoặc trễ. Luôn theo biển báo thật trên đường.

## Có gì

- Biển giới hạn, khoảng cách tới camera hoặc biển tiếp theo; cả ô chuyển đỏ khi quá tốc độ.
- Nối Android Auto thì tự mở Vietmap và chạy. Ngắt hẳn thì tắt Vietmap và tắt màn hình.
- Mất bong bóng, bộ đọc dừng hay lỡ bấm nút nguồn thì tự khôi phục. Mở biểu tượng Cardroid trên xe để chạy lại ngay.
- Màn hình điện thoại tối, có khoá chạm (giữ 2 giây để mở).
- Không vẽ được ô thì dùng một thẻ thông báo làm dự phòng.

## Cần có

- Android 16. Phần chụp và vẽ dùng API ẩn, mới chạy trên Android 16.
- [Shizuku](https://shizuku.rikka.app/), phải bật lại sau mỗi lần khởi động máy.
- Vietmap Live, bong bóng dạng 2×2 đặt ở nửa trái phía trên màn hình.
- Android Auto bật chế độ nhà phát triển và "Không rõ nguồn gốc".
- Điện thoại không đặt mã khoá màn hình, vì bong bóng không hiện trên màn khoá.

## Cài và dùng

1. Tải APK ở mục [Releases](https://github.com/minhhoang2608/cardroid/releases), cài rồi mở **Cardroid → Thiết lập** và làm theo nút ở cuối màn hình: thông báo, hiện nổi, Shizuku.
2. Nối Android Auto, mở màn hình chính có bản đồ.
3. Ô cảnh báo tự hiện. Trang **Thử với số giả** để xem ô khi xe đang đỗ.

## Cách hoạt động

| Phần | Việc |
|---|---|
| `ReaderService`, `Live` | Chạy bằng quyền shell qua Shizuku: chụp vùng bong bóng 4 lần mỗi giây, tự khôi phục |
| `Reader` | Đọc số bằng cách so với mẫu chữ. Không chắc thì báo "?", không đoán |
| `LiveAlert` | Biến kết quả đọc thành cảnh báo |
| `SlotArt`, `SlotLayer` | Vẽ ô và đặt lên màn hình ảo "Dashboard" của Android Auto |
| `AlertService` | Dịch vụ nền và thẻ thông báo dự phòng |

Cardroid chỉ chụp vùng bong bóng, hoặc phần trên bên trái khi màn hình đen của app đang mở. Ảnh không được lưu hay gửi đi.

## Cấu trúc

- `app`: ứng dụng.
- `video`: video hướng dẫn và nguồn dựng (`huong-dan.html`, `render.mjs`).
- `spikes/bubble`: bộ lấy mẫu, tạo mẫu chữ và chạy xe ảo để thử. Chạy xe ảo sẽ gửi vị trí giả cho Vietmap và Google.
- `spikes/overlay`, `spikes/media-card`: các thử nghiệm trước.

## Build

`app/build.sh` dùng thẳng công cụ của Android SDK, không cần Gradle. Đường dẫn trong file đang theo máy của tác giả (`E:/AndroidDev`), cần sửa cho máy bạn: JDK 17, SDK platform 36, build-tools 36.0.0, và các AAR Shizuku API 13.1.5 đã giải nén.

## Giới hạn đã biết

- Dựa vào giao diện của Vietmap và API ẩn của Android, nên bản cập nhật của họ có thể làm hỏng.
- Vietmap đôi khi để khoảng cách đứng yên; ô khi đó ghi "Chưa rõ".
- Ô đè lên vị trí thẻ tin nhắn của Android Auto.
- Chưa thử: xe thật với ô tự vẽ, cuộc gọi đến, khởi động lại máy.

## Giấy phép

Mã nguồn: [GPL-3.0](LICENSE). Phông Barlow và Be Vietnam Pro: OFL-1.1, xem `app/assets/licenses`. Bản build dùng [Shizuku API](https://github.com/RikkaApps/Shizuku-API) (MIT).

Dự án cá nhân, không liên kết với Vietmap, Google hay VinFast.
