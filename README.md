# VietKey by HuyArs 1.130 – Bàn phím tiếng Việt (giao diện iOS)

Mở bằng Android Studio (Koala trở lên, JDK 17) -> Sync -> Run, hoặc upload zip lên GitHub để tự build APK.

- Telex / VNI (chọn trong app). Thanh gợi ý 3 ô, gợi ý từ khi gõ.
- Bố cục iOS: chữ cái, 123, #+=, shift / caps lock (chạm đúp), phím emoji, globe.
- Bảng emoji 8 nhóm (có nhóm Cờ), cuộn ngang. Bong bóng phóng to phím.
- Giữ dấu cách + trượt ngang = di chuyển con trỏ. Chạm đúp dấu cách = ". ".
- Menu cài đặt: chạm bánh răng hoặc giữ quả địa cầu. Cài đặt: ngôn ngữ Việt/English, gợi ý từ, phím emoji, bánh răng, chiều cao phím, cập nhật OTA.
- Thanh công cụ phía trên (trái sang phải): bảng ghi tạm, micro, dịch ... bánh răng cài đặt. Biểu tượng đa sắc 3D, cùng kích thước.
- Bảng ghi tạm: văn bản + hình ảnh, ảnh hiện thumbnail lớn, giữ để ghim. Không tự xoá, chỉ xoá khi bạn xoá từng mục hoặc bấm Xoá hết.
- Phím quả địa cầu cạnh 123: chạm đổi Việt/English, giữ mở menu. Tuỳ chọn hiện dấu , . cạnh phím cách.
- Tự viết hoa đầu câu có thể tắt. Font Inter (OFL) giống SF; emoji dùng bộ emoji của hệ thống.

## Mới trong 1.130
- Chống gõ nhầm phím: ngón trượt nhẹ sang phím bên cạnh không còn đổi phím (vùng đệm rộng hơn theo chiều ngang).
- Hàng dưới: dấu cách được ưu tiên khi chạm sát ranh giới, các phím nhỏ cạnh nó (. , @ micro cầu emoji) phải chạm đúng tâm mới ăn — hết bấm cách mà ra dấu chấm.
- Lọc chạm lướt: ngón/lòng bàn tay chạm thêm sát ngón đang gõ trong chớp mắt sẽ bị bỏ qua.

## Mới trong 1.129
- Trang "Về ứng dụng & Thiết bị" thu nhỏ thêm và tự co theo chiều cao màn hình (cỡ chữ tính theo dp, không phụ thuộc cỡ chữ hệ thống) để luôn hiện trọn vẹn trong một màn hình, không phải cuộn.

## Mới trong 1.128
- Trang "Về ứng dụng & Thiết bị" thiết kế lại gọn để hiện đủ nội dung trên một màn hình, không còn bị lẹm (cỡ chữ và khoảng cách nhỏ lại, bóng thẻ không bị cắt, tự chừa chỗ cho thanh trạng thái / điều hướng); thêm dòng trạng thái bàn phím, dung lượng dữ liệu, nguồn cập nhật.
- Nút "Kiểm tra bản cập nhật" ở trang này: nếu có bản mới thì tự tải về và cài đè ngay (hiện phần trăm tải), không cần quay lại màn Cài đặt.

## Mới trong 1.127
- Mục mới "Về ứng dụng & Thiết bị" ở cuối tab Hệ thống: mở trang thông tin kiểu thẻ bo góc gồm logo, tên, chip phiên bản / Android, nút Kiểm tra bản cập nhật (báo ngay "mới nhất" hoặc "có bản mới" và đưa về màn Cài đặt để cập nhật), các dòng thông tin có biểu tượng nét mảnh (kiểu gõ, lõi xử lý, gợi ý thông minh, bảo mật dữ liệu, quyền hệ thống, thiết bị đang dùng, gói & chữ ký), nút Lịch sử thay đổi và khung Bản quyền & Tác giả; theo giao diện sáng / tối của màn Cài đặt.

## Mới trong 1.126
- Chống chạm nhầm phím (mục mới "Chống chạm nhầm phím" trong tab Giao diện, mặc định bật): bù lệch ngón cái bằng cách dịch điểm chạm lên 1,5dp khi chọn hàng phím; khi ngón lăn nhẹ ra mép phím, phím chỉ đổi sang phím bên cạnh khi ngón đã ra khỏi phím cũ quá 4dp, nên chạm vào sát mép hai phím không còn nhảy chữ.
- Ổn định hơn: lỗi bất ngờ trong lúc vẽ hoặc xử lý chạm không còn làm sập bàn phím (chỉ bỏ qua khung hình / cú chạm đó và dọn sạch trạng thái chạm); bàn phím bị ẩn giữa chừng khi đang giữ phím xoá thì dừng hẳn lặp xoá; thiếu bộ nhớ khi tải ảnh dán nhanh không làm sập; màn Cài đặt đã đóng không còn cập nhật giao diện khi kiểm tra bản mới xong.

## Mới trong 1.125
- Bốn biểu tượng ở thanh tab đáy màn Cài đặt có hoạt cảnh riêng khi chọn: bàn phím (các phím nảy lên lần lượt như đang gõ), thanh trượt (ba nút gạt lắc qua lại rồi về chỗ), micro (nở nhẹ, sóng âm lan ra hai bên), bánh răng (xoay 90° có đà, hơi lố rồi chốt). Biểu tượng được chọn còn nảy nhẹ; chạm lại tab đang chọn để xem lại hoạt cảnh.
- Logo VietKey ở góc trái trên cùng đổi từ hình tròn sang hình vuông bo góc, giống biểu tượng ngoài launcher (tự vẽ nên máy nào cũng cùng một hình).

## Mới trong 1.124
- Sửa lỗi build trên GitHub do Maven Central giới hạn tải (429).

## Mới trong 1.122
- Thanh tab ở đáy màn Cài đặt đổ bóng đậm và rộng hơn để nổi bật hẳn lên so với nền; giao diện tối có thêm viền sáng mảnh vì bóng đen khó thấy trên nền đen.

## Mới trong 1.121
- Bỏ hoàn toàn hiệu ứng Liquid Glass (kính trong suốt, vệt sáng phản chiếu, viền sáng chéo, "thấu kính" giãn co như giọt nước) và các tuỳ chỉnh liên quan. Thanh tab ở đáy màn Cài đặt trở lại dạng nổi bo tròn, nền đặc theo giao diện sáng/tối; tab đang chọn nằm trên viên thuốc xanh nhạt trượt mượt sang tab mới.

## Mới trong 1.120
- Thanh tab ở đáy màn Cài đặt chuyển sang dạng Liquid Glass: nền kính trong suốt (nội dung cuộn phía sau lộ nhẹ), vệt sáng phản chiếu ở mép trên, viền sáng chéo và bóng đổ mềm; tab đang chọn nằm trong một "thấu kính" kính lỏng, khi đổi tab thấu kính trượt sang và giãn ra rồi co lại như giọt nước. Hỗ trợ cả giao diện sáng và tối.
- Logo VietKey ở đầu màn Cài đặt được bo tròn hoàn toàn, có bóng nhẹ.
- Thêm trạng thái "Phiên bản mới nhất" ở góc phải thanh trên cùng, luôn hiện: chữ MỜ khi đang là bản mới nhất; sáng lên thành viên thuốc xanh khi có bản mới. Chạm vào để kiểm tra cập nhật (biểu tượng xoay trong lúc kiểm tra, báo bằng thông báo ngắn kết quả); khi đã có bản mới thì chạm để tải và cài ngay. Thay thế nút "Cập nhật" cũ (chỉ hiện khi có bản mới).

## Mới trong 1.119
- Màn Cài đặt chuyển sang dạng 4 tab với thanh tab nổi bo tròn ở đáy màn hình: Gõ chữ (bật/chọn bàn phím, ngôn ngữ, kiểu gõ, tự sửa lỗi, gợi ý, từ viết tắt, ô gõ thử), Giao diện (kiểu và vị trí bàn phím, một tay, tách đôi, phản hồi khi gõ), Tiện ích (giọng nói, tiện ích bổ sung, dịch, viết hoa và bảng ghi tạm), Hệ thống (giao diện màn Cài đặt, sao lưu, cập nhật). Bỏ kiểu nhóm thu gọn thanh xanh cũ.
- Biểu tượng nét mảnh cho từng tab (bàn phím, thanh trượt, micro, bánh răng); tab đang chọn tô xanh trên viên thuốc xanh nhạt trượt mượt sang tab mới.
- Hiệu ứng chuyển tab: trang cũ trượt ra và mờ dần, trang mới trượt vào theo đúng hướng. Có thể vuốt ngang để đổi tab (không kích hoạt khi chạm vào thanh trượt).
- Tab Hệ thống hiện chấm đỏ khi có bản cập nhật mới. Đổi giao diện sáng/tối không làm mất tab đang xem.

## Mới trong 1.118
- Nút Cập nhật trên thanh trên cùng nhỏ gọn hơn (biểu tượng, chữ và đệm nhỏ đi), hiệu ứng nhấp nhô nhẹ hơn và nở sang trái từ mép phải, để không còn bị lẹm ra ngoài vùng hiển thị.

## Mới trong 1.117
- Bỏ thanh tiêu đề hệ thống "VietKey by HuyArs" ở trên cùng màn Cài đặt (đang bị lặp với thanh logo). Thanh trạng thái của máy đổi cùng màu với thanh logo cho liền mạch.
- Tên tác giả "Trần Huy (HuyArs 098 2324 000)" nay nằm cố định ngay dưới logo trong thanh trên cùng, không cuộn theo nội dung.

