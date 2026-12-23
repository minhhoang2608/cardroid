# Cardroid

## Video hướng dẫn cài đặt

<div align="center">

https://github.com/user-attachments/assets/9e4909bf-6dc1-4fff-a5a2-d9dcd3683064

_Video của bản 1.0.0, dài 4 phút 51 giây, không có tiếng. Từ bản 1.2.0 Cardroid tắt hẳn màn hình thay cho màn hình đen trong video. Các bước cài đặt máy vẽ lại theo Galaxy M15 (One UI 8.5), máy khác có thể khác tên mục._

</div>

## Giới thiệu

Hiện cảnh báo giới hạn tốc độ và camera của **Vietmap Live** trên Android Auto, ngay cạnh **Google Maps bản xe**.

Cardroid đọc bong bóng của Vietmap trên điện thoại và vẽ một ô cảnh báo riêng đè lên ô thời tiết của Android Auto. Không cần root, không sửa Vietmap hay Android Auto.

> **Bản thử nghiệm.** Mới thử trên Galaxy M15 (Android 16) với màn hình giả lập của Android Auto. Chế độ tắt màn hình của bản 1.2.0 chưa thử đủ một chuyến đi trên xe thật. Số có thể sai hoặc trễ. Luôn theo biển báo thật trên đường.

## Có gì

- Ô 2 hàng 3 cột giống bong bóng Vietmap: biển giới hạn ở cột đầu, bốn ô còn lại cho camera và biển phía trước kèm số mét. Cả ô chuyển đỏ khi quá tốc độ.
- Biển phụ đang có hiệu lực (như cấm vượt) ở lại tới khi Vietmap bỏ đi.
- Có hình riêng cho camera đèn đỏ, camera tốc độ và camera AI (dấu AI xanh ở góc). Biển chưa có hình riêng thì dùng đúng hình trong bong bóng.
- Nối Android Auto thì tự mở Vietmap và chạy. Ngắt hẳn thì tắt Vietmap và tắt màn hình.
- Tắt hẳn màn hình điện thoại khi chạy mà vẫn đọc được bong bóng. Chạm nhanh hai lần, bấm nút nguồn hoặc nhấc máy lên thì sáng lại; 15 giây không chạm thì tối lại. Chạm lúc màn đang tối không đi tới app bên dưới. Có cuộc gọi hay ngắt xe thì màn sáng lại.
- Muốn màn hình đen như trước thì tắt tuỳ chọn "Tắt hẳn màn hình khi chạy": màn tối nhẹ, có khoá chạm (giữ 2 giây để mở).
- Không kéo bạn ra khỏi app đang dùng: bong bóng bị che thì ô ghi "Mất tín hiệu". Cardroid chỉ tự mở lại Vietmap khi không thấy bong bóng và bạn không dùng điện thoại (màn đang tối, hoặc để yên ở màn hình chính 15 giây). Mở biểu tượng Cardroid trên xe để chạy lại ngay.
- Đang có cuộc gọi mà bong bóng bị che thì ô ghi "Mất tín hiệu", không giữ số cũ. Vietmap còn hiện biển nào thì ô hiện biển đó, kể cả khi số mét đứng yên (dừng đèn đỏ, kẹt xe).
- Trang "Chẩn đoán" liệt kê các lần đọc gần nhất để gửi khi báo lỗi.
- Không vẽ được ô thì dùng một thẻ thông báo làm dự phòng.

## Cần có

