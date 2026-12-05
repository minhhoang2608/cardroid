# Cardroid – Kế hoạch sản phẩm

Cập nhật: 04/12/2026 · Bản hiện tại: **1.1.0** · Tài liệu này do người viết. BA đọc nó để tạo ticket; agent không sửa.

## Mục tiêu

Lái xe với **Google Maps bản car** trên Android Auto (VinFast VF7 Plus), cùng lúc thấy cảnh báo của **Vietmap Live**: biển giới hạn tốc độ, camera, biển phía trước và biển phụ đang có hiệu lực. Không popup che bản đồ, không launcher chia ô, không root, không sửa Vietmap hay Android Auto.

Cách làm: Cardroid đọc bong bóng 2×2 của Vietmap trên điện thoại qua Shizuku, rồi tự vẽ một ô 2 hàng 3 cột đè lên chỗ thẻ thời tiết của Android Auto. Vietmap vẫn cảnh báo bằng giọng qua loa xe.

**Nguyên tắc không đổi:** không chắc thì không hiện số. Đọc không rõ thì ghi "?", mất bong bóng thì ghi "Mất tín hiệu". Sai số trên đường tệ hơn không có số.

## Người dùng và máy

- Một người lái, điện thoại Android 11 trở lên (mới thử trên Galaxy M15 5G, Android 16, One UI 8.5), Vietmap Live 3.4.x, Shizuku.
- Điện thoại không đặt mã khoá màn hình (bong bóng không hiện trên màn khoá).
- Cài APK tay từ GitHub Releases. Không đưa lên Play Store (cách đọc và vẽ này không qua được kiểm duyệt).

## Đã có (1.1.0) – không tạo ticket cho các mục này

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
- Cập nhật app (kể cả bản build cùng số phiên bản) thì bộ đọc tự chạy lại bằng code mới.

### Cuộc gọi (1.1.0)

- Khi chuông reo hoặc đang gọi mà bong bóng bị che, ô ghi "Mất tín hiệu" ngay, không giữ số cũ. Bong bóng vẫn đọc được thì vẫn hiện số.
- Gọi xong tự đọc lại trong vòng 5 giây, không cần chạm. Màn hình đen tự quay lại sau cuộc gọi khi đang nối xe; đã ngắt xe thì không mở lại.

### Nhắc bật Shizuku (1.1.0)

- Nối Android Auto mà Shizuku chưa chạy: thẻ trên xe "Chưa bật Shizuku" / "Mở Shizuku trên điện thoại và bấm Bắt đầu" (thẻ dự phòng, không vẽ được ô); điện thoại hiện thông báo "Cardroid cần Shizuku" / "Chạm để mở Shizuku và bấm Bắt đầu", chạm vào mở Shizuku. Trang chính cũng ghi "Chưa bật Shizuku".
- Bật Shizuku thì bộ đọc tự chạy, ô có số lại sau vài giây, các thông báo tự tắt. Không bao giờ hiện số khi Shizuku chưa chạy.

### Số mét đứng yên (1.1.0)

- Xe chạy từ 15 km/h mà số mét của một ô không đổi quá 5 giây, hoặc trên 5 đến dưới 15 km/h mà không đổi quá 10 giây: ô đó mờ 50%, số mét thay bằng "?" xám. Số đổi thì ô trở lại ngay.
- Từ 5 km/h trở xuống hoặc không đọc được tốc độ thì không đánh dấu. Biển phụ đang có hiệu lực (không có số mét) không bao giờ bị làm mờ.

### Chẩn đoán (1.1.0)

- Trang "Chẩn đoán" (mở từ trang chính): 50 lần đọc gần nhất, mới nhất ở trên, mỗi dòng có giờ, kết quả và lý do khi đọc ra "?". Chưa có gì thì ghi "Chưa có lần đọc nào." Chỉ lưu trong bộ nhớ, không lưu ảnh.
- Nút "Sao chép" chép cả danh sách dạng chữ để gửi khi báo lỗi, bấm xong ghi "Đã sao chép".

### Trên điện thoại