## Mới trong 1.116
- Thanh tiêu đề trên cùng của màn Cài đặt nay cố định (không cuộn theo nội dung) và có nút "Cập nhật" dạng viên thuốc xanh ở góc phải, chỉ hiện khi có bản mới (kèm số build, nhấp nhô nhẹ để dễ thấy). Chạm vào là tải và cài ngay; trong lúc đó nút đổi thành "Đang tải 37%" rồi "Đang cài".
- Khôi phục cập nhật ngay trong app: thêm lại quyền REQUEST_INSTALL_PACKAGES và bộ cài tự động (lần đầu app sẽ mở trang cho phép "Cài ứng dụng không rõ nguồn"). Vẫn không có quyền gỡ ứng dụng REQUEST_DELETE_PACKAGES; khi khác chữ ký app lưu APK rồi mở trang thông tin app để bạn tự gỡ.
- Giữ các thay đổi của bản 1.115: tắt cờ debuggable cho mọi kiểu build và dùng khoá ký riêng của VietKey (khác chữ ký bản 1.114 trở về trước nên lần đầu phải gỡ bản cũ rồi cài; hãy Sao lưu trước).

## Mới trong 1.115
- Tắt cờ gỡ lỗi (debuggable) cho mọi kiểu build, để app không còn xuất hiện trong "Chọn ứng dụng gỡ lỗi" của Tuỳ chọn nhà phát triển. Một số app ngân hàng (HSBC...) coi app debuggable là rủi ro.
- Đổi khoá ký sang khoá riêng của VietKey, bỏ chứng chỉ "Android Debug" mặc định. Vì khác chữ ký nên bản này không cài đè lên bản cũ được: hãy Sao lưu trong app, gỡ VietKey bản cũ, cài bản này rồi Khôi phục. Từ bản sau cài đè bình thường.

## Mới trong 1.114
- Thử nghiệm cho app ngân hàng (HSBC): gỡ hai quyền REQUEST_INSTALL_PACKAGES và REQUEST_DELETE_PACKAGES khỏi app, đồng thời bỏ bộ cài tự động. Nếu HSBC vẫn chặn thì quay lại bản 1.113.
- Nút Cập nhật nay chỉ tải APK mới về thư mục Tải xuống (tên VietKey-build<số build>.apk). Bạn mở file đó từ trình quản lý file hoặc trình duyệt rồi bấm Cài đặt để cài đè; có nút "Mở Tải xuống" để vào thẳng thư mục.
- Khi bản mới khác chữ ký với bản đang cài: vẫn lưu APK vào Tải xuống, rồi mở trang thông tin app để bạn tự bấm Gỡ cài đặt (app không còn tự mở hộp thoại gỡ).

## Mới trong 1.113
- Gỡ hoàn toàn các chức năng dùng Trợ năng (Accessibility) vì làm một số app ngân hàng không chạy: xoá dịch vụ "VietKey gửi nhanh", quyền WRITE_SECURE_SETTINGS và ba dòng cài đặt liên quan (Gửi nhanh trong app chat, Gửi nhanh tự bật Trợ năng, Quyền tự bật Trợ năng qua ADB). Nút Gửi trên màn ghi âm vẫn dùng: ô có phím gửi/tìm/đi thì dùng đúng phím đó, còn lại gửi phím Enter (app chat như Zalo, Messenger cần bật "nhấn Enter để gửi"). Sau khi cài bản này, dịch vụ Trợ năng cũ tự biến mất khỏi Cài đặt > Trợ năng.

## Mới trong 1.112
- Sửa: chạm logo VietKey chỉ ẩn hoặc hiện các chú thích dưới mỗi nhóm cài đặt; dòng giải thích nhỏ ngay dưới tên từng chức năng luôn hiện, không bị ẩn theo.

## Mới trong 1.111
- Màn Cài đặt gọn hơn: gom các mục thành 5 nhóm thu gọn được (Gõ chữ; Giao diện bàn phím; Giọng nói, tiện ích & ghi tạm; Phản hồi khi gõ; Hệ thống: giao diện, sao lưu & cập nhật). Chạm thanh xanh để mở hoặc đóng, app nhớ trạng thái từng nhóm; mặc định chỉ mở nhóm Gõ chữ. Mục "Giao diện màn cài đặt" chuyển vào nhóm Hệ thống.
- Rút gọn tên các dòng cài đặt dài: tên ngắn ở trên, phần giải thích chuyển xuống dòng chữ nhỏ bên dưới (chạm logo VietKey để ẩn hoặc hiện các dòng giải thích như các chú thích khác). Không đổi chức năng và không đổi khoá cài đặt nên cài đặt và file sao lưu cũ vẫn dùng được.

## Mới trong 1.110
- Thêm công tắc "Gõ tiếng Việt ở mọi ô" (Cài đặt > Kiểu gõ, mặc định tắt) để sửa lỗi không gõ được tiếng Việt ở ô tìm kiếm của Shopee: khi bật, ô tự khai báo không phải chữ (TYPE_NULL) hoặc kiểu email vẫn ghép dấu Telex / VNI như ô chữ thường, không bị ép sang English. Ô mật khẩu, ô số, điện thoại, ngày giờ giữ nguyên; ô email vẫn không học từ.

