# Thi trắc nghiệm

Ứng dụng Java Swing, JDK 21, Maven và SQL Server. Điểm vào chương trình là `dangNhapdangKy.DangNhap`; có thể mở project bằng NetBeans và chọn Run Project.

## Tìm và đọc mã xử lý

Trong các form Java, phần viết tay được xếp theo thứ tự: **khởi tạo → xử lý nút bấm/chọn dòng → các bước xử lý dữ liệu → mã giao diện NetBeans**. Có thể tìm `btnGhiActionPerformed`, `btnNopBaiActionPerformed` hoặc các nhãn nhóm trong file để đến đúng chức năng. Phần `initComponents()` và khai báo thành phần ở cuối file vẫn đi cùng `.form` để chỉnh bố cục trong NetBeans.

| Muốn đọc chức năng | Bắt đầu ở đâu |
|---|---|
| Thêm/sửa/xóa/phục hồi môn học | `quanly/NhapMonHoc.java`: các event handler gọi thẳng `QuanLyDAO.themMonHoc`, `hieuChinhMonHoc`, `xoaMonHoc`, `phucHoiMonHoc` |
| Các dòng đang thêm/sửa nhưng chưa ghi SQL | `quanly/ChinhSuaBang.java`: `xuLyNutThem`, `xuLyNutHieuChinh`, `layCacDongCanGhi`, `phucHoiThayDoiChuaGhi` |
| SP và tham số của từng bảng quản lý | `connectionSQLServer/QuanLyDAO.java`: gom theo môn học, lớp, sinh viên, giáo viên, bộ đề và ca thi |
| Chọn ca thi và điền bộ lọc | `thi/ChonCaThi.java`: `taiDanhSachCaThiTheoBoLoc`, `hienThiCaThiDangChonLenBoLoc` |
| Lưu đáp án, vị trí câu, thời gian và nộp bài | `thi/LamBaiThi.java`: `luuDapAnDuocChon`, `luuViTriCauDangXem`, `dongBoThoiGianVoiSQL`, `nopBaiVaMoKetQua` |
| SP mở/lưu/nộp/xem bài | `connectionSQLServer/ThiDAO.java`: tên hàm ghi đầy đủ chức năng |
| In bảng điểm | `baocao/BangDiemMonHoc.java`: nút In gọi lần lượt tìm ngày thi, tạo tham số, tạo bản in và mở cửa sổ xem |
| Thông tin đăng nhập và mở kết nối | `session/PhienGiaoVien.java`, `session/PhienSinhVien.java`, `connectionSQLServer/KetNoiSQL.java` |

`ChinhSuaBang` chỉ giữ thay đổi trên giao diện. Form kiểm tra, xác nhận rồi gọi DAO; chỉ khi DAO thành công mới xóa trạng thái chờ và tải lại danh sách. Phục hồi khi đang nhập sẽ hoàn tác thay đổi chưa ghi.

Ở chế độ xem, mỗi lần ghi hoặc xóa thành công tạo một bước trong `session/LichSuUndo` của `PhienGiaoVien`. Môn học, lớp, giáo viên, bộ đề và ca thi có các ngăn xếp riêng. Sinh viên có một ngăn xếp cho mỗi lớp. Chuyển màn hình vẫn giữ lịch sử. Đăng xuất, đóng ứng dụng hoặc phục hồi database thành công sẽ xóa lịch sử của phiên hiện tại.

Mỗi lần chốt một dòng trong chế độ Thêm hoặc Hiệu chỉnh, `ChinhSuaBang` lưu một bước tạm. Khi Ghi thành công, Java lưu cả đợt vào một `ThaoTacUndo<T>` rồi xóa lịch sử tạm. Nếu ghi thất bại, bảng chờ vẫn giữ nguyên.

