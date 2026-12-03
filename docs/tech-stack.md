# Cardroid – Công nghệ

Cập nhật: 02/12/2026

## Tóm tắt quyết định

| Hạng mục | Chọn | Lý do chính |
| --- | --- | --- |
| Nền tảng | Android 11 trở lên (minSdk 30, targetSdk 36) | API ẩn để chụp màn hình và vẽ lên màn hình ảo của Android Auto gọi bằng reflection, mỗi bản Android một đường (16, 14–15, 12–13, 11); mới thử trên Android 16 |
| Ngôn ngữ | Java (mức ngôn ngữ 11, biên dịch bằng JDK 17) | Ít phụ thuộc, các lớp thuần Java chạy được cả trên PC để test |
| Build | `app/build.sh` gọi thẳng aapt2, javac, d8, apksigner | Không cần Gradle; build nhanh, chạy được trên Git Bash và Linux (CI) |
| Thư viện | Shizuku API 13.1.5, androidx.annotation 1.3.0 | Tải bằng `app/libs.sh` (Shizuku từ Maven Central, AndroidX từ Google Maven), ghim phiên bản và SHA-256 |
| Quyền cao | Shizuku (quyền shell, không root) | Chụp vùng bong bóng, đặt lớp hình lên màn hình "Dashboard" của Android Auto |
| Đọc bong bóng | So mẫu chữ 12×18 và dấu vân hình 16×16 (`app/assets/templates.txt`) | Nhanh (8 ms), không cần OCR hay mạng, không chắc thì báo "?" |
| Test | Unit test thuần Java + ca golden từ ảnh thật (`tests/run.sh`) | Chạy trên PC và CI, không cần điện thoại |
| Phát hành | APK ký riêng, GitHub Releases | Không lên được Play Store với cách đọc và vẽ này |
| Giấy phép | GPL-3.0; phông Barlow và Be Vietnam Pro (OFL-1.1) | Mã nguồn mở |

## Kiến trúc

```mermaid
flowchart LR
    subgraph Phone["Điện thoại"]
        VM[Vietmap Live<br/>bong bóng 2×2] -. chụp 4 lần/giây .-> R
        subgraph Shell["Quyền shell (Shizuku)"]
            R[Live + Screen + Reader] --> L[SlotLayer]
        end
        subgraph App["Tiến trình app"]
            DP[DataProvider] --> LA[LiveAlert + Board] --> SA[SlotArt]
            LA --> AS[AlertService<br/>thẻ dự phòng]
            UI[Màn hình điện thoại<br/>Ui, Main, Setup, Test, Black]
        end
        R -- mỗi lần đọc --> DP
        SA -- ảnh ô --> L
    end
    L -- lớp hình --> AA[Android Auto<br/>màn hình Dashboard, chỗ thẻ thời tiết]
```

- Bộ đọc (shell) và app là hai tiến trình. Bộ đọc gọi `DataProvider`; chỉ người dùng shell có quyền `DUMP` nên app khác không giả được cảnh báo.
- Bộ đọc vẫn chạy khi tiến trình app chết, và tự mở lại Vietmap và màn hình đen.
- `WatchService` chạy tiến trình riêng: tiến trình chính chết thì thẻ chuyển thành "Mất tín hiệu".

## Ràng buộc

- Không gửi gì ra mạng. Ảnh chụp chỉ nằm trong bộ nhớ.
- Không thêm quyền, thư viện hay thành phần export mới khi ticket không yêu cầu.
- Khoá ký bản phát hành nằm ngoài repo, chỉ người dùng.