## Mới trong 1.109
- Ô PIN và ô chỉ nhập số: hiện bàn số riêng, phím lớn gồm 1-9, 0, nút xoá và nút Xong cao ba hàng (nút #+= mở trang số có ký hiệu, ABC về bàn chữ). Áp dụng cho ô số nguyên (kể cả mật khẩu số) và ô chữ có gợi ý là PIN, OTP, mã xác thực, CCCD / CMND. Ô số thập phân, điện thoại, ngày giờ vẫn dùng trang số có ký hiệu. Có công tắc trong Cài đặt > Tiện ích bổ sung (mặc định bật).

## Mới trong 1.108
- Tự chuyển sang bàn số: ô nhập ngày giờ (kiểu ngày tháng, giờ) nay mở thẳng bàn số như ô số và ô điện thoại, và chạm hai lần dấu cách không còn đổi thành dấu chấm ở các ô này.
- Tự chuyển sang bàn số theo gợi ý của ô chữ: nếu gợi ý của ô cho thấy chỉ nhập số (ngày sinh, mã OTP / xác thực, số tiền, CCCD / CMND, số điện thoại) thì mở bàn số khi vừa chạm vào ô. Ô nhiều dòng, mật khẩu, email, hoặc gợi ý có chữ như "nội dung", "ghi chú", "tìm kiếm" thì giữ bàn chữ; ô tự khởi động lại giữa chừng không bị kéo ngược về bàn số khi bạn đã bấm ABC. Có công tắc trong Cài đặt > Tiện ích bổ sung (mặc định bật).

## Mới trong 1.107
- Bảng emoji: vuốt ngang để tìm emoji nay trôi mượt. Nhả tay là lưới tiếp tục trôi theo đà rồi chậm dần (trước đây dừng khựng ngay khi nhả tay); chạm vào khi đang trôi thì giữ lại ngay mà không chọn nhầm emoji.
- Bảng emoji: bỏ cú giật một đoạn nhỏ lúc bắt đầu vuốt; vẽ nhẹ hơn mỗi khung hình (không cấp phát bộ nhớ lặp lại, danh sách "thường dùng" được lưu sẵn, vị trí cột làm tròn theo điểm ảnh nên biểu tượng không nhoè khi đang trôi).

## Mới trong 1.106
- Ghi âm giọng nói: khi app chủ gửi tin và xoá sạch ô nhập (ví dụ bấm nút Gửi của Zalo, Messenger) trong lúc đang ghi âm hoặc đang tạm dừng, bàn phím dừng ghi âm luôn và đóng màn ghi âm, không còn chèn lại đoạn chữ cũ vào ô nhập.
- Kết quả nhận diện đến trễ sau khi đã dừng, đóng hoặc xoá ghi âm bị bỏ qua hoàn toàn (mỗi lượt ghi âm có mã riêng), nên chữ của lượt cũ không bao giờ hiện lại.

## Mới trong 1.105
- Xoá hẳn hai chức năng: giữ phím dấu , để mở ghi âm, và đọc lệnh dấu câu bằng giọng nói ("chấm", "phẩy", "chấm hỏi", "xuống dòng"...). Bàn phím vẫn tự thêm dấu chấm, phẩy theo ngữ cảnh câu nói. Giữ phím Mic ở hàng dưới vẫn nổi dấu , như cũ.
- Thiết kế lại tiêu đề các mục trong Cài đặt cho nổi bật: thanh màu bên trái, chữ đậm màu xanh trên nền xanh nhạt (sáng / tối đều rõ).

## Mới trong 1.104
- Bỏ khỏi Cài đặt hai công tắc "Giữ phím dấu , để mở ghi âm" và "Đọc lệnh dấu câu": hai chức năng này nay luôn bật.
- Chạm logo VietKey ở đầu màn Cài đặt để ẩn / hiện tất cả dòng chú thích giải thích dưới mỗi mục (nhớ lựa chọn; dòng phiên bản vẫn luôn hiện).

## Mới trong 1.103
- Vuốt lên từ phím xoá để đổi giao diện bàn phím theo vòng: Sáng, Tối, Auto (Auto theo chế độ tối của máy). Chữ nhỏ "Sáng" / "Tối" / "Auto" ở góc trên bên phải phím xoá cho biết chế độ đang dùng; lựa chọn được nhớ cho lần mở sau. Chữ đã xoá lúc chạm xuống phím được trả lại nguyên vẹn khi đó là cú vuốt lên. Không có công tắc trong Cài đặt.

## Mới trong 1.102
- Màn Cài đặt có giao diện tối: mục "GIAO DIỆN MÀN CÀI ĐẶT" chọn Tự động (theo chế độ tối của máy) / Sáng / Tối. Áp dụng cho cả màn hình lẫn các hộp thoại.
- Thêm mục "LỀ HAI BÊN (XOAY NGANG / TÁCH ĐÔI)": hai thanh trượt Lề trái và Lề phải (0 đến 60 dp) để chừa thêm khoảng trống ở mép, cho dễ bấm các phím sát hai mép. Có tác dụng khi xoay ngang và khi tách đôi (mỗi nửa dịch vào theo lề, phím tự thu vừa đủ).

## Mới trong 1.101
- Thêm mục "TỪ VIẾT TẮT" trong Cài đặt: tự tạo từ viết tắt của riêng mình (ví dụ "tn" thành "Thái Nguyên", "stk" thành số tài khoản hay dùng, "cx" thành cả câu chào). Chạm "Tạo và quản lý từ viết tắt" để thêm, sửa, xoá; có công tắc bật / tắt.
- Gõ từ viết tắt rồi bấm dấu cách hoặc xuống dòng là bàn phím thay bằng nội dung đầy đủ. Không phân biệt hoa thường (gõ hoa chữ đầu thì nội dung cũng hoa chữ đầu), nội dung được nhiều dòng. Không thay ở ô mật khẩu, email, địa chỉ web.
- Từ viết tắt được lưu trên máy và có trong file sao lưu / khôi phục.

## Mới trong 1.100
- Sửa lỗi biên dịch của bản 1.99 (không build được APK): một chỗ gọi hàm chụp ảnh hiệu ứng trượt ở màn ghi âm bị nhầm tham số sau khi thêm bộ ảnh dùng lại. Hiệu ứng chuyển tab mượt hơn của 1.99 giữ nguyên.

## Mới trong 1.99
- Hiệu ứng trượt khi chuyển tab (chữ / số / ký hiệu / emoji / ghi tạm, nhóm emoji, dải dịch / tìm kiếm) mượt hơn, nhất là trên màn hình 120 Hz: tab mới được chụp sẵn một lần, mỗi khung hình chỉ còn dán hai ảnh thay vì vẽ lại cả bàn phím (trước đây còn vẽ thân bàn phím hai lần mỗi khung).
- Hai ảnh chụp dùng cho hiệu ứng được dùng lại giữa các lần chuyển tab, không cấp phát vài MB mới mỗi lần nên không bị dọn bộ nhớ làm khựng giữa chừng.

## Mới trong 1.98
- Chữ gợi ý vuốt lên căn trái: chữ đầu tiên của nhãn nằm ngay trên phím cần vuốt, nhãn dài lấn sang bên phải (gần mép phải màn hình thì tự dịch vào cho đủ chữ).
- Vuốt lên chỉ gợi ý tối đa 5 từ (trước là 8) cho đỡ rối mắt; từ phù hợp nhất được xếp trước, email / tên đăng nhập đã nhớ vẫn ưu tiên hơn từ thường.

## Mới trong 1.97
- Sửa lỗi bản 1.96 làm bàn phím văng ngay khi mở (mất phím): bước gộp từ mình hay gõ với kho từ mẫu khi xếp hạng gợi ý đọc vượt cuối danh sách. Đã sửa, và thêm lớp phòng hờ để lỗi xếp hạng gợi ý nếu có cũng không bao giờ làm sập bàn phím.

## Mới trong 1.96
- Học từ chặt hơn, không còn nhớ từ sai chính tả / gõ nhầm: tiếng Việt kiểm tra thêm quy tắc chính tả (âm tiết kết thúc c, ch, p, t phải có dấu sắc hoặc nặng, nên "đươc", "hoc" không được học; c / g / ng chỉ đứng trước e, ê, i khi viết k / gh / ngh). Tiếng English bỏ qua chữ gõ bừa trên hàng phím (asdf, hjkl, qwert...), nhiều phụ âm liền nhau, và chữ bị đảo hai ký tự của một từ quen (recieve, wiht...).
- Từ chưa có trong kho mẫu phải do chính bạn gõ từ 2 lần mới được đưa vào gợi ý: từ gõ nhầm một lần không bao giờ hiện lại. Từ đã lỡ học một lần từ các bản trước cũng bị ẩn theo cách này.
- Vừa gõ xong một từ (bấm dấu cách) mà xoá lùi vào sửa ngay thì lần học từ đó được gỡ đi, nên gõ sai rồi sửa lại không còn bị nhớ.
- Mượt hơn, bớt khựng: lưu từ đã học và kho cá nhân chuyển sang luồng nền (trước đây ghi file ngay trên luồng giao diện, cứ vài từ lại khựng một nhịp); học thêm một từ không còn phải xếp lại cả kho từ mẫu; vuốt lên gợi ý English mình hay viết không còn xếp cả kho mỗi phím gõ; bỏ lần đọc ô nhập thừa mỗi khi bấm dấu cách ở ô không học email / số; bóng phím Shift / Xoá / Enter dựng một lần thay vì mỗi khung hình.

## Mới trong 1.95
- Vuốt lên gợi ý cả CỤM, không chỉ từ đơn: từ hay đi liền nhau (cụm quen dùng, tên địa danh, tên hãng xe) được nối thành một nhãn đủ chữ, ví dụ "Thái Nguyên", "Kia Morning", "cảm ơn anh chị".
- Email / tên đăng nhập đã nhớ hiện NGUYÊN chuỗi trên phím vuốt lên (ví dụ "tranquochuy1"), ưu tiên hơn từ thường; chạm vuốt là điền cả chuỗi. Ô tên đăng nhập còn trống cũng gợi ý các mục hay dùng.
- Nhãn vuốt lên không bao giờ bị cắt hay thu nhỏ: nhãn dài lấn sang chỗ phím bên cạnh, không còn chỗ thì xếp lên dòng thứ hai ngay phía trên, nhãn không hiện được thì cũng không chọn nhầm.
- Kho từ có sẵn lớn hơn nhiều: hơn 700 từ tiếng Việt thông dụng, hơn 800 từ tiếng Anh thông dụng, hơn 140 câu hay dùng khi bán xe / nhắn tin công việc, và hơn 300 tên riêng (63 tỉnh thành, địa danh Thái Nguyên / Hà Nội, hãng xe và đời xe KIA, MAZDA, HOWO Sitrak, Hyundai, Toyota, Ford, VinFast..., ngân hàng, ứng dụng). Tên riêng tự viết hoa đúng.
- Gõ tiếng Việt mà chữ không phải đầu của từ tiếng Việt nào thì gợi ý thêm từ tiếng Anh thông dụng.
- Sửa giật lag khi bật cả vuốt lên và thanh gợi ý: bỏ tính lại cả kho từ ở mỗi phím gõ (nhớ sẵn bỏ dấu và xếp hạng), tính bố cục nhãn một lần thay vì mỗi khung hình, chỉ đọc văn bản trước con trỏ một lần mỗi phím, nạp sẵn kho từ ở luồng nền lúc mở bàn phím.

## Mới trong 1.94
- Chữ gợi ý vuốt lên giữ nguyên cỡ, không thu nhỏ, không cắt "…": nhãn dài lấn sang chỗ phím bên cạnh, các nhãn cạnh nhau tự dạt ra cho khỏi đè. Hàng quá chật thì ẩn bớt nhãn của từ ngắn nhất.

## Mới trong 1.93
- Sửa chữ gợi ý vuốt lên bị cắt ("Tranq…"): nhãn nay được rộng hơn phím để hiện đủ chữ, các nhãn cạnh nhau tự dạt ra cho khỏi đè; chật quá mới thu nhỏ chữ (tối thiểu 8,5dp), hết cách mới rút gọn.
- Sửa học thiếu ký tự: một số app trả chữ trễ nên từ vừa gõ xong bị học thiếu ký tự cuối (ví dụ "Tranquoc" thành "Tranquo"); nay học theo đúng chữ bộ gõ đã chốt. Từ lạ (tên riêng, thương hiệu) được học tới 24 chữ cái (trước là 14).

## Mới trong 1.92
- Dải gợi ý không còn cắt chữ bằng "…": chữ nào không vừa ô thì các ô khác nhường chỗ (ô rỗng thu lại, vẫn chưa đủ thì ô dài chiếm cả dải) và chữ được thu nhỏ vừa phải để hiện đủ.
- Sửa lỗi gợi ý thiếu: tên đăng nhập có chữ số (ví dụ "tranquochuy1") không còn bị học thành từ "tranquochuy". Chữ liền với số, "_" hoặc "@" không được học như từ thường; những mảnh đã lỡ học sẽ tự gỡ ngay khi bạn gõ xong email / tên đăng nhập đó (hoặc lần mở bàn phím sau).
- Tên đăng nhập có cả chữ lẫn số được nhớ ở mọi ô chữ (không cần nhãn "đăng nhập"); ở ô đăng nhập gợi ý ngay từ lần sau; ở ô thường cần đã dùng 2 lần mới gợi ý.

## Mới trong 1.91
- Gợi ý email / số điện thoại / tên đăng nhập quá dài so với ô thì tự chiếm cả dải gợi ý (các ô kia tạm ẩn) để hiện đủ, không còn bị cắt thành "tranquoch…".
- Sửa: tên đăng nhập, email gõ xong có thể bị nhớ thiếu ký tự cuối (ví dụ "tranquochuy1" thành "tranquochuy") do một số app trả chữ trễ một ký tự; nay đọc lại chữ ngay lúc chốt.

## Mới trong 1.90
- Tự nhớ email, số điện thoại di động và tên đăng nhập bạn hay gõ, rồi gợi ý trên dải gợi ý ở mọi ô chữ (không chỉ ô email): gõ vài ký tự đầu là hiện, ô gợi ý được nới rộng để hiện đủ nội dung. Chạm để điền cả chuỗi. Không nhớ mật khẩu hay dãy số dài (số tài khoản, số thẻ); không học ở ô mật khẩu, tab ẩn danh, app ngân hàng.
- Tên riêng, địa danh, thương hiệu (Đà Nẵng, Toyota, VinFast...) viết hoa giữa câu từ 2 lần thì được nhớ cả cách viết hoa, gợi ý ra đúng chữ hoa; từ viết hoa kiểu này chỉ cần gặp 2 lần (thay vì 3) là được học.
- Cài đặt > Gợi ý từ: thêm công tắc "Gợi ý email, số điện thoại, tên đăng nhập mình hay gõ" (mặc định bật). Dữ liệu mới nằm trong file sao lưu / khôi phục.

## Mới trong 1.89
- Gõ tiếng Việt vẫn gợi ý tối đa 2 từ English mình hay viết trên các phím vuốt lên còn trống (từ tiếng Việt luôn được xếp trước). Chữ English gõ khi đang ở chế độ Việt (bộ gõ tự trả lại chữ gốc) được học vào bộ English sau khi gặp 2 lần; từ chỉ hiện khi đã gặp từ 2 lần trở lên, và theo ngữ cảnh (từ liền trước) khi chưa gõ chữ nào.
- Cài đặt > Gợi ý từ: thêm công tắc "Gõ tiếng Việt vẫn gợi ý vài từ English mình hay viết (vuốt lên)" (mặc định bật; cũng tắt theo nếu tắt "Gợi ý English").

## Mới trong 1.88
- Tinh giản code, không đổi chức năng: gộp đoạn kiểm tra quyền micro và đoạn vẽ nút đóng bị lặp, bỏ hàm / biến / import không còn dùng.
- Màn ghi âm vẽ nhẹ hơn: nền chuyển màu và các biểu tượng nút được dựng một lần rồi dùng lại thay vì tạo mới mỗi khung hình.

## Mới trong 1.87
- Vào màn ghi âm: chữ tiên đoán trên phím mờ dần rồi mất hẳn trước (khoảng 0,15 giây), xong mới trượt vào màn ghi âm; khi thoát ghi âm, chữ tiên đoán hiện lại mờ dần sau khi hiệu ứng kết thúc.

## Mới trong 1.86
- Bấm micro (nút trên thanh công cụ hoặc phím micro ở bàn phím) cũng có hiệu ứng trượt ngang mượt như đổi tab: bàn phím trượt sang trái, màn ghi âm trượt vào từ bên phải.

## Mới trong 1.85
- Thoát giao diện ghi âm (vuốt xuống, X, Sửa, Gửi) có hiệu ứng mượt: màn ghi âm trượt xuống và mờ dần, bàn phím chữ hiện dần từ mờ nhoè tới rõ nét.

## Mới trong 1.84
- Ở giao diện ghi âm, vuốt xuống ở bất kỳ đâu trên màn ghi âm để về bàn phím chữ (giữ chữ đã nhận, như bấm nút X).

## Mới trong 1.83
- Cài đặt > Nhận diện giọng nói: thêm công tắc "Hiện nút Gửi trong giao diện ghi âm". Bật: giữ nguyên Gửi, Xóa, Sửa như cũ. Tắt: nút Sửa thế vào vị trí nút Gửi, nút Xóa giữ nguyên chỗ.
- Mở màn ghi âm lần đầu hiện "Chạm để bắt đầu" thay vì "Đã tạm dừng".

## Mới trong 1.82
- Bỏ "Chế độ AI" khỏi nút Tìm kiếm Google (Google luôn hỏi xác nhận và chờ vài giây nên không tìm tức thì). Công cụ mặc định giờ là Google; ai đã chọn Chế độ AI trước đây sẽ tự về Google.
- Bấm micro chỉ mở màn ghi âm ở trạng thái chờ ("Đã tạm dừng"), không tự ghi âm nữa; chạm nút micro giữa màn hình để bắt đầu nói.
- Chạm vào dải sóng âm để tạm dừng hoặc nói tiếp (như nút micro giữa màn hình).

## Mới trong 1.81
- Chế độ AI giờ mở bằng ứng dụng Google trước (nhanh hơn, không phải chờ Chrome khởi động); máy không có ứng dụng Google hoặc ứng dụng không nhận địa chỉ này thì tự dùng Chrome như cũ.

## Mới trong 1.80
- Sửa lỗi Chế độ AI (công cụ mặc định của nút Tìm kiếm Google) mở ra nhưng không tự tìm từ khoá đã gõ: dùng địa chỉ Chế độ AI đầy đủ để Google chạy tìm ngay.
- Nút chọn công cụ ghi rõ "Chế độ AI" thay vì "AI".

## Mới trong 1.79
- Nút Tìm kiếm Google thêm công cụ thứ 5 là "Chế độ AI" của Google (mở bằng Chrome, trả lời bằng AI), và đặt làm mặc định. Bấm nút tên công cụ để đổi sang Google / Chrome / YouTube / Maps khi cần. Nếu Chế độ AI chưa có cho tài khoản hoặc khu vực của bạn thì Google tự hiện kết quả tìm kiếm thường.
- Ô địa chỉ web và ô tìm kiếm không còn tự chuyển sang English; chỉ ô mật khẩu và ô email mới tạm chuyển.

## Mới trong 1.78
- Ô nhập email và địa chỉ web cũng tự tạm chuyển sang English như ô mật khẩu (phím cách hiện EN, gõ thẳng không qua Telex/VNI); rời ô là tự về lại ngôn ngữ đang chọn. Gợi ý từ và tự viết hoa ở các ô này giữ nguyên.

## Mới trong 1.77
- Vuốt lên trên phím Shift để bật caps lock ngay (icon Shift chuyển cam có gạch dưới); chạm Shift một lần để về bình thường. Chạm đúp Shift vẫn bật caps lock như cũ.
- Ô nhập mật khẩu tự nhận diện và tạm chuyển sang English (phím cách hiện EN, gõ thẳng không qua Telex/VNI); rời ô là tự về lại ngôn ngữ bạn đang chọn (VN). Trong ô mật khẩu cũng tắt tự viết hoa đầu câu và gợi ý từ. Nếu bạn tự đổi ngôn ngữ ngay trong ô đó thì giữ theo lựa chọn của bạn.

## Mới trong 1.76
- Phím cách hiện ngôn ngữ đang chọn: chữ VN hoặc EN nhỏ, in đậm, ở góc trên bên phải phím để nhận biết nhanh.

## Mới trong 1.75
- Nút ⊞ không còn tự thu lại sau khi chọn tiện ích: dải tiện ích chỉ thu khi bạn bấm lại ⊞; trạng thái xổ / thu được giữ nguyên khi đổi ô nhập.

## Mới trong 1.74
- Thanh công cụ gọn hơn với nút ⊞ ở bên trái: ngoài thanh chỉ còn Bảng ghi tạm và Micro; bấm ⊞ thì các tiện ích còn lại (Dịch, Tìm Google, Tính trả góp, Quét QR và các nút sau này) xổ ngang ra cùng hàng, trượt từ ⊞ sang phải lần lượt từng nút, rõ dần và phóng to nhẹ, ⊞ xoay 90°. Chọn xong một tiện ích thì dải tự thu lại; ⊞ có chấm xanh khi có tiện ích đang chạy mà dải đang thu.
- Cài đặt > Tiện ích bổ sung: thêm công tắc "Gom tiện ích vào nút ⊞" (mặc định bật; tắt để trở lại thanh trải đủ các nút như trước). "Sắp xếp thanh công cụ" vẫn dùng để đổi thứ tự các nút.

## Mới trong 1.73
- Sửa lỗi sao chép số điện thoại không hiện nút Dán nhanh: nhận thêm các kiểu sao chép số điện thoại của một số ứng dụng (liên kết tel:, nội dung không khai báo kiểu văn bản); nút không còn bị mất khi bàn phím bật tắt thoáng qua lúc đổi ô nhập hay đổi cửa sổ, mà giữ tối đa 3 phút kể từ lúc sao chép (hoặc tới khi bạn dán / bấm ×).
- Thiết kế lại thanh Dán nhanh cho đẹp hơn, kích thước giữ nguyên: viên thuốc nền xanh nhạt viền mảnh, biểu tượng bảng ghi tạm 3D, chữ "Dán" xanh đậm cùng vạch ngăn và phần xem trước, ảnh có viền trắng, nút × thành chấm tròn.

## Mới trong 1.72
- Phím ABC thiết kế lại giống phím 123: ba chữ A B C 3D nổi khối, mỗi chữ một màu (đỏ, xanh lá, xanh dương), cả ở bàn phím chính lẫn hàng dưới bảng emoji.

## Mới trong 1.71
- Phím 123 thiết kế lại: ba chữ số 3D nổi khối, mỗi số một màu (đỏ, xanh lá, xanh dương), nền phím giữ nguyên.
- Phím xuống dòng đổi sang biểu tượng Enter (⏎) 3D màu xanh giống phím Shift, nền phím cùng màu các phím chức năng. Khi ứng dụng yêu cầu nút hành động (Gửi, Tìm...) vẫn hiện chữ trắng trên nền xanh để dễ đọc.

## Mới trong 1.70
- Chỉnh lại màu nền phím Shift, Xoá, Xuống dòng cho ăn khớp bảng màu chung: Shift và Xoá dùng lại màu phím chức năng của giao diện, chỉ giữ icon 3D làm điểm nhấn; Xuống dòng là màu phím chức năng pha nhẹ xanh dương. Bóng sáng trên phím dịu hơn.

## Mới trong 1.69
- Phím Shift và phím Xoá nổi bật hơn: biểu tượng đổi sang dạng 3D đa sắc giống các biểu tượng trên thanh công cụ, nền phím có màu riêng và bóng sáng nổi khối. Shift màu xanh khi tắt, chuyển cam khi viết hoa một lần, cam đậm kèm gạch dưới khi caps lock; Xoá màu đỏ nhạt (cũng áp dụng ở hàng dưới bảng emoji).
- Phím xuống dòng có nền xanh lá nhạt kèm bóng sáng để có điểm nhấn; khi ứng dụng yêu cầu kiểu nút xanh (Gửi, Tìm...) vẫn giữ nền xanh dương như cũ. Có cả giao diện sáng và tối.

## Mới trong 1.68
- Nhắc cập nhật: VietKey tự kiểm tra ngầm khoảng 6 giờ một lần và hiện thông báo khi có bản mới, không cần vào Cài đặt bấm kiểm tra nữa. Mỗi bản mới chỉ báo một lần; chạm thông báo để mở mục Cập nhật. Bật/tắt ở Cài đặt > Cập nhật > "Nhắc khi có bản mới" (mặc định bật; Android 13 trở lên sẽ hỏi quyền thông báo). Lịch kiểm tra tự đặt lại sau khi khởi động máy và sau khi cập nhật app.
- Thanh tiến trình tải bản cập nhật đổi thành sóng âm: các thanh đứng nhấp nhô chạy sóng, phần đã tải màu xanh và dừng đúng theo % tải, phần chưa tải xám đứng yên.
- Changelog của bản đang cài luôn nằm trong mục Cập nhật (đóng gói ngay trong APK) nên không mất đi sau khi cập nhật hay khi mất mạng; thêm hàng "Lịch sử thay đổi" để xem toàn bộ các bản trước.

## Mới trong 1.67
- Sắp xếp thanh công cụ (Cài đặt > Tiện ích bổ sung) đổi sang kéo thả: giữ biểu tượng ≡ ở cuối mỗi hàng rồi kéo lên xuống, các hàng khác tự trượt nhường chỗ, thả tay là lưu ngay. Bỏ hai nút ▲ ▼. Vẫn có nút "Mặc định"; bánh răng cài đặt luôn cố định ở góc phải.

## Mới trong 1.66
- Tự nhận mã QR trong ảnh chụp màn hình: khi bàn phím lưu ảnh chụp màn hình mới, nó kiểm tra ngay trên máy (không gửi ảnh đi đâu) xem ảnh có mã QR không. Nếu có, trên thanh công cụ hiện nút "Quét QR" (cạnh nút "Dán ảnh" nếu đang hiện, có dấu × để bỏ qua); chạm vào là ra ngay thông tin chuyển khoản hoặc nội dung mã, không cần mở máy ảnh hay chọn ảnh. Nút tự ẩn sau 3 phút.
- Cài đặt > Tiện ích bổ sung: thêm công tắc "Tự nhận mã QR trong ảnh chụp màn hình". Tính năng dùng chung với "Tự lưu ảnh chụp màn hình vào bảng ghi tạm" nên cần bật mục đó và cấp quyền ảnh; cần bật nút Quét QR trên thanh công cụ.
- Tách phần đọc QR từ ảnh ra QrDecode.kt dùng chung cho màn quét QR và việc tự nhận QR trong ảnh chụp.

## Mới trong 1.65
- Chữ tiên đoán trên phím: khi hiệu ứng trượt ngang đổi trang (chữ / số / ký hiệu) kết thúc thì chữ tiên đoán mới mới hiện, mờ dần từ trong suốt lên rõ. Trong lúc đang trượt, chữ tiên đoán được ẩn đi (trước đây đứng yên đè lên trang đang trượt), nên cảm giác chuyển trang liền mạch hơn.
- Thêm "Sắp xếp thanh công cụ" (Cài đặt > Tiện ích bổ sung): chạm ▲ ▼ để đổi vị trí các nút ghi tạm, micro, dịch, Google, trả góp, QR; nút bánh răng cài đặt luôn cố định ở góc phải. Thứ tự lưu ngay, có trong file sao lưu, có nút "Mặc định" để về thứ tự ban đầu. Nút mới ở các bản sau tự nối vào cuối.
- Tự động nâng phiên bản mỗi bản cập nhật: số phiên bản và số build chỉ khai báo ở version.properties (app/build.gradle đọc từ đó). Chạy python3 tools/release.py để nâng phiên bản, tự thêm mục "Mới trong ..." vào README từ changes/NEXT.md và đóng gói zip VietKeyboard-v1_N.zip. Build sẽ báo lỗi nếu README chưa có mục của phiên bản hiện tại (bỏ qua bằng -PskipVerify=true); CI vẫn ghi đè số build bằng -PverCode=N.

## Mới trong 1.64
- Thanh công cụ: chỉ một chức năng hoạt động tại một thời điểm (ghi tạm, micro, dịch, Gemini/Google, vay, QR). Mở chức năng nào thì tự đóng các chức năng còn lại.
- Đổi tab trôi ngang mượt (300ms, giảm tốc dần): giữa các trang chữ / số / ký hiệu / emoji / ghi tạm, giữa các nhóm emoji (hướng trôi theo vị trí tab), và dải dịch / tìm kiếm / gợi ý.
- Bảng emoji: tiêu đề nhóm (ví dụ "ĐỒ ĂN") chuyển từ giữa thanh công cụ xuống ngay dưới thanh công cụ, căn góc trên bên trái cho dễ nhìn (khi dải gợi ý đang tắt).

## Mới trong 1.62
- Ô tìm emoji có dấu nháy nhấp nháy (màu xanh) ở vị trí sẽ gõ chữ, kể cả khi ô còn trống.
- Biểu tượng nút emoji đổi sang mặt cười tươi kiểu iOS 😀: mặt vàng, mắt nâu có điểm sáng, miệng há có hàm răng và lưỡi (Icons3D.kt).
- Thêm tab "Thường dùng" (biểu tượng 🕒) ở đầu hàng nhóm của bảng emoji: tự đếm số lần bạn gửi mỗi emoji (kể cả chọn từ ô tìm emoji), nhiều nhất lên trước, bằng nhau thì dùng gần nhất lên trước, giữ tối đa 40 emoji và nhớ lại khi tắt mở máy. Mở bảng emoji sẽ vào thẳng tab này khi đã có emoji; chưa có thì hiện dòng hướng dẫn.

## Mới trong 1.61
- Sửa lỗi chụp màn hình lúc bàn phím đang ẩn thì khi bàn phím hiện lại không thấy ảnh trên thanh công cụ: mỗi lần bàn phím hiện lại, nó dò bù ảnh chụp trong 30 phút gần đây (hệ thống có thể không báo cho bàn phím khi nó đang ẩn), đưa vào bảng ghi tạm và hiện nút dán nhanh. Mốc ảnh đã lưu được ghi nhớ nên không bị lưu trùng, kể cả khi bàn phím bị hệ thống tắt rồi mở lại.
- Ảnh chụp màn hình lên thanh công cụ nhanh hơn: nút "Dán ảnh" hiện ngay khi bàn phím thấy ảnh chụp mới (hình thu nhỏ thay vào sau khi đọc xong; chạm trong lúc chờ không làm mất nút); dò ảnh dày hơn (0,05 giây một lần trong 2 giây đầu, rồi 0,15 giây đến khoảng 11 giây) và luồng dò chạy mức ưu tiên cao.

## Mới trong 1.60
- Gợi ý từ không còn tự học từ sai chính tả / gõ lỗi: tiếng Việt chỉ học âm tiết hợp lệ, tiếng Anh bỏ các lỗi hay gặp (teh, recieve...), từ lặp chữ từ 3 lần ("quáaaa", "hellooo") hoặc không có nguyên âm. Từ lạ (tên riêng, thương hiệu) phải gõ đủ 3 lần mới được học. Từ lỗi đứng trước cũng không còn kéo theo từ sau vào bộ nhớ. Dữ liệu đã học ở bản cũ được dọn sạch khi mở bàn phím.
- Chữ gợi ý vuốt lên trên phím có nền xanh nhạt nhẹ (tự đổi sang xanh dịu khi để nền tối).
- Màn hình QR: nút bo tròn đồng bộ (nút chính xanh, nút phụ xanh nhạt, nút phụ trong suốt), thanh nút máy ảnh dạng viên thuốc đều nhau, thẻ kết quả trắng bo góc.
- Logo ngân hàng: ngân hàng nhận tiền trong QR và app ngân hàng đang chọn đều có logo cùng khung vuông bo góc, cùng kích thước (BankLogo.kt). Danh sách chọn app có logo mỗi dòng, app đang chọn tô xanh và có dấu tích. Muốn dùng logo thật: chép PNG vào res/drawable với tên bank_<mã>.png (ví dụ bank_vcb.png), ảnh tự vừa khít vào khung.

## Mới trong 1.59
- Bảng ghi tạm: bỏ dòng tiêu đề "BẢNG GHI TẠM · GIỮ ĐỂ GHIM" đang đè lên các biểu tượng thanh công cụ.
- Hàng đầu danh sách giờ có gợi ý "Giữ lâu một mục để ghim" ở bên trái và nút "Xoá hết" ở bên phải (chạm 2 lần để xác nhận, giữ mục đã ghim). Nút này không còn ở cuối danh sách.

## Mới trong 1.58
- Link mở app ngân hàng tạo đúng thứ tự tham số và cách mã hoá như ví dụ chính thức của VietQR cho BIDV SmartBanking (app, ba, am, tn, bn, url; dấu cách là %20).

## Mới trong 1.57
- Sửa lỗi app ngân hàng (thử với BIDV SmartBanking) mở lên nhưng không tự điền ngân hàng và số tài khoản: theo tài liệu VietQR, link tự điền cần đủ các tham số số tiền (am), nội dung (tn) và đường dẫn quay lại (url); trước đây QR không có số tiền thì các tham số này bị bỏ nên app không điền.
- QR có đủ thông tin: tự điền đủ ngân hàng, số tài khoản, tên, số tiền, nội dung, không hỏi gì thêm.
- QR không có số tiền: hiện hộp nhập nhanh số tiền và nội dung rồi mở app. Bỏ trống số tiền thì điền tạm 2.000đ, nội dung mặc định "Chuyen khoan"; cả hai sửa được trong app.
- Khi mở app ngân hàng, số tài khoản được sao chép sẵn vào bộ nhớ tạm để dán nếu app không tự điền.

## Mới trong 1.56
- Quét QR chuyển khoản: đọc "mềm" hơn nên QR tĩnh (không có số tiền) vẫn tự lấy được ngân hàng, số tài khoản, tên người nhận. Trước đây chỉ cần độ dài một trường lệch (hay gặp khi tên/nội dung có dấu tiếng Việt) là cả mã bị bỏ qua; nay đọc được cả hai cách tính độ dài và vẫn giữ các thông tin đã đọc được nếu phần đuôi lỗi.
- QR có đủ thông tin (số tiền, nội dung) vẫn tự điền đủ khi mở app ngân hàng; thiếu trường nào thì chỉ bỏ trường đó.
- Mở rộng danh sách ngân hàng tự điền: thêm nhiều ngân hàng/ví; ngân hàng chưa có trong bảng sẽ tự tra danh sách của VietQR (cần mạng lần đầu, sau đó lưu lại).
- Quét bằng camera: thử thêm kiểu xử lý ảnh thứ hai để đọc được QR in nhỏ, tương phản kém.

## Mới trong 1.55
- Cài đặt: thêm công tắc "Tự động xoá bảng ghi tạm sau 24 giờ (giữ mục đã ghim)". Mục nào được thêm quá 24 giờ và không ghim sẽ tự xoá khi bàn phím hiện hoặc khi mở bảng ghi tạm.
- Cài đặt: bỏ dòng "Xoá bảng ghi tạm".
- Nút "Xoá hết" không còn nằm trên thanh công cụ: chuyển xuống cuối danh sách trong bảng ghi tạm (chạm 2 lần để xác nhận, giữ mục đã ghim).

## Mới trong 1.54
- Ảnh chụp màn hình hiện nút "Dán ảnh" nhanh nhất có thể: kiểm tra ngay khi hệ thống báo có ảnh (bỏ độ trễ chờ 150 ms), dò lại mỗi 0,1 giây thay vì 0,3 giây, chạy trên luồng riêng nên không bị nghẽn.
- Lưu ảnh nhanh hơn: đọc ảnh 1 lần vào bộ nhớ, tạo thumbnail trực tiếp từ bộ nhớ (không đọc/giải mã lại file), nút dán nhanh hiện ngay khi thumbnail xong, việc ghi danh mục làm sau.
- Sửa lỗi dừng dò sớm khi vừa chụp 2 ảnh liên tiếp trong 30 giây; ảnh ghi dở không còn bị lưu hỏng.

## Mới trong 1.53
- Ảnh chụp màn hình hiện nút "Dán ảnh" trên thanh công cụ gần như ngay lập tức, như khi sao chép văn bản: rút ngắn thời gian chờ phát hiện ảnh, tự thử lại nhanh nếu hệ thống còn đang ghi ảnh.
- Cùng một ảnh vừa được lưu rồi hệ thống báo sao chép tiếp: giữ nguyên một mục, nút dán nhanh không chớp tắt.
- Lưu ý: tính năng tự lưu ảnh chụp cần bật "Tự lưu ảnh chụp màn hình vào bảng ghi tạm" và cấp quyền ảnh (Android 14 trở lên: chọn "Cho phép tất cả ảnh", không chọn "Chỉ ảnh đã chọn").

## Mới trong 1.52
- Lịch sử máy tính: mỗi dòng ghi cả dãy phép tính từ đầu đến khi bấm "=", ví dụ "1.000.000 + 350.000 − 10% =" kèm kết quả; dãy dài tự xuống dòng để xem trọn. Phím % hiện đúng là "10%".
- Dòng phép tính đang làm trên màn hình cũng hiện cả dãy (dãy quá dài thì giữ phần mới nhất).
- Quét QR: thêm nút "Chọn ảnh" để đọc mã QR từ ảnh trong máy (ảnh chụp màn hình, ảnh được gửi tới). Không cần quyền truy cập ảnh, đọc ngay trên máy; QR chuyển khoản cũng nhận diện như khi quét bằng camera.

## Mới trong 1.51
- Máy tính trong bảng trả góp có nút "Lịch sử": liệt kê các phép tính đã làm (phép tính và kết quả, mới nhất ở trên) để đối soát cho khớp. Mỗi bước khi tính nối tiếp cũng được ghi.
- Kéo để cuộn, chạm một dòng để dùng lại kết quả, "Xoá lịch sử" để xoá. Tối đa 100 dòng, chỉ lưu tạm trong bộ nhớ.

## Mới trong 1.50
- QR chuyển khoản: thêm nút "Mở app ngân hàng để chuyển khoản". Chọn app ngân hàng của bạn một lần (có nút đổi), bàn phím mở app và điền sẵn tài khoản nhận, số tiền, nội dung nếu app hỗ trợ tự điền.
- Dùng dịch vụ deeplink công khai dl.vietqr.io và cần mạng khi bấm; thông tin chuyển khoản đi qua dịch vụ này. Tắt tại Cài đặt > Tiện ích bổ sung.
- Ngân hàng nhận chưa có mã trong bảng, QR thẻ hoặc không tải được danh sách app: dùng nút sao chép số tài khoản như cũ.

## Mới trong 1.49
- Quét QR nhận ra mã QR chuyển khoản VietQR: hiện ngân hàng (tra theo mã BIN), số tài khoản hoặc số thẻ, tên người nhận, số tiền, nội dung.
- Nút "Chèn thông tin chuyển khoản" (nhiều dòng), "Chèn gọn: ngân hàng - số TK - tên" và "Sao chép số tài khoản".
- Kiểm tra mã CRC của QR, sai thì cảnh báo đỏ (QR có thể bị sửa hoặc in lỗi). Xử lý hoàn toàn trên máy.
- BIN chưa có trong bảng vẫn đọc được, hiện "Ngân hàng (BIN xxxxxx)". QR ví điện tử và QR thường giữ nguyên cách xử lý cũ.

## Mới trong 1.48
- Bảng trả góp có nút "Máy tính ⇄" ở thanh tiêu đề: chuyển sang máy tính cơ bản (+ − × ÷ %) để tính tiền nhanh; bấm "Trả góp ⇄" để quay lại.
- Số hiển thị theo kiểu Việt (chấm ngăn nghìn, phẩy thập phân), có phím 000. Nút "Chèn" đưa kết quả vào ô đang gõ.
- Bảng nhớ chế độ đang dùng lần trước.

## Mới trong 1.47
- Thêm nút quét mã QR trên thanh công cụ: chèn nội dung vào ô đang gõ, sao chép hoặc mở liên kết. Lần đầu cần cấp quyền máy ảnh.
- Quét ngay trên máy, không lưu hay gửi ảnh. Bật/tắt tại Cài đặt > Tiện ích bổ sung.
- Phím emoji đổi sang biểu tượng mặt cười 3D.
- Thanh công cụ tự thu khoảng cách khi nhiều biểu tượng.

## Mới trong 1.46
- Vuốt chọn từ: tăng lên tối đa 6 từ gợi ý trên phím.
- Đoán từ tiếp theo theo 3 từ đứng trước, nhớ cả những từ bạn hay dùng để mở đầu câu.
- Gợi ý cụm câu hay dùng dài hơn (tối đa 4 từ trên thanh gợi ý).
- Luôn tự học thói quen gõ, học cả câu nhập bằng giọng nói; lưu dần trong lúc dùng. Vẫn không học ở ô mật khẩu, email, địa chỉ web, tab ẩn danh.
- Bỏ công tắc học từ và mục "Xoá từ đã học" trong cài đặt. Dữ liệu đã học trước đây được giữ nguyên.

## Mới trong 1.45
- Vuốt chọn từ: từ được chọn bay lên, phóng nhẹ rồi mờ dần.
- Từ tiên đoán mới trên phím hiện rõ dần đều.
- Nhãn từ tiên đoán đổi từ nền xanh sang nền xám nhạt theo màu bàn phím (tự đổi sáng/tối).

## Mới trong 1.44
- Vuốt lên chọn từ kiểu BlackBerry 10: tối đa 4 từ tiên đoán hiện ngay trên các phím chữ, vuốt phím đó lên để chèn từ kèm dấu cách.
- Đang gõ dở thì từ nằm trên phím của chữ tiếp theo; sau dấu cách thì đoán từ kế tiếp, đặt trên chữ cái đầu.
- Bật/tắt tại Cài đặt > Gợi ý từ > "Vuốt lên phím chữ để chọn từ". Hoạt động cả khi tắt dải gợi ý.

## Mới trong 1.43
- Màn ghi âm: sóng âm và vòng sóng quanh nút micro chỉ chạy khi đang nói; im lặng hoặc tạm dừng thì đứng yên.
- Thêm nút Sửa (màu cam) cạnh nút Xóa: dừng ghi âm, giữ nguyên chữ và về bàn phím để sửa.
- Nút Gửi, Xóa, Sửa cùng kích thước, tự co theo bề rộng màn hình.

## Mới trong 1.42
- Thêm phím Mic ở hàng dưới bàn phím (mặc định bật): chạm để ghi âm giọng nói, giống nút micro trên thanh công cụ.
- Giữ phím Mic (khoảng 0,35 giây) nổi lên dấu , và nhả tay để gõ; sau đó phím trở lại Mic.
- Bật/tắt tại Cài đặt > Nhận diện giọng nói > "Phím Mic ở bàn phím". Tắt đi thì bàn phím về như cũ. Ô email vẫn giữ phím @.
- Khi nút Hoàn tác hiện lên, các biểu tượng bị che trên thanh công cụ tạm ẩn, hết Hoàn tác thì hiện lại.

## Mới trong 1.41
- Màn ghi âm: nút Xóa (đỏ) chuyển sang bên phải nút micro, đối xứng và cùng kích thước nút Gửi.
- Bấm Xóa chỉ xoá chữ rồi tạm dừng, không tự ghi âm lại; bấm nút micro để ghi âm tiếp.
- Dòng chú thích "Chạm để tạm dừng / nói tiếp" chuyển lên trên nút micro; sóng âm và chữ xem trước dịch lên một chút cho khỏi đè nhau.
- Giữ phím dấu , (khoảng 0,5 giây) để mở ghi âm giọng nói; công tắc ở Cài đặt > Nhận diện giọng nói (cần bật "Hiện dấu , và . cạnh phím cách" để thấy phím dấu ,).

## Mới trong 1.40
- Màn ghi âm: thêm nút Xóa để xoá hết chữ trong ô nhập rồi nghe lại từ đầu.
- Gửi nhanh không còn bắt buộc bật Trợ năng thường trực (app ngân hàng không chạy khi Trợ năng đang bật). Ba cách: (1) bật "nhấn Enter để gửi" trong app chat, nút Gửi sẽ gửi phím Enter; (2) bật dịch vụ như trước; (3) cấp quyền một lần qua ADB `adb shell pm grant com.vikey.keyboard android.permission.WRITE_SECURE_SETTINGS`, khi đó VietKey chỉ bật Trợ năng đúng lúc bấm Gửi rồi tắt ngay (có công tắc trong Cài đặt > Nhận diện giọng nói; dịch vụ tự tắt sau vài giây nếu bị bỏ dở).
- Cài đặt mới "Tự sửa lỗi gõ nhầm": công tắc tiếng Việt (trả lại chữ gốc khi gõ nhầm ra chữ không phải tiếng Việt) và công tắc English (sửa danh sách lỗi chính tả phổ biến như teh thành the, dont thành don't).

## Mới trong 1.39
- Sửa lỗi build: dấu ngoặc kép chưa thoát trong phần hướng dẫn giọng nói (MainActivity.kt).
- Sửa lỗi quên dấu / sai dấu: gõ dấu (hoặc đổi dấu) cho từ đã chốt bằng dấu cách, hoặc từ vừa xoá lùi tới, không còn phải xoá cả từ gõ lại. Ví dụ "chao" + f = "chào", "chào" + j = "chạo", "duoc" + w = "dươc".

## Mới trong 1.38
- Giọng nói: tự thêm dấu câu theo ngữ cảnh câu nói. Dấu phẩy trước từ nối (nhưng, tuy nhiên, vì vậy...), dấu chấm hoặc chấm hỏi cuối câu, tự viết hoa sau dấu chấm. Tắt/bật được trong cài đặt.
- Giọng nói: hiểu lệnh đọc dấu câu như "chấm", "phẩy", "chấm hỏi", "chấm than", "hai chấm", "xuống dòng", "mở/đóng ngoặc".
- Nút Gửi trên màn ghi âm gửi được trong app chat như Zalo, Messenger: bấm thẳng nút gửi của app qua dịch vụ Trợ năng "VietKey gửi nhanh" (bật một lần trong cài đặt, chỉ tìm nút Gửi rồi bấm, không đọc nội dung màn hình). Chưa bật thì gửi phím Enter như trước.
- Nút Gửi giữ lại chữ đang nhận dở khi dịch vụ giọng nói chậm trả kết quả.

## Mới trong 1.37
- Vuốt trái từ bất kỳ đâu trên phím (phím chữ, dấu cách, shift...) để xoá chữ: mỗi đoạn vuốt xoá thêm một từ.
- Vuốt xuống từ bất kỳ đâu trên phím để hạ bàn phím. Bật/tắt riêng trong Cài đặt > Giao diện bàn phím.
- Ghi âm giọng nói: thêm nút Gửi nhanh, chèn chữ vừa nói rồi gửi luôn.
- Tìm kiếm Google trên bàn phím chuyển vào mục Tiện ích bổ sung trong cài đặt.
- Tự động đưa ghi chú thay đổi vào bản phát hành trên GitHub mỗi lần build APK.

## Mới trong 1.36
- Ghi âm giọng nói: thêm nút tạm dừng (giữa màn hình) để dừng theo ý mình, chữ đã nhận vẫn giữ nguyên trong ô nhập. Chạm nút lần nữa (hoặc biểu tượng micro trên thanh công cụ) để nói tiếp.
- Thêm dấu X góc phải màn ghi âm để tắt hẳn khi không nói tiếp nữa.
- Hết một lượt nói hoặc im lặng không còn tự thoát: màn ghi âm chuyển sang tạm dừng, chờ bạn nói tiếp hoặc bấm X.

## Mới trong 1.35
- Sửa lỗi build: khôi phục KeyboardView.kt bị cắt mất ở bản 1.34 (giữ nguyên các thay đổi của 1.34).

## Mới trong 1.34
- Ô tìm kiếm có dấu nháy nhấp nháy, cho biết vị trí sẽ nhập tiếp (kể cả khi ô còn trống).
- Sửa lỗi chọn "Google" vẫn mở Chrome: nay tìm thẳng bằng app Google, không có app mới chuyển sang trình duyệt.

## Mới trong 1.33
- Nút Google: hàng gợi ý tìm kiếm của Google hiện ngay dưới ô nhập, gõ đến đâu gợi ý đến đó, chạm gợi ý là tìm luôn.
- Chọn công cụ tìm: chạm chip bên trái ô nhập để đổi giữa app Google, Chrome, YouTube, Google Maps (lưu lại lựa chọn). Máy chưa cài app thì mở bằng trình duyệt.

## Mới trong 1.32
- Nút Google: có ô nhập từ khoá ngay trên dải phía trên bàn phím, bên cạnh nút Tìm (gõ tiếng Việt có dấu như bình thường, Enter cũng tìm). Ô trống thì dùng phần bôi đen hoặc văn bản trong ô nhập như trước.
- Icon Google to bằng các icon khác.
- Cập nhật: bỏ hộp thoại xác nhận; bấm Kiểm tra cập nhật khi có bản mới sẽ tải ngay, phần ghi chú thay đổi hiện ngay dưới nút cập nhật.

## Mới trong 1.31
- Bỏ Gemini API (không dùng được). Nút trên thanh công cụ nay là Google (chữ G): gõ từ khoá hoặc bôi đen, bấm Tìm Google để mở kết quả Google Search, không cần khoá API.
- Khi có nội dung dán nhanh, các icon trên thanh công cụ tạm ẩn để nhường chỗ cho chip dán nhanh.

## Mới trong 1.30
- Gemini: báo rõ lý do khi hết hạn mức (429) kèm tên model; nếu đang bật Google Search thì tự thử lại không dùng Search.
- Build mặc định verCode = 30.

## Mới trong 1.29
- Bấm "Kiểm tra cập nhật" khi có bản mới sẽ hiện hộp thoại tóm tắt thay đổi (lấy từ phần mô tả / Release notes của bản phát hành trên GitHub; nếu có nhiều bản mới hơn thì gộp tối đa 5 bản), bấm Cập nhật để tải và cài.
- Khi phát hành trên GitHub Releases, hãy ghi tóm tắt thay đổi vào ô mô tả của release (mỗi dòng một ý, bắt đầu bằng "- ").
- Build mặc định verCode = 29.

## Mới trong 1.28
- Nút Gemini (ngôi sao 3D) trên thanh công cụ: gõ câu hỏi hoặc bôi đen văn bản, bấm Hỏi, Gemini trả lời ngay trên dải phía trên bàn phím (có thể bật Google Search để có thông tin mới). Chạm kết quả để thay câu hỏi bằng câu trả lời, giữ để chèn thêm.
- Cần khoá API Gemini miễn phí (aistudio.google.com/apikey), nhập ở Cài đặt > Gemini cùng tên model. Khoá không nằm trong file sao lưu.
- Build mặc định verCode = 28.

## Mới trong 1.27
- Cài đặt > "Kiểu giao diện phím" chỉ còn: Cổ điển / iOS 28, Độ trong suốt nền phím, Độ bo góc, Viền bóng. Đã bỏ toàn bộ chỉnh màu phím, màu chức năng, màu chữ, màu nền (màu cũ đã lưu không còn tác dụng).
- Bảng emoji đầy đủ ~1.900 emoji, thêm nhóm thứ 8 "CỜ" với cờ tất cả quốc gia và vùng lãnh thổ, cờ Anh / Scotland / Wales, cờ cầu vồng... Dữ liệu ở assets/dict/emoji_all.txt (mỗi dòng một nhóm).
- Bỏ toàn bộ gói emoji (Blobmoji, OpenMoji, Noto) và tuỳ chọn chọn gói; chỉ dùng emoji của máy nên app nhẹ hơn nhiều. Emoji máy không vẽ được sẽ tự ẩn.
- Tìm emoji bằng tiếng Việt hỗ trợ cờ: gõ "việt nam", "nhật bản", "vn"...
- Build mặc định verCode = 27.

## Mới trong 1.26 (gồm 1.25)
- Cài đặt > "Kiểu giao diện phím": chọn Cổ điển / iOS 28 (nền xám nhạt, mọi phím trắng, bo góc lớn, ít bóng như hình mẫu).
- Tuỳ chỉnh thêm: màu phím chữ cái, màu phím chức năng, màu chữ (ô màu hoặc mã #RRGGBB), độ bo góc phím 0–20 dp, bật/tắt viền bóng phím. Màu nền vẫn chỉnh ở mục "Màu nền bàn phím".
- Build mặc định verCode = 26.

## Mới trong 1.24
- Hiệu ứng phóng to / thu lại cho phím nổi, chỉnh tốc độ trong Cài đặt > Giao diện.
- Build mặc định verCode = 24.

## Mới trong 1.23
- Font Inter, sửa lỗi gõ trên trình duyệt và tự trả lại từ tiếng Anh luôn bật, bỏ công tắc trong Cài đặt.
- Build mặc định verCode = 23.

## Mới trong 1.22
- Telex tự trả lại từ tiếng Anh khi bấm dấu cách / dấu câu / enter (từ không phải âm tiết tiếng Việt).
- Build mặc định verCode = 22.

## Mới trong 1.21
- Cài đặt có mục riêng "Tiện ích bổ sung" cho tính trả góp.
- Biểu tượng trả góp 3D đồng bộ kích thước với các biểu tượng khác.
- Build mặc định verCode = 21.

## Mới trong 1.20
- Tính trả góp nhanh (nút % trên thanh công cụ): dư nợ giảm dần hoặc trả đều, chèn kết quả vào tin nhắn.
- Sao lưu / khôi phục dữ liệu bàn phím ra file zip, lưu trên máy hoặc Google Drive.
- Build mặc định verCode = 20.

## Mới trong 1.19
- Làm lại bố cục bàn phím tách đôi: hai khối đều, phím to hơn, tắt phím lặp theo mặc định.
- Build mặc định verCode = 19.

## Mới trong 1.18
- Giữ phím chữ ra ký tự phụ (q..p ra 1..0, a ra @ ...).
- Vuốt trái phím xoá để xoá cả từ (vuốt dài xoá nhiều từ), có nút Hoàn tác.
- Tìm emoji bằng tiếng Việt: bảng emoji > nút 🔍 (từ khoá ở assets/dict/emoji_vi.txt).
- Chế độ một tay sát trái / phải: menu bánh răng hoặc Cài đặt.
- Build mặc định verCode = 18.

## Mới trong 1.17
- Gợi ý theo ngữ cảnh: dựa trên 1-2 từ đứng trước, gợi ý được từ đơn hoặc cụm từ nối tiếp.
- Kho câu mẫu ở assets/dict (có thể tự thêm câu, mỗi dòng một câu).
- Tự học từ cách bạn viết, chỉ lưu trên máy; không học ở ô mật khẩu, email, địa chỉ web, tab ẩn danh. Có công tắc và nút xoá.
- Build mặc định verCode = 17.

## Mới trong 1.16
- Sửa lỗi không gõ được tiếng Việt trên Chrome, trình duyệt khác và web app: bật Telex/VNI ở ô địa chỉ web; các ô này gõ trực tiếp (không gạch chân).
- Build mặc định verCode = 16.

## Mới trong 1.15
- Chọn nguồn chuyển giọng nói thành chữ: mặc định của máy, Google ngoại tuyến, hoặc dịch vụ khác đã cài.
- Tải gói Google ngoại tuyến (Việt / English) ngay trong Cài đặt (Android 13+).
- Dịch: chọn chiều Tự động / → Tiếng Việt / Việt →; chiều → Việt dịch được tin vừa sao chép khi ô nhập trống.
- Thêm tiếng Lào, Khmer, Mã Lai, Filipino, Myanmar.
- Build mặc định verCode = 15.

## Mới trong 1.14
- Bàn phím tách đôi như iPad: khi xoay ngang, hoặc khi dùng điện thoại gập ở màn hình lớn (mở ra), bàn phím chia hai nửa sát hai cạnh để gõ bằng hai ngón cái. Shift, 123, #+=, globe, emoji nằm nửa trái; xoá, enter nằm nửa phải; phím cách tách làm hai.
- Lặp lại phím ở xa: mỗi nửa hiện thêm phím mờ sát giữa của nửa kia (trái thêm y h n, phải thêm t g b) và gõ ra đúng ký tự đó. Tương tự cho hàng số và ký hiệu.
- Cài đặt mới "Bàn phím tách đôi": Tắt / Tự động / Luôn bật, công tắc lặp phím, thanh độ rộng mỗi nửa. Chạm vào khoảng trống giữa hai nửa không gõ gì. Bảng emoji và ghi tạm vẫn rộng toàn màn hình.
- Build mặc định verCode = 14.

## Mới trong 1.13
- Đổi tên app thành "VietKey by HuyArs".
- Build mặc định verCode = 13.

## Mới trong 1.12
- Telex: gõ w ở cuối từ tự đặt đúng chữ ư / ơ / ă (guiwr -> gửi, muaw -> mưa, muoiwf -> mười).
- Build mặc định verCode = 12.

## Mới trong 1.11
- Thay âm gõ phím: 3 kiểu Mềm / Giòn / Trầm (file WAV trong assets/sounds, mô phỏng iPhone, không phải file của Apple).
- Bỏ nút gói emoji trên thanh công cụ; giữ phím emoji ở hàng dưới để chọn gói.
- Thêm tên tác giả dưới logo trong Cài đặt.
- Build mặc định verCode = 11.

## Mới trong 1.10
- Nút dán nhanh: khi vừa sao chép văn bản hoặc ảnh (kể cả ảnh chụp màn hình được tự lưu), nội dung đó hiện đúng 1 lần trên thanh công cụ (cạnh các nút, trước bánh răng). Chạm để dán ngay, chạm × để bỏ qua. Bàn phím ẩn đi hoặc đổi ô nhập thì nút biến mất; nội dung vẫn nằm trong bảng ghi tạm. Không hiện ở ô mật khẩu. Có công tắc trong Cài đặt.
- Âm gõ phím kiểu iPhone (tổng hợp bằng code, không cần file âm thanh): 3 loại như iOS (phím thường, xoá, phím chức năng). Có thanh chỉnh âm lượng 0-100% trong Cài đặt, thả thanh trượt để nghe thử.
- Nâng bàn phím lên cao cho người ngón cái ngắn: thanh trượt "Nâng bàn phím lên" trong Cài đặt, hoặc chỉnh nhanh ngay trên bàn phím bằng nút ▲ ▼ trong menu bánh răng. Không áp dụng khi xoay ngang.
- Build mặc định verCode = 10.

## Mới trong 1.9
- Bong bóng phóng to phím vẽ lại giống iPhone: thân bo tròn, cổ thu hẹp bằng đúng phím, mép nối mềm, bóng đổ nhiều lớp; phím ngoài rìa (q, p...) lệch bong bóng vào trong như iOS.
- Ô địa chỉ web / email: luôn hiện hàng ". ," cạnh dấu cách. Giữ phím "." để chọn đuôi .com .org .vn .info (trượt ngang chọn, thả tay để chèn). Ô email: phím "," đổi thành "@".
- Telex: w một lần ra ư, bấm w lần nữa ra w (trước đây ra "uw"). Thêm tuỳ chọn "Telex mới: đặt dấu kiểu mới (hoà, thuý)"; tắt thì đặt dấu kiểu cũ (hòa, thúy).
- Chạm hai lần dấu cách thành ". " ổn định hơn: không còn phụ thuộc vào việc đọc lại văn bản của ứng dụng và không còn đổi nhầm khi gõ nhanh. Có công tắc trong Cài đặt; không áp dụng ở ô mật khẩu, email, web, số.
- Menu cập nhật: ẩn ô "Kho GitHub" và "Token" (vẫn dùng kho mặc định loveuhp/VietKey).

## Mới trong 1.8
- Biểu tượng thanh công cụ vẽ lại đa sắc, nổi khối 3D, cùng một khung 24dp (Icons3D.kt).
- Micro: màn hình ghi âm có sóng âm cuộn theo âm lượng thật, quầng sáng, nút micro đỏ với vòng sóng lan toả, xem trước chữ đang nhận diện. Chạm vùng này để dừng.
- Dịch trực tiếp Việt <-> English, 中文, 日本語, 한국어, Français, Deutsch, Español, Русский, ไทย, Indonesia, Português, Italiano, العربية, हिन्दी.
  Chạm nút dịch, gõ hoặc bôi đen văn bản: tiếng Việt dịch sang ngoại ngữ đã chọn, ngôn ngữ khác dịch sang tiếng Việt. Chạm kết quả để thay, giữ để chèn thêm. Dùng Google Translate (cần mạng, văn bản được gửi đi); không chạy ở ô mật khẩu/email/URL.
- Emoji 17.0 (mặt méo, đám mây ẩu đả, cá voi sát thủ, sinh vật lông lá, trombone, lở đất, rương kho báu, diễn viên ba lê) tự hiện nếu máy vẽ được. Gói emoji thứ 4 "Android 17": cần file assets/fonts/emoji_android17.ttf (chạy tools/fetch_android17_emoji.sh). Noto 3D của Android 17 chưa phát hành dạng font; máy Android 17/Pixel 11 tự hiện Noto 3D ở gói "Hệ thống".
- Cài đè: kiểm tra APK trước khi cài (đúng app, không hạ cấp, cùng chữ ký) và báo rõ nguyên nhân; có nút lưu APK + gỡ bản cũ khi khác chữ ký. Màn Cài đặt hiện mã chữ ký.

### Để cài đè luôn được
1. Mọi bản build phải dùng đúng app/vikey.keystore này (SHA-256 bắt đầu 92DC23A9). Đừng tạo lại khoá; hãy sao lưu file.
2. verCode mỗi bản phải lớn hơn bản đã cài (-PverCode=N). Mặc định bản này là 8.
3. Nếu máy đang cài bản ký bằng khoá khác (các bản trước 1.7), gỡ một lần rồi cài; sau đó cài đè bình thường.

## Mới trong 1.7
- Bật/tắt "Gợi ý từ" thì dải gợi ý tự ẩn/hiện theo (menu bánh răng và Cài đặt).
- Sửa cập nhật OTA: kho mặc định là loveuhp/VietKey; chọn bản build cao nhất; báo lỗi rõ ràng.
- Khoá ký cố định (app/vikey.keystore, cùng khoá ci/vietkey.keystore) để cài đè OTA không bị Android từ chối.
- Bảng ghi tạm: ảnh chụp màn hình hiện thumbnail lớn; bỏ giới hạn 40 mục tự xoá.
- Tuỳ chọn màu nền bàn phím (ô màu hoặc mã #RRGGBB) và độ trong suốt nền.
- Nút micro trên thanh công cụ: nhận diện giọng nói bằng Google (tiếng Việt / English theo ngôn ngữ bàn phím). Cần quyền micro.
- 3 gói emoji: Hệ thống / Blobmoji / OpenMoji. Chọn bằng cách giữ phím emoji ở hàng dưới hoặc trong Cài đặt.
  (OpenMoji: CC BY-SA 4.0, Blobmoji: Apache 2.0).