Mỗi nhóm Môn học, Lớp, Sinh viên, Giáo viên, Bộ đề và Ca thi có ba thủ tục riêng. Nút Ghi gọi `SP_Them...` hoặc `SP_HieuChinh...` theo chế độ của form. Nút Xóa gọi `SP_Xoa...`. Java giữ danh sách gốc và danh sách đã sửa. Riêng `SP_ThemBoDe` trả mã câu hỏi theo thứ tự nhập.

Khi Phục hồi, Java đổi thêm thành xóa, xóa thành thêm hoặc đổi chỗ hai danh sách khi hiệu chỉnh. DAO gọi lại chính SP tương ứng. Mỗi SP chạy trong một giao dịch. Trước khi sửa hoặc xóa, SQL đối chiếu những dòng gốc với dữ liệu hiện tại. Nếu có xung đột, cả đợt bị hủy và bước đó vẫn ở đầu ngăn xếp.

Cả 18 thủ tục gọi `SP_KhoaGhiQuanLy` để lấy khóa độc quyền dùng chung `GhiDanhMucQuanLy`. Giao dịch khác cùng xin khóa sẽ đợi tối đa 10 giây. SQL nhả khóa khi giao dịch hoàn tất hoặc bị hủy.

Các lớp dữ liệu như `LopHoc`, `SinhVien`, `GiaoVien`, `CaThiQuanLy` và `DiemMonHoc` có trường mang tên nghiệp vụ. Với Java `record`, đọc trường bằng `caThi.maLop()` hoặc `caThi.lanThi()`. `tuDongBang` và `thanhDongBang` là chỗ đổi giữa đối tượng và các cột của `JTable`. Thời gian trong `BaiThi` có hậu tố `Millis`; `CaThi.getThoiLuongPhut()` trả thời lượng theo phút, chỉ số câu Java bắt đầu từ 0.

Kiểm tra biên dịch, các cặp `.form`, khởi tạo đủ 18 màn hình, trạng thái chỉnh sửa Swing và tham số DAO bằng JDBC giả, không kết nối hoặc thay đổi database/SP:

```powershell
powershell -File tools/verify_readability.ps1
```

## Database và thứ tự chạy SQL

- **Database đã có schema tách bảng:** sao lưu rồi chạy `sql/migrations/20261204-tiep-tuc-bai-thi-qua-ngay.sql` trên database cần nâng cấp. File không có `USE` cố định, có thể chạy lại.
- **Schema cũ chưa có `THOIGIANDATHI_MS`:** chạy `sql/migrations/20261204-dong-bo-bai-thi.sql` trước, rồi chạy bản `20261204-tiep-tuc-bai-thi-qua-ngay.sql`. Bản đầu là bước chuyển đổi lịch sử; không chạy lại riêng sau bản qua ngày vì nó khôi phục quy tắc cũ.
- **Dọn SP cũ:** sau các bước nâng cấp trên, chạy `sql/migrations/20261209-xoa-sp-tai-khoan-giao-vien-cu.sql` để xóa `SP_LayTaiKhoanGiaoVien` không còn được gọi. Ứng dụng dùng `SP_LayTatCaGiaoVienTaiKhoan`; bản SQL cài mới cũng đã bỏ SP cũ.
- **Cài mới:** chạy `sql/THITRACNGHIEM-full.sql` bằng tài khoản quản trị SQL Server. Đây là bản xuất schema, dữ liệu và SP đang chạy sau nâng cấp; script dừng nếu database đã tồn tại.
- Bản `THITRACNGHIEM-full.sql` chỉ giữ ở máy local, được loại khỏi Git vì chứa hash mật khẩu và khóa riêng certificate. Repository có các migration; khi clone sang máy khác cần bản database ban đầu hoặc bản xuất được chuyển riêng.
- Các migration trước `20261204` là lịch sử, không chạy lại sau bản mới. Không dùng fixture hoặc seed kiểm thử trên database ứng dụng.
- Chức năng phục hồi trên một server mới còn cần helper và quyền ở `master`/`msdb` trong `sql/migrations/20261110-sao-luu-phuc-hoi.sql`.

