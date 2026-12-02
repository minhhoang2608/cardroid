# Cardroid – Kế hoạch sản phẩm

Cập nhật: 02/12/2026 · Bản hiện tại: **1.0.1** · Tài liệu này do người viết. BA đọc nó để tạo ticket; agent không sửa.

## Mục tiêu

Lái xe với **Google Maps bản car** trên Android Auto (VinFast VF7 Plus), cùng lúc thấy cảnh báo của **Vietmap Live**: biển giới hạn tốc độ, camera, biển phía trước và biển phụ đang có hiệu lực. Không popup che bản đồ, không launcher chia ô, không root, không sửa Vietmap hay Android Auto.

Cách làm: Cardroid đọc bong bóng 2×2 của Vietmap trên điện thoại qua Shizuku, rồi tự vẽ một ô 2 hàng 3 cột đè lên chỗ thẻ thời tiết của Android Auto. Vietmap vẫn cảnh báo bằng giọng qua loa xe.

**Nguyên tắc không đổi:** không chắc thì không hiện số. Đọc không rõ thì ghi "?", mất bong bóng thì ghi "Mất tín hiệu". Sai số trên đường tệ hơn không có số.

## Người dùng và máy

- Một người lái, điện thoại Android 16 (đang thử trên Galaxy M15 5G, One UI 8.5), Vietmap Live 3.4.x, Shizuku.
- Điện thoại không đặt mã khoá màn hình (bong bóng không hiện trên màn khoá).
- Cài APK tay từ GitHub Releases. Không đưa lên Play Store (cách đọc và vẽ này không qua được kiểm duyệt).

## Đã có (1.0.1) – không tạo ticket cho các mục này

### Ô cảnh báo trên xe

- Ô 2 hàng 3 cột giống bong bóng Vietmap: cột đầu là biển giới hạn, bốn ô còn lại cho camera và biển phía trước, mỗi ô kèm số mét.
- Biển mới vào cuối hàng; biển đã qua thì các biển sau lùi lên. Biển phụ đang có hiệu lực (cấm vượt, cấm dừng đỗ, cấm rẽ, …) giữ chỗ, không có số mét, tới khi Vietmap bỏ đi.
- Cả ô chuyển đỏ khi quá tốc độ. Tốc độ không hiện, chỉ dùng để đổi màu.
- Hình riêng cho camera, camera đèn đỏ, camera tốc độ, camera AI (nhãn "AI" xanh ở góc). Màu số mét theo khoảng cách. Biển chưa có hình riêng thì dùng đúng hình trong bong bóng.
- Không vẽ được ô sau 20 giây thì dùng thẻ thông báo kiểu tin nhắn làm dự phòng (có hai nút do Android Auto vẽ).
- Mất tín hiệu: thẻ ghi "Mất tín hiệu", "Nhìn biển báo trên đường". Mở biểu tượng Cardroid trên xe để chạy lại ("Đang chạy lại").

### Tự chạy

- Nối Android Auto thì tự mở Vietmap, màn hình đen và bộ đọc. Ngắt xe quá 20 giây thì tắt Vietmap và tắt màn hình (tuỳ chọn "Tắt Vietmap khi ngắt xe").
- Bộ đọc chạy bằng quyền shell qua Shizuku, chụp vùng bong bóng khoảng 4 lần mỗi giây, tự khôi phục khi mất bong bóng, khi app bị tắt, sau khi cập nhật app.
- Lỡ bấm nút nguồn thì tự quay lại màn hình đen.

### Trên điện thoại