- **Trang chính:** trạng thái ("Đang hiện trên xe, đọc từ bong bóng Vietmap", "Bộ đọc chưa chạy, xem mục Thiết lập", …), nút "Bật cảnh báo trên xe" / "Tắt cảnh báo trên xe", các tuỳ chọn: "Tự bật khi nối Android Auto", "Nhấn mạnh khi gần camera", "Nhấn mạnh khi quá tốc độ", "Giữ điện thoại thức khi chạy", "Ô tự vẽ trên xe", "Khoá chạm ở màn hình đen", "Tắt Vietmap khi ngắt xe"; lối vào "Thiết lập" (4 bước), "Thử với số giả" và "Chẩn đoán".
- **Thiết lập 4 bước:** "1. Cho phép thông báo và hiện nổi", "2. Bật bong bóng Vietmap", "3. Bật Shizuku", "4. Tìm thấy bong bóng"; nút "Mở Vietmap và thử đọc".
- **Thử với số giả:** gửi số giả lên xe khi xe đỗ ("Số đang hiện là giả. Không dùng để lái xe."), có camera AI.
- **Màn hình đen:** độ sáng thấp nhất, khoá chạm ("Giữ 2 giây để mở khoá"; mở rồi thì "Không chạm 15 giây thì khoá lại"), miếng nền mờ dưới bong bóng khi dùng app khác.

### Hiệu năng đã đo (M15, bản 0.7.3)

Bộ đọc khoảng 10% một nhân CPU và 88 MB, app 60 MB. Chụp 19 ms, đọc 8 ms. Từ vị trí GPS đến bong bóng 0,5–0,7 giây.

## Việc tiếp theo (backlog cho BA)

Thứ tự là thứ tự ưu tiên. Mục nào có **(cần người)** thì phải có thao tác hoặc dữ liệu từ người trước (ghi chú trong ticket), BA vẫn tạo ticket nhưng ghi rõ.

1. **Tắt hẳn màn hình khi chạy, bỏ màn hình đen**: hiện suốt chuyến đi điện thoại để màn hình đen sáng nhẹ, có khoá chạm. Thay bằng: Cardroid tắt hẳn tấm màn nhưng Android vẫn coi màn đang bật, nên Vietmap vẫn vẽ bong bóng và bộ đọc vẫn đọc. Sáng màn lên thì điện thoại hiện như bình thường (màn hình chính hoặc app đang mở), không có màn hình đen. Đã thử trên M15 (04/12/2026, chưa thử trên xe): màn tối hẳn, vẫn đọc được bong bóng trên màn hình đen; để tắt 90 giây Samsung không tự bật lại. Chưa thử: tắt màn khi đang ở màn hình chính hoặc app khác.
   - Nối Android Auto: mở Vietmap để bong bóng hiện, rồi về màn hình chính (bong bóng không hiện khi Vietmap ở trên cùng), rồi tắt tấm màn. Từ Android 12, bộ đọc chụp riêng các lớp hình của Vietmap (theo uid của Vietmap), nên không cần miếng nền đen dưới bong bóng và không cần bước màn hình đen để dò vị trí: bong bóng ở đâu, cỡ nào cũng đọc được, kể cả khi đang mở app khác (quyết 04/12/2026, đã thử trên M15). Android 11 không chụp riêng được nên giữ miếng nền như hiện nay.
   - 15 giây không ai chạm thì tấm màn tắt. Chạm nhanh hai lần vào màn hình thì sáng lại; một chạm lẻ không làm gì (quyết 04/12/2026). Nhấc máy lên cũng làm sáng màn: tuỳ chọn "Nhấc máy lên thì sáng màn", mặc định bật. Nút nguồn: màn đang tối thì bấm một lần sáng lại trong khoảng 1 giây; màn đang sáng thì bấm một lần tối lại, không loé sáng. Nút nguồn phải chạy đúng cả khi đang nối Android Auto (lúc đó Android không ngủ khi bấm nguồn). Không chạm 15 giây thì tắt lại.
   - Chạm khi màn đang tối chỉ dùng để làm sáng màn: các chạm đó (kể cả hai chạm để mở) không đi tới app bên dưới, để không bấm nhầm nút khi không nhìn thấy gì (quyết 04/12/2026). Màn đã sáng thì dùng điện thoại như bình thường, không chặn. Bong bóng còn hiện thì bộ đọc vẫn đọc dù đang mở app nào. App khác che bong bóng hoặc Vietmap lên trên cùng khi người dùng đang thao tác thì không kéo họ ra: ô ghi "Mất tín hiệu". Chỉ tự khôi phục (mở lại Vietmap) khi bong bóng không hiện và người dùng không dùng máy: đang tắt màn, hoặc ở màn hình chính hay màn hình đen của Cardroid mà 15 giây không chạm. Bong bóng đang hiện thì không làm gì cả, kể cả khi đọc không được (quyết 05/12/2026).
   - Điện thoại không tự ngủ theo thời gian chờ màn hình trong lúc chạy (trước đây màn hình đen giữ việc này).
   - Tấm màn luôn bật lại khi: chuông reo hoặc đang gọi, ngắt xe, tắt cảnh báo trên xe, tắt tuỳ chọn này. Nếu bộ đọc chết lúc tấm màn đang tắt thì bấm nút nguồn vẫn làm màn sáng lại bình thường.
   - Tuỳ chọn mới trên trang chính "Tắt hẳn màn hình khi chạy", mặc định bật (quyết 04/12/2026: thử trên DHU được tính là thử thật, đã đạt). Bật thì không dùng màn hình đen và khoá chạm (tuỳ chọn "Khoá chạm ở màn hình đen" ẩn đi). Tắt thì giữ như hiện nay (màn hình đen, khoá chạm); màn hình đen vẫn được giữ cho người tắt tuỳ chọn.
   - Chỉ dùng được khi điện thoại không đặt mã khoá màn hình, giống phần còn lại của app.
   - Cần thử trên xe **(cần người)**: tắt suốt một chuyến đi, chạm, nút nguồn, cuộc gọi, nghe nhạc, ngắt và nối lại xe.