DB local đã được nâng cấp ngày 04/12/2026. Bản sao trước lần đổi cách tính thời gian: `C:\SQLBackup\THITRACNGHIEM-before-elapsed-20261204-093349.bak`. Source trước lần này ở `.codex-backups/thoi-gian-da-thi-20261204-093349`. Bản sao trước lần đồng bộ bốn vấn đề vẫn được giữ tại `C:\SQLBackup\THITRACNGHIEM-before-20261204-002139.bak`.

Ngày 09/12/2026 đã xóa SP cũ nêu trên khỏi DB local; database còn 51 SP, gồm cả các SP hỗ trợ Database Diagrams. Các SP ứng dụng đang gọi được giữ nguyên.

## Bốn thay đổi đã đồng bộ

1. Đổi mật khẩu gửi **login của session và mật khẩu mới** vào `SP_DoiMatKhauQuanLy`. SP kiểm tra login trùng `ORIGINAL_LOGIN()`, gọi `sys.sp_password @loginame=..., @new=...` và được ký lại bằng certificate hiện có. Thành công thì đăng nhập lại.
2. `TRANGTHAITHI` có một dòng/bài; `CT_TRANGTHAITHI` giữ thứ tự, mã câu và lựa chọn. Chỉ lưu tổng thời gian đã thi `THOIGIANDATHI_MS`, bỏ `PHIEN` và `CAPNHATCUOI`. Java cộng thời gian đang làm vào tổng đã đọc từ DB, gửi tổng đó khi lưu đáp án và mỗi 2 giây kể cả khi đang đọc câu. SQL kiểm tra tổng không giảm và không vượt thời lượng. Mở lại **kể cả qua ngày** giữ nguyên đề, lựa chọn, câu đang xem; thời gian còn lại = thời lượng ca − tổng đã lưu. Khoảng ứng dụng đóng không được cộng vào bài. Chỉ bài bắt đầu mới phải đúng ngày thi; bài dở không bị kiểm tra lại ngày.
3. Chọn dòng ca thi điền môn/ngày/lần, hỗ trợ cả chuột và bàn phím. Cờ đồng bộ ngăn các sự kiện điền ô tải lại bảng; người dùng tự đổi bộ lọc vẫn truy vấn SQL. Môn được đối chiếu bằng mã, chỉ số dòng được đổi sang model sau sắp xếp.
4. `CHITIETBAITHI` chỉ giữ `MASV, MAMH, LAN, THUTU, CAUHOI, CAUTRALOI`; thông tin chung và thời điểm nộp nằm trong `BANGDIEM`. SP đọc nối `BODE`/`MONHOC`. Form xem lại có STT, mã câu, nội dung, A/B/C/D, đã chọn, đáp án đúng; chỉ đọc, xuống dòng và cuộn ngang.

Nộp bài ghi điểm, lưu chi tiết và xóa **cả hai bảng đang thi** trong một transaction. Lỗi ghi thì giữ bài dở. Nộp lặp trả kết quả đã có. Bài chỉ nộp khi sinh viên chủ động nộp hoặc dùng hết thời lượng; mở lại một bài đã dùng hết thời lượng cũng nộp ngay. Không có quy tắc tự nộp do qua ngày.

Các câu đã được sử dụng được bảo vệ bằng trigger/FK, vì chi tiết chỉ giữ mã câu. Muốn thay nội dung hoặc đáp án thì tạo câu mới. Đề A lấy 70% A và 30% **B**; đề B lấy B/C, đề C toàn C. Ca thi phải được tạo trước ít nhất một ngày, đồng bộ ở Java và SQL.