- Android 11 trở lên. Phần chụp và vẽ dùng API ẩn; mới thử trên Android 16, các bản Android 11–15 chưa thử trên máy thật.
- [Shizuku](https://shizuku.rikka.app/), phải bật lại sau mỗi lần khởi động máy.
- Vietmap Live, bong bóng dạng 2×2. Từ Android 12, bong bóng đặt ở đâu và cỡ 100%, 150% hay 200% đều đọc được; Android 11 thì đặt ở nửa trái phía trên màn hình.
- Android Auto bật chế độ nhà phát triển và "Không rõ nguồn gốc".
- Điện thoại không đặt mã khoá màn hình, vì bong bóng không hiện trên màn khoá.

## Cài và dùng

1. Tải APK ở mục [Releases](https://github.com/minhhoang2608/cardroid/releases), cài rồi mở **Cardroid → Thiết lập** và làm theo nút ở cuối màn hình: thông báo, hiện nổi, Shizuku.
2. Nối Android Auto, mở màn hình chính có bản đồ trên xe. Điện thoại tự mở Vietmap rồi tắt màn hình.
3. Ô cảnh báo tự hiện. Trang **Thử với số giả** để xem ô khi xe đang đỗ. Số phiên bản đang cài ghi ở cuối trang chính.

## Cách hoạt động

| Phần                    | Việc                                                                                               |
| ----------------------- | -------------------------------------------------------------------------------------------------- |
| `ReaderService`, `Live` | Chạy bằng quyền shell qua Shizuku: chụp bong bóng 4 lần mỗi giây, tắt và bật tấm màn, tự khôi phục |
| `Reader`                | Đọc số bằng cách so với mẫu chữ. Không chắc thì báo "?", không đoán                                |
| `LiveAlert`, `Board`    | Biến kết quả đọc thành cảnh báo, giữ thứ tự bốn ô                                                  |
| `SlotArt`, `SlotLayer`  | Vẽ ô và đặt lên màn hình ảo "Dashboard" của Android Auto                                           |
| `AlertService`          | Dịch vụ nền và thẻ thông báo dự phòng                                                              |

Từ Android 12, Cardroid chỉ chụp các lớp hình của riêng Vietmap, nên không thấy nội dung app khác. Android 11 chỉ chụp vùng bong bóng và cột biển phụ bên phải nó, hoặc phần trên bên trái khi màn hình đen của app đang mở. Ảnh chỉ nằm trong bộ nhớ, không được lưu hay gửi đi.

## Cấu trúc

| Thư mục                               | Nội dung                                                                                         |
| ------------------------------------- | ------------------------------------------------------------------------------------------------ |
| `app`                                 | Ứng dụng: mã Java, tài nguyên, mẫu chữ của bộ đọc (`assets/templates.txt`), script build         |
| `tests`                               | Test chạy trên máy tính: unit test (`java/`) và ca chuẩn từ ảnh bong bóng thật (`golden/`)       |
| `docs`                                | Kế hoạch sản phẩm, công nghệ, thiết kế và cách vận hành nhà máy AI                               |
| `.claude`, `.github`, `scripts`       | Nhà máy AI: agent, skill, hook, workflow GitHub Actions                                          |
| `video`                               | Video hướng dẫn và nguồn dựng (`huong-dan.html`, `render.mjs`)                                   |
| `spikes/bubble`                       | Bộ lấy mẫu, tạo mẫu chữ và chạy xe ảo để thử. Chạy xe ảo sẽ gửi vị trí giả cho Vietmap và Google |
| `spikes/overlay`, `spikes/media-card` | Các thử nghiệm trước                                                                             |

## Build và test

Cần JDK 17 và Android SDK (platform 36, build-tools 36.0.0). Không cần Gradle; thư viện Shizuku API được tải từ Maven Central và kiểm tra SHA-256.

```bash
export JAVA_HOME=/đường/dẫn/jdk-17 ANDROID_HOME=/đường/dẫn/android-sdk
bash tests/run.sh      # unit test và ca chuẩn của bộ đọc, không cần điện thoại
bash app/build.sh      # APK ký bằng khoá debug, nằm ở $BUILD_DIR/cardroid.apk
```

Bản phát hành (`bash app/build.sh release`, cần khoá ký của tác giả) chỉ build được khi cây mã sạch, commit đang đứng có tag `v<versionName>` và `versionCode` lớn hơn bản trước, để số phiên bản trong app khớp với bản tải ở Releases. Bản debug ghi thêm "bản thử" và mã commit.

Mặc định các đường dẫn theo máy của tác giả (`E:/AndroidDev`). Mỗi pull request đều được GitHub Actions build và test; APK debug đính kèm ở lần chạy CI.

## Nhà máy AI

Dự án được tổ chức như một dây chuyền: người viết yêu cầu trong `docs/plan.md`, còn các agent BA, Tech Lead, Dev và Tester tự tạo ticket, code, review, merge vào `main` và kiểm tra trên GitHub. Chỉ có một nhánh `main`. Việc chỉ kiểm tra được trên điện thoại hay trên xe được gom vào một issue để người làm. Xem [docs/ai-software-factory.md](docs/ai-software-factory.md) và [docs/factory-setup.md](docs/factory-setup.md).

## Giới hạn đã biết

- Dựa vào giao diện của Vietmap và API ẩn của Android, nên bản cập nhật của họ có thể làm hỏng.
- Vietmap đôi khi để lại biển cũ với số mét đứng yên dù xe đã đi qua; ô hiện y như vậy tới khi Vietmap bỏ.
- Ô đè lên vị trí thẻ tin nhắn của Android Auto.
- Chưa thấy Vietmap đưa biển tốc độ tối thiểu vào bong bóng, nên ô chưa hiện được biển này.
- Chưa thử trên xe thật: tắt màn suốt một chuyến đi, nút nguồn khi đang nối xe, nhấc máy trên đường xóc. Danh sách việc cần thử ở [issue #12](https://github.com/minhhoang2608/cardroid/issues/12).
- Điện thoại tắt chuông thì lúc đổ chuông màn có thể chưa sáng; bắt máy thì sáng.

## Giấy phép

Mã nguồn: [GPL-3.0](LICENSE). Phông Barlow và Be Vietnam Pro: OFL-1.1, xem `app/assets/licenses`. Bản build dùng [Shizuku API](https://github.com/RikkaApps/Shizuku-API) (MIT).

Dự án cá nhân, không liên kết với Vietmap, Google hay VinFast.