2. **Biển tốc độ tối thiểu** **(cần người)**: chưa thấy Vietmap đưa biển này vào bong bóng. Khi có ảnh chụp thật, người thêm ca golden; sau đó bộ đọc nhận và ô vẽ biển xanh tròn với số.
3. **Thử trên Android 11–15** **(cần người)**: 1.1.0 đã có đường chụp và gọi riêng cho từng bản Android nhưng mới thử trên Android 16. Cần một máy Android 11–15 thật để xem: bộ đọc chụp được bong bóng, Android Auto có màn hình "Dashboard" để vẽ ô, mẫu chữ số đọc đúng ở mật độ màn hình khác. Lỗi tìm thấy thì tạo ticket sửa.

## Cần bàn (chưa tạo ticket)

- **Tự tìm bong bóng ở mọi vị trí và mọi kích thước**: hiện bộ đọc chỉ nhận bong bóng 2×2 ở cỡ mặc định trở lên. Trên màn hình đen, nó dò vùng phía trên bên trái (khoảng 2/3 chiều ngang và 2/3 chiều cao màn hình); khi đang mở app khác thì chỉ nhìn chỗ bong bóng vừa ở. Muốn: người dùng đặt bong bóng ở đâu, chọn cỡ nào trong Vietmap cũng đọc được, nên không phải chỉnh bong bóng cho vừa Cardroid.
  - Cần người: ảnh chụp thật của từng cỡ bong bóng Vietmap cho phép (và từng kiểu nếu có), làm ca golden. Chưa rõ Vietmap có mấy cỡ và cỡ nhỏ nhất bao nhiêu; cỡ càng nhỏ thì chữ số càng ít điểm ảnh, dễ đọc ra "?".
  - Còn phải chốt: dò cả màn hình chỉ khi màn hình đen đang mở (để không chụp nội dung riêng của app khác); khi mở app khác vẫn chỉ chụp chỗ bong bóng. Dò cả màn mỗi giây một lần, sau đó chỉ chụp vùng bong bóng 4 lần mỗi giây để giữ CPU như cũ.

## Không làm (đã loại)

- Launcher chia ô: chỉ chạy được Maps bản điện thoại.
- Đè lên thẻ nhạc: phải nhường chỗ khi nghe nhạc.
- Widget Android Auto: M15 không có mục này.
- Popup thường trực: che bản đồ.
- Thẻ thông báo kiểu tin nhắn làm cách chính: luôn có hai nút, chữ bị cắt. Chỉ giữ làm dự phòng.
- Hỗ trợ Android dưới 11, iOS, root: ngoài phạm vi.
- Dùng khi điện thoại có mã khoá hoặc vân tay: máy đã khoá thì bong bóng Vietmap không hiện, kể cả dưới màn hình đen, và quyền shell không mở khoá được (đã thử trên M15, 04/12/2026). Giữ yêu cầu không đặt mã khoá màn hình.

## Giới hạn đã biết

- Dựa vào giao diện của Vietmap và API ẩn của Android; bản cập nhật của họ có thể làm hỏng. Khi đó cần ca golden mới từ ảnh thật.
- Ô đè lên chỗ thẻ tin nhắn của Android Auto.
- Ô 2×3 chưa thử trên VF7 thật; mới thử trên M15 với màn hình xe giả lập (DHU) và xe ảo.
- Android 11–15 chưa thử trên máy thật. Trên các bản này, nếu Android Auto không có màn hình "Dashboard" riêng thì không vẽ được ô và Cardroid dùng thẻ dự phòng.
- Xử lý cuộc gọi mới thử bằng cuộc gọi giả lập (kiểu Zalo), chưa thử cuộc gọi SIM thật.