Mất điện đột ngột khôi phục đến tổng thời gian được DB ghi gần nhất; có thể lệch một nhịp lưu khoảng 2 giây khi kết nối bình thường. Đóng hoặc Trở về bình thường lưu tổng lần cuối. Form ngừng nhận đáp án khi chờ kết nối quá lâu, rồi cho mở lại từ dữ liệu đã xác nhận. Cách đơn giản này dùng một cửa sổ làm bài cho mỗi sinh viên; không còn mã phiên để khóa cửa sổ cũ. Thời gian đang làm do Java đo bằng `System.nanoTime()`, không lấy chênh lệch ngày/giờ hệ thống. Không trừ thêm một khoảng cố định khi mở lại.

## Biên dịch và kiểm tra

```powershell
mvn package
python tools/check_ui_forms.py
powershell -File tools/verify.ps1
```

Nếu Maven chưa có trong PATH, dùng Maven đi kèm NetBeans (`C:\Program Files\Apache NetBeans\java\maven\bin\mvn.cmd`). Script kiểm thử dùng quyền Windows quản trị SQL local, tạo bản sao `THITRACNGHIEM_VERIFY`, chạy fixture/SQL/JDBC/Swing và xóa DB kiểm thử trong `finally`. Script từ chối ghi đè DB kiểm thử đã tồn tại. `mvn package` chỉ biên dịch; kiểm thử tích hợp được chạy riêng bởi `tools/verify.ps1`.

Có thể đổi đích kết nối bằng `-Dthitracnghiem.server=localhost:1433` và `-Dthitracnghiem.database=THITRACNGHIEM_VERIFY`. Cấu hình này dùng chung cho đăng nhập, quản lý, thi và báo cáo. Mặc định vẫn là SQL local/database ứng dụng.

Ảnh và log kiểm tra nằm trong `target/verify-bon-van-de` và `target/verify-sql.log`. Các script kiểm tra/generator giao diện cũ đã được chuyển vào bản sao source; không dùng chúng với schema mới.

Xuất lại snapshot sau thay đổi DB bằng `python tools/export_database.py`. Công cụ cần file `sql/THITRACNGHIEM-full.sql` local làm mẫu; chỉ đọc DB, giữ phần bootstrap login/certificate của bản SQL hiện có và xuất lại các bảng, dữ liệu, constraint, trigger và SP. Khi thêm login hoặc sửa cơ chế certificate phải cập nhật cả phần bootstrap đó.


## Cập nhật ngày 18/12/2026

Trên máy chủ đã có ba role `GiaoVien`, các SP sao lưu và chứng thư quản lý tài khoản, chạy lần lượt các file dưới đây bằng tài khoản quản trị với `sqlcmd -b -f 65001`. Sao lưu trước khi nâng cấp. Dừng các bản ứng dụng cũ trong lúc chuyển phiên bản.

1. `sql/migrations/20261218-tai-khoan-sao-luu.sql` bổ sung user còn thiếu theo SID, đồng bộ tạo và xóa user trong ba database và ký lại SP. Danh sách backup hiển thị mã và họ tên hiện tại của giáo viên nếu còn ánh xạ, nếu không thì dùng login gốc trong `msdb`.
2. `sql/migrations/20261218-undo-tren-java.sql` cập nhật tám SP thêm, sửa, xóa và bỏ bảng lịch sử, SP phục hồi cùng chứng thư Undo cũ. Bản này thay thế `20261218-undo-theo-phien.sql`. Chạy xong bước này trước khi chuyển sang bản tách SP.
3. `sql/migrations/20261218-v2-tach-thu-tuc.sql` thay năm SP ghi chung bằng các SP thêm, hiệu chỉnh và xóa riêng. Nếu đã cài hai bản trên thì chỉ cần chạy file thứ ba. Chạy hết file và kết thúc giao dịch nâng cấp trước khi thử các SP mới.

Khi cài từ bản xuất cũ hoặc phục hồi file backup trước nâng cấp, chạy lại các migration trên sau khi đã cài các thành phần trong `master` và `msdb`. Phục hồi riêng `THITRACNGHIEM` không phục hồi các login cấp máy chủ. Kiểm tra SID của các tài khoản đã tạo hoặc xóa kể từ lúc sao lưu.