- **Trang chính:** trạng thái ("Đang hiện trên xe, đọc từ bong bóng Vietmap", "Bộ đọc chưa chạy, xem mục Thiết lập", …), nút "Bật cảnh báo trên xe" / "Tắt cảnh báo trên xe", các tuỳ chọn: "Tự bật khi nối Android Auto", "Nhấn mạnh khi gần camera", "Nhấn mạnh khi quá tốc độ", "Giữ điện thoại thức khi chạy", "Ô tự vẽ trên xe", "Khoá chạm ở màn hình đen", "Tắt Vietmap khi ngắt xe"; lối vào "Thiết lập" (4 bước) và "Thử với số giả".
- **Thiết lập 4 bước:** "1. Cho phép thông báo và hiện nổi", "2. Bật bong bóng Vietmap", "3. Bật Shizuku", "4. Tìm thấy bong bóng"; nút "Mở Vietmap và thử đọc".
- **Thử với số giả:** gửi số giả lên xe khi xe đỗ ("Số đang hiện là giả. Không dùng để lái xe."), có camera AI.
- **Màn hình đen:** độ sáng thấp nhất, khoá chạm ("Giữ 2 giây để mở khoá"; mở rồi thì "Không chạm 15 giây thì khoá lại"), miếng nền mờ dưới bong bóng khi dùng app khác.

### Hiệu năng đã đo (M15, bản 0.7.3)

Bộ đọc khoảng 10% một nhân CPU và 88 MB, app 60 MB. Chụp 19 ms, đọc 8 ms. Từ vị trí GPS đến bong bóng 0,5–0,7 giây.

## Việc tiếp theo (backlog cho BA)

Thứ tự là thứ tự ưu tiên. Mục nào có **(cần người)** thì phải có thao tác hoặc dữ liệu từ người trước (ghi chú trong ticket), BA vẫn tạo ticket nhưng ghi rõ.

1. **Nhắc bật Shizuku sau khi khởi động lại máy.** Sau khi khởi động lại, Shizuku tắt nên bộ đọc không chạy được. Khi nối Android Auto mà Shizuku chưa chạy: thẻ trên xe ghi rõ cần bật Shizuku (không chỉ "Mất tín hiệu"), và điện thoại hiện thông báo mở thẳng Shizuku. Kiểm tra thật: khởi động lại M15, nối xe.
2. **Giữ cảnh báo khi có cuộc gọi.** Cuộc gọi đến hoặc đi có thể che bong bóng hoặc đẩy màn hình đen xuống. Trong lúc gọi, ô ghi "Mất tín hiệu" chứ không giữ số cũ; gọi xong tự quay lại đọc trong vòng 5 giây, không cần chạm. Kiểm tra thật trên xe.
3. **Báo khi Vietmap để số mét đứng yên.** Hiện ô ghi "?" khi Vietmap không đổi số mét lâu. Cần quy tắc rõ: số mét không đổi quá N giây trong khi tốc độ khác 0 thì ô đó mờ đi và ghi "?". Có unit test cho quy tắc.
4. **Biển tốc độ tối thiểu** **(cần người)**: chưa thấy Vietmap đưa biển này vào bong bóng. Khi có ảnh chụp thật, người thêm ca golden; sau đó bộ đọc nhận và ô vẽ biển xanh tròn với số.
5. **Nhật ký chẩn đoán trên điện thoại.** Một trang "Chẩn đoán" liệt kê 50 lần đọc gần nhất (giờ, kết quả, lý do "?"), chỉ lưu trong bộ nhớ, có nút sao chép dạng chữ để gửi khi báo lỗi. Không lưu ảnh.

## Không làm (đã loại)

- Launcher chia ô: chỉ chạy được Maps bản điện thoại.
- Đè lên thẻ nhạc: phải nhường chỗ khi nghe nhạc.
- Widget Android Auto: M15 không có mục này.
- Popup thường trực: che bản đồ.
- Thẻ thông báo kiểu tin nhắn làm cách chính: luôn có hai nút, chữ bị cắt. Chỉ giữ làm dự phòng.
- Hỗ trợ Android dưới 16, iOS, root: ngoài phạm vi.

## Giới hạn đã biết

- Dựa vào giao diện của Vietmap và API ẩn của Android; bản cập nhật của họ có thể làm hỏng. Khi đó cần ca golden mới từ ảnh thật.
- Ô đè lên chỗ thẻ tin nhắn của Android Auto.
- Ô 2×3 chưa thử trên VF7 thật; mới thử trên M15 với màn hình xe giả lập (DHU) và xe ảo.
