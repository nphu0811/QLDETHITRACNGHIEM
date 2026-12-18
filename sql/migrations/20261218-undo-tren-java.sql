-- Chạy bằng sqlcmd -b trên cùng kết nối. Java chỉ gọi thêm, sửa và xóa.
-- Mỗi dòng kết quả gồm các cột cũ rồi đến các cột mới, theo thứ tự của model Java.
-- Khóa sắp xếp cố định giúp đối chiếu một lần ghi nhiều dòng trước khi JDBC commit.
USE THITRACNGHIEM;
SET XACT_ABORT ON;
BEGIN TRANSACTION;
GO

CREATE OR ALTER PROCEDURE dbo.SP_GhiBoDe
    @ThaoTac char(1), @CauHoi int = NULL, @MaMH nvarchar(5) = NULL, @TrinhDo char(1) = NULL,
    @NoiDung nvarchar(200) = NULL, @A nvarchar(200) = NULL, @B nvarchar(200) = NULL,
    @C nvarchar(200) = NULL, @D nvarchar(200) = NULL, @DapAn char(1) = NULL,
    @DanhSach dbo.DongCauHoiChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    IF @ThaoTac IS NULL OR @ThaoTac NOT IN ('I', 'U', 'D')
        THROW 51100, N'Thao tác không hợp lệ.', 1;
    DECLARE @MaGV sysname = USER_NAME();
    IF NOT EXISTS (SELECT 1 FROM dbo.GIAOVIEN WHERE MAGV = @MaGV)
        THROW 51105, N'Không xác định được giáo viên đăng nhập.', 1;

    DECLARE @Dong dbo.DongCauHoiChoGhi;
    BEGIN TRY
        BEGIN TRANSACTION;
        EXEC dbo.SP_KhoaGhiQuanLy;

        IF EXISTS (SELECT 1 FROM @DanhSach)
            INSERT @Dong SELECT STT, CAUHOI, MAMH, TRINHDO, NOIDUNG, A, B, C, D, DAP_AN, @MaGV FROM @DanhSach;
        ELSE
            INSERT @Dong VALUES (1, @CauHoi, @MaMH, @TrinhDo, @NoiDung, @A, @B, @C, @D, @DapAn, @MaGV);

        IF @ThaoTac IN ('I', 'U') AND EXISTS (
            SELECT 1 FROM @Dong
            WHERE TRINHDO IS NULL OR TRINHDO NOT IN ('A', 'B', 'C')
               OR DAP_AN IS NULL OR DAP_AN NOT IN ('A', 'B', 'C', 'D')
               OR NULLIF(TRIM(NOIDUNG), N'') IS NULL OR DATALENGTH(NOIDUNG) > 400
               OR NULLIF(TRIM(A), N'') IS NULL OR NULLIF(TRIM(B), N'') IS NULL
               OR NULLIF(TRIM(C), N'') IS NULL OR NULLIF(TRIM(D), N'') IS NULL OR MAMH IS NULL
        )
            THROW 51107, N'Chọn môn học, trình độ, đáp án và nhập đủ nội dung câu hỏi.', 1;

        -- Chỉ cấp mã cho câu mới. Khi thêm lại câu đã xóa, giữ mã cũ.
        IF @ThaoTac = 'I' AND EXISTS (SELECT 1 FROM @Dong WHERE CAUHOI IS NULL)
        BEGIN
            DECLARE @SoCuoi int = (SELECT COALESCE(MAX(CAUHOI), 0) FROM dbo.BODE WITH (UPDLOCK, HOLDLOCK));
            WITH DanhSo AS (SELECT STT, ROW_NUMBER() OVER (ORDER BY STT) AS SoThuTu FROM @Dong WHERE CAUHOI IS NULL)
            UPDATE d SET CAUHOI = @SoCuoi + s.SoThuTu FROM @Dong d JOIN DanhSo s ON s.STT = d.STT;
        END;

        DECLARE @SoDong int = (SELECT COUNT(*) FROM @Dong);
        SELECT t.* INTO #DongCu
        FROM dbo.BODE t WITH (UPDLOCK, HOLDLOCK)
        JOIN @Dong d ON d.CAUHOI = t.CAUHOI;

        IF @ThaoTac = 'I'
            INSERT dbo.BODE (CAUHOI, MAMH, TRINHDO, NOIDUNG, A, B, C, D, DAP_AN, MAGV)
            SELECT CAUHOI, MAMH, TRINHDO, NOIDUNG, A, B, C, D, DAP_AN, MAGV FROM @Dong;
        ELSE IF @ThaoTac = 'U'
        BEGIN
            UPDATE bd SET MAMH = d.MAMH, TRINHDO = d.TRINHDO, NOIDUNG = d.NOIDUNG,
                A = d.A, B = d.B, C = d.C, D = d.D, DAP_AN = d.DAP_AN, MAGV = d.MAGV
            FROM dbo.BODE bd JOIN @Dong d ON d.CAUHOI = bd.CAUHOI
            WHERE bd.MAGV = @MaGV OR bd.MAGV IS NULL;
            IF @@ROWCOUNT <> @SoDong THROW 51106, N'Có câu hỏi đã bị xóa hoặc thuộc giáo viên khác.', 1;
        END
        ELSE
        BEGIN
            DELETE bd FROM dbo.BODE bd JOIN @Dong d ON d.CAUHOI = bd.CAUHOI
            WHERE bd.MAGV = @MaGV OR bd.MAGV IS NULL;
            IF @@ROWCOUNT <> @SoDong THROW 51106, N'Có câu hỏi đã bị xóa hoặc thuộc giáo viên khác.', 1;
        END;

        SELECT cu.CAUHOI, cu.MAMH, cu.TRINHDO, cu.NOIDUNG, cu.A, cu.B, cu.C, cu.D, cu.DAP_AN, cu.MAGV,
               moi.CAUHOI, moi.MAMH, moi.TRINHDO, moi.NOIDUNG, moi.A, moi.B, moi.C, moi.D, moi.DAP_AN, moi.MAGV
        FROM @Dong d
        LEFT JOIN #DongCu cu ON d.CAUHOI = cu.CAUHOI
        LEFT JOIN dbo.BODE moi ON d.CAUHOI = moi.CAUHOI
        ORDER BY d.CAUHOI;
        COMMIT;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK;
        THROW;
    END CATCH;
END;
GO

-- Đồng bộ SP quản lý với bảng trạng thái một dòng/bài.
CREATE OR ALTER PROCEDURE [dbo].[SP_GhiCaThiQuanLy]
    @ThaoTac char(1), @MaLop nvarchar(15) = NULL, @MaMH nvarchar(5) = NULL, @Lan smallint = NULL,
    @TrinhDo char(1) = NULL, @NgayThi date = NULL, @SoCau smallint = NULL, @ThoiGian smallint = NULL,
    @DanhSach dbo.DongCaThiChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    IF @ThaoTac IS NULL OR @ThaoTac NOT IN ('I', 'U', 'D')
        THROW 51100, N'Thao tác không hợp lệ.', 1;
    DECLARE @MaGV sysname = USER_NAME();
    DECLARE @HomNay date = CONVERT(date, DATEADD(hour, 7, SYSUTCDATETIME()));
    IF NOT EXISTS (SELECT 1 FROM dbo.GIAOVIEN WHERE MAGV = @MaGV)
        THROW 51105, N'Không xác định được giáo viên đăng nhập.', 1;
    DECLARE @Dong dbo.DongCaThiChoGhi;
    BEGIN TRY
        BEGIN TRANSACTION;
        EXEC dbo.SP_KhoaGhiQuanLy;
        IF EXISTS (SELECT 1 FROM @DanhSach)
            INSERT @Dong
            SELECT MALOP, MAMH, LAN, TRINHDO, CONVERT(date, NGAYTHI), SOCAUTHI, THOIGIAN, @MaGV FROM @DanhSach;
        ELSE
            INSERT @Dong VALUES (@MaLop, @MaMH, @Lan, @TrinhDo, @NgayThi, @SoCau, @ThoiGian, @MaGV);
        IF @ThaoTac IN ('I', 'U')
        BEGIN
            IF EXISTS (
                SELECT 1 FROM @Dong
                WHERE NGAYTHI IS NULL OR NGAYTHI <= @HomNay OR TRINHDO IS NULL OR TRINHDO NOT IN ('A', 'B', 'C')
                   OR SOCAUTHI IS NULL OR SOCAUTHI NOT BETWEEN 10 AND 100
                   OR THOIGIAN IS NULL OR THOIGIAN NOT BETWEEN 15 AND 60
            )
                THROW 51109, N'Ngày thi, trình độ, số câu hoặc thời gian thi không hợp lệ.', 1;
            -- Kiểm tra số lượng câu hỏi theo tập hợp (LEFT JOIN + GROUP BY HAVING), không dùng CURSOR
            IF EXISTS (
                SELECT 1
                FROM (
                    SELECT MAMH, TRINHDO, MAX(SOCAUTHI) AS SoCau,
                           CASE WHEN TRINHDO = 'C' THEN MAX(SOCAUTHI) ELSE ROUND(MAX(SOCAUTHI) * 0.7, 0) END AS CanCungMuc
                    FROM @Dong
                    GROUP BY MAMH, TRINHDO
                ) yc
                LEFT JOIN dbo.BODE b
                    ON b.MAMH = yc.MAMH
                   AND b.DAP_AN IN ('A', 'B', 'C', 'D')
                   AND b.NOIDUNG IS NOT NULL AND b.A IS NOT NULL AND b.B IS NOT NULL AND b.C IS NOT NULL AND b.D IS NOT NULL
                GROUP BY yc.MAMH, yc.TRINHDO, yc.SoCau, yc.CanCungMuc
                HAVING COUNT(CASE WHEN b.TRINHDO = yc.TRINHDO THEN 1 END) < yc.CanCungMuc
                        OR COUNT(CASE WHEN (yc.TRINHDO = 'A' AND b.TRINHDO = 'B')
                            OR (yc.TRINHDO = 'B' AND b.TRINHDO = 'C') THEN 1 END) < yc.SoCau - yc.CanCungMuc
            )
                THROW 51110, N'Bộ đề chưa đủ câu hỏi theo trình độ đã chọn.', 1;
        END;
        DECLARE @SoDong int = (SELECT COUNT(*) FROM @Dong);
        SELECT t.* INTO #DongCu
        FROM dbo.GIAOVIEN_DANGKY t WITH (UPDLOCK, HOLDLOCK)
        JOIN @Dong d ON d.MALOP = t.MALOP AND d.MAMH = t.MAMH AND d.LAN = t.LAN;
        IF EXISTS (
            SELECT 1 FROM @Dong d
            JOIN dbo.SINHVIEN sv WITH (HOLDLOCK) ON sv.MALOP = d.MALOP
            WHERE EXISTS (SELECT 1 FROM dbo.BANGDIEM bd WITH (HOLDLOCK)
                          WHERE bd.MASV = sv.MASV AND bd.MAMH = d.MAMH AND bd.LAN = d.LAN)
               OR EXISTS (SELECT 1 FROM dbo.TRANGTHAITHI tt WITH (HOLDLOCK)
                          WHERE tt.MASV = sv.MASV AND tt.MAMH = d.MAMH AND tt.LAN = d.LAN)
        )
            THROW 51108, N'Có ca thi đã có bài làm hoặc điểm thi.', 1;
        IF @ThaoTac = 'I'
            INSERT dbo.GIAOVIEN_DANGKY (MAGV, MALOP, MAMH, LAN, TRINHDO, NGAYTHI, SOCAUTHI, THOIGIAN)
            SELECT MAGV, MALOP, MAMH, LAN, TRINHDO, NGAYTHI, SOCAUTHI, THOIGIAN FROM @Dong;
        ELSE IF @ThaoTac = 'U'
        BEGIN
            UPDATE dk SET MAGV = d.MAGV, TRINHDO = d.TRINHDO, NGAYTHI = d.NGAYTHI,
                SOCAUTHI = d.SOCAUTHI, THOIGIAN = d.THOIGIAN
            FROM dbo.GIAOVIEN_DANGKY dk
            JOIN @Dong d ON d.MALOP = dk.MALOP AND d.MAMH = dk.MAMH AND d.LAN = dk.LAN
            WHERE (dk.MAGV = @MaGV OR dk.MAGV IS NULL) AND (dk.NGAYTHI IS NULL OR dk.NGAYTHI >= DATEADD(day, 1, @HomNay));
            IF @@ROWCOUNT <> @SoDong
                THROW 51108, N'Chỉ sửa được ca chưa tới ngày thi do mình đăng ký hoặc chưa có người phụ trách.', 1;
        END
        ELSE
        BEGIN
            DELETE dk FROM dbo.GIAOVIEN_DANGKY dk
            JOIN @Dong d ON d.MALOP = dk.MALOP AND d.MAMH = dk.MAMH AND d.LAN = dk.LAN
            WHERE (dk.MAGV = @MaGV OR dk.MAGV IS NULL) AND (dk.NGAYTHI IS NULL OR dk.NGAYTHI >= DATEADD(day, 1, @HomNay));
            IF @@ROWCOUNT <> @SoDong
                THROW 51108, N'Chỉ xóa được ca chưa tới ngày thi do mình đăng ký hoặc chưa có người phụ trách.', 1;
        END;
        SELECT cu.MAGV, cu.MALOP, cu.MAMH, cu.TRINHDO, CONVERT(date, cu.NGAYTHI), cu.LAN, cu.SOCAUTHI, cu.THOIGIAN,
               moi.MAGV, moi.MALOP, moi.MAMH, moi.TRINHDO, CONVERT(date, moi.NGAYTHI), moi.LAN, moi.SOCAUTHI, moi.THOIGIAN
        FROM @Dong d
        LEFT JOIN #DongCu cu ON d.MALOP = cu.MALOP AND d.MAMH = cu.MAMH AND d.LAN = cu.LAN
        LEFT JOIN dbo.GIAOVIEN_DANGKY moi ON d.MALOP = moi.MALOP AND d.MAMH = moi.MAMH AND d.LAN = moi.LAN
        ORDER BY d.MALOP, d.MAMH, d.LAN;
        COMMIT;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK;
        THROW;
    END CATCH;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_GhiGiaoVien
    @ThaoTac char(1), @MaGV nvarchar(8) = NULL, @Ho nvarchar(50) = NULL,
    @Ten nvarchar(10) = NULL, @SoDT nchar(15) = NULL, @DiaChi nvarchar(50) = NULL,
    @DanhSach dbo.DongGiaoVienChoGhi READONLY
WITH EXECUTE AS OWNER
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    IF @ThaoTac IS NULL OR @ThaoTac NOT IN ('I', 'U', 'D')
        THROW 51100, N'Thao tác không hợp lệ.', 1;

    DECLARE @Dong dbo.DongGiaoVienChoGhi;
    BEGIN TRY
        BEGIN TRANSACTION;
        EXEC dbo.SP_KhoaGhiQuanLy;

        IF EXISTS (SELECT 1 FROM @DanhSach)
            INSERT @Dong SELECT * FROM @DanhSach;
        ELSE
            INSERT @Dong VALUES (@MaGV, @Ho, @Ten, @SoDT, @DiaChi);

        DECLARE @SoDong int = (SELECT COUNT(*) FROM @Dong);
        SELECT t.* INTO #DongCu
        FROM dbo.GIAOVIEN t WITH (UPDLOCK, HOLDLOCK)
        JOIN @Dong d ON d.MAGV = t.MAGV;

        IF @ThaoTac = 'I'
            INSERT dbo.GIAOVIEN (MAGV, HO, TEN, SODTLL, DIACHI)
            SELECT MAGV, HO, TEN, SODTLL, DIACHI FROM @Dong;
        ELSE IF @ThaoTac = 'U'
        BEGIN
            UPDATE gv SET HO = d.HO, TEN = d.TEN, SODTLL = d.SODTLL, DIACHI = d.DIACHI
            FROM dbo.GIAOVIEN gv JOIN @Dong d ON d.MAGV = gv.MAGV;
            IF @@ROWCOUNT <> @SoDong THROW 51103, N'Có giáo viên không còn tồn tại.', 1;
        END
        ELSE
        BEGIN
            IF EXISTS (SELECT 1 FROM @Dong WHERE DATABASE_PRINCIPAL_ID(RTRIM(MAGV)) IS NOT NULL)
                THROW 51104, N'Có giáo viên đã có tài khoản.', 1;
            DELETE gv FROM dbo.GIAOVIEN gv JOIN @Dong d ON d.MAGV = gv.MAGV
            WHERE NOT EXISTS (SELECT 1 FROM dbo.GIAOVIEN_DANGKY dk WHERE dk.MAGV = gv.MAGV);
            IF @@ROWCOUNT <> @SoDong
                THROW 51103, N'Có giáo viên không còn tồn tại hoặc đã đăng ký ca thi.', 1;
        END;

        SELECT cu.MAGV, cu.HO, cu.TEN, cu.SODTLL, cu.DIACHI,
               moi.MAGV, moi.HO, moi.TEN, moi.SODTLL, moi.DIACHI
        FROM @Dong d
        LEFT JOIN #DongCu cu ON d.MAGV = cu.MAGV
        LEFT JOIN dbo.GIAOVIEN moi ON d.MAGV = moi.MAGV
        ORDER BY d.MAGV;
        COMMIT;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK;
        THROW;
    END CATCH;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_GhiLop
    @ThaoTac char(1), @MaLop nvarchar(15) = NULL, @TenLop nvarchar(50) = NULL,
    @DanhSach dbo.DongLopChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    IF @ThaoTac IS NULL OR @ThaoTac NOT IN ('I', 'U', 'D')
        THROW 51100, N'Thao tác không hợp lệ.', 1;

    DECLARE @Dong dbo.DongLopChoGhi;
    BEGIN TRY
        BEGIN TRANSACTION;
        EXEC dbo.SP_KhoaGhiQuanLy;

        IF EXISTS (SELECT 1 FROM @DanhSach)
            INSERT @Dong SELECT * FROM @DanhSach;
        ELSE
            INSERT @Dong VALUES (@MaLop, @TenLop);

        DECLARE @SoDong int = (SELECT COUNT(*) FROM @Dong);
        SELECT t.* INTO #DongCu
        FROM dbo.LOP t WITH (UPDLOCK, HOLDLOCK)
        JOIN @Dong d ON d.MALOP = t.MALOP;

        IF @ThaoTac = 'I'
            INSERT dbo.LOP (MALOP, TENLOP) SELECT MALOP, TENLOP FROM @Dong;
        ELSE IF @ThaoTac = 'U'
        BEGIN
            UPDATE lop SET TENLOP = d.TENLOP
            FROM dbo.LOP lop JOIN @Dong d ON d.MALOP = lop.MALOP;
            IF @@ROWCOUNT <> @SoDong THROW 51101, N'Có lớp không còn tồn tại.', 1;
        END
        ELSE
        BEGIN
            DELETE lop FROM dbo.LOP lop JOIN @Dong d ON d.MALOP = lop.MALOP;
            IF @@ROWCOUNT <> @SoDong THROW 51101, N'Có lớp không còn tồn tại.', 1;
        END;

        SELECT cu.MALOP, cu.TENLOP,
               moi.MALOP, moi.TENLOP
        FROM @Dong d
        LEFT JOIN #DongCu cu ON d.MALOP = cu.MALOP
        LEFT JOIN dbo.LOP moi ON d.MALOP = moi.MALOP
        ORDER BY d.MALOP;
        COMMIT;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK;
        THROW;
    END CATCH;
END;
GO

-- Đồng bộ SP quản lý với bảng trạng thái một dòng/bài.
CREATE OR ALTER PROCEDURE dbo.SP_GhiSinhVien
    @ThaoTac char(1), @MaSV nvarchar(8) = NULL, @MaLop nvarchar(15) = NULL,
    @Ho nvarchar(50) = NULL, @Ten nvarchar(10) = NULL,
    @NgaySinh date = NULL, @DiaChi nvarchar(100) = NULL,
    @DanhSach dbo.DongSinhVienChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    IF @ThaoTac IS NULL OR @ThaoTac NOT IN ('I', 'U', 'D')
        THROW 51100, N'Thao tác không hợp lệ.', 1;

    DECLARE @Dong dbo.DongSinhVienChoGhi;
    BEGIN TRY
        BEGIN TRANSACTION;
        EXEC dbo.SP_KhoaGhiQuanLy;

        IF EXISTS (SELECT 1 FROM @DanhSach)
        BEGIN
            INSERT @Dong SELECT * FROM @DanhSach;
            SELECT @MaLop = MIN(MALOP) FROM @Dong;
            IF @MaLop IS NULL OR EXISTS (SELECT 1 FROM @Dong WHERE MALOP IS NULL OR MALOP <> @MaLop)
                THROW 51123, N'Mỗi đợt ghi sinh viên phải thuộc cùng một lớp.', 1;
        END
        ELSE
            INSERT @Dong VALUES (@MaSV, @Ho, @Ten, @NgaySinh, @DiaChi, @MaLop);

        IF @ThaoTac = 'D'
        BEGIN
            DECLARE @Khoa int, @TenKhoa nvarchar(255), @MaCanKhoa nvarchar(8);
            DECLARE sinhVienCanKhoa CURSOR LOCAL FAST_FORWARD FOR SELECT MASV FROM @Dong ORDER BY MASV;
            OPEN sinhVienCanKhoa;
            FETCH NEXT FROM sinhVienCanKhoa INTO @MaCanKhoa;
            WHILE @@FETCH_STATUS = 0
            BEGIN
                SET @TenKhoa = N'BaiThi:' + RTRIM(@MaCanKhoa);
                EXEC @Khoa = sys.sp_getapplock @Resource = @TenKhoa,
                    @LockMode = 'Exclusive', @LockOwner = 'Transaction', @LockTimeout = 10000;
                IF @Khoa < 0 THROW 51113, N'Bài thi đang được xử lý. Vui lòng thử lại.', 1;
                FETCH NEXT FROM sinhVienCanKhoa INTO @MaCanKhoa;
            END;
            CLOSE sinhVienCanKhoa;
            DEALLOCATE sinhVienCanKhoa;
        END;

        DECLARE @SoDong int = (SELECT COUNT(*) FROM @Dong);
        SELECT t.* INTO #DongCu
        FROM dbo.SINHVIEN t WITH (UPDLOCK, HOLDLOCK)
        JOIN @Dong d ON d.MASV = t.MASV;

        IF @ThaoTac = 'I'
            INSERT dbo.SINHVIEN (MASV, HO, TEN, NGAYSINH, DIACHI, MALOP)
            SELECT MASV, HO, TEN, NGAYSINH, DIACHI, MALOP FROM @Dong;
        ELSE IF @ThaoTac = 'U'
        BEGIN
            UPDATE sv SET HO = d.HO, TEN = d.TEN, NGAYSINH = d.NGAYSINH, DIACHI = d.DIACHI
            FROM dbo.SINHVIEN sv JOIN @Dong d ON d.MASV = sv.MASV AND d.MALOP = sv.MALOP;
            IF @@ROWCOUNT <> @SoDong THROW 51102, N'Có sinh viên không còn trong lớp đang chọn.', 1;
        END
        ELSE
        BEGIN
            DELETE sv FROM dbo.SINHVIEN sv JOIN @Dong d ON d.MASV = sv.MASV AND d.MALOP = sv.MALOP
            WHERE NOT EXISTS (SELECT 1 FROM dbo.TRANGTHAITHI tt WHERE tt.MASV = sv.MASV);
            IF @@ROWCOUNT <> @SoDong
                THROW 51102, N'Có sinh viên không còn trong lớp hoặc đang có bài thi.', 1;
        END;

        SELECT cu.MASV, cu.HO, cu.TEN, cu.NGAYSINH, cu.DIACHI, cu.MALOP,
               moi.MASV, moi.HO, moi.TEN, moi.NGAYSINH, moi.DIACHI, moi.MALOP
        FROM @Dong d
        LEFT JOIN #DongCu cu ON d.MASV = cu.MASV
        LEFT JOIN dbo.SINHVIEN moi ON d.MASV = moi.MASV
        ORDER BY d.MASV;
        COMMIT;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK;
        THROW;
    END CATCH;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_HieuChinhMonHoc
    @MaMH nvarchar(4000) = NULL, @TenMH nvarchar(4000) = NULL, @TenCu nvarchar(4000) = NULL,
    @DanhSach dbo.DongMonHocChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    DECLARE @Dong dbo.DongMonHocChoGhi;
    IF EXISTS (SELECT 1 FROM @DanhSach)
        INSERT @Dong SELECT MAMH, TRIM(TENMH), TENCU FROM @DanhSach;
    ELSE
    BEGIN
        SET @TenMH = TRIM(@TenMH);
        IF @TenMH IS NULL OR DATALENGTH(@TenMH) NOT BETWEEN 2 AND 100
            THROW 51011, N'Tên môn học phải có từ 1 đến 50 ký tự.', 1;
        IF @MaMH IS NULL OR DATALENGTH(RTRIM(@MaMH)) > 10 OR DATALENGTH(@TenCu) > 100
            THROW 51012, N'Môn học đã thay đổi hoặc không còn tồn tại. Hãy tải lại danh sách.', 1;
        INSERT @Dong VALUES (RTRIM(@MaMH), @TenMH, @TenCu);
    END;
    IF EXISTS (SELECT 1 FROM @Dong WHERE TENMH IS NULL OR TENMH = N'')
        THROW 51011, N'Tên môn học phải có từ 1 đến 50 ký tự.', 1;

    BEGIN TRY
        BEGIN TRANSACTION;
        EXEC dbo.SP_KhoaGhiQuanLy;
        DECLARE @SoDong int = (SELECT COUNT(*) FROM @Dong);
        SELECT t.* INTO #DongCu
        FROM dbo.MONHOC t WITH (UPDLOCK, HOLDLOCK)
        JOIN @Dong d ON d.MAMH = t.MAMH;

        UPDATE mh SET TENMH = d.TENMH
        FROM dbo.MONHOC mh JOIN @Dong d ON d.MAMH = mh.MAMH
        WHERE EXISTS (
            SELECT CONVERT(varbinary(8000), mh.TENMH) INTERSECT SELECT CONVERT(varbinary(8000), d.TENCU)
        );
        IF @@ROWCOUNT <> @SoDong
            THROW 51012, N'Có môn học đã thay đổi hoặc không còn tồn tại. Hãy tải lại danh sách.', 1;

        SELECT cu.MAMH, cu.TENMH,
               moi.MAMH, moi.TENMH
        FROM @Dong d
        LEFT JOIN #DongCu cu ON d.MAMH = cu.MAMH
        LEFT JOIN dbo.MONHOC moi ON d.MAMH = moi.MAMH
        ORDER BY d.MAMH;
        COMMIT;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK;
        THROW;
    END CATCH;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_ThemMonHoc
    @MaMH nvarchar(4000) = NULL, @TenMH nvarchar(4000) = NULL,
    @DanhSach dbo.DongMonHocChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    DECLARE @Dong dbo.DongMonHocChoGhi;
    IF EXISTS (SELECT 1 FROM @DanhSach)
        INSERT @Dong (MAMH, TENMH) SELECT TRIM(MAMH), TRIM(TENMH) FROM @DanhSach;
    ELSE
    BEGIN
        SET @MaMH = TRIM(@MaMH);
        SET @TenMH = TRIM(@TenMH);
        IF @MaMH IS NULL OR DATALENGTH(@MaMH) NOT BETWEEN 2 AND 10
            THROW 51010, N'Mã môn học phải có từ 1 đến 5 ký tự.', 1;
        IF @TenMH IS NULL OR DATALENGTH(@TenMH) NOT BETWEEN 2 AND 100
            THROW 51011, N'Tên môn học phải có từ 1 đến 50 ký tự.', 1;
        INSERT @Dong (MAMH, TENMH) VALUES (@MaMH, @TenMH);
    END;
    IF EXISTS (SELECT 1 FROM @Dong WHERE MAMH = N'')
        THROW 51010, N'Mã môn học phải có từ 1 đến 5 ký tự.', 1;
    IF EXISTS (SELECT 1 FROM @Dong WHERE TENMH IS NULL OR TENMH = N'')
        THROW 51011, N'Tên môn học phải có từ 1 đến 50 ký tự.', 1;

    BEGIN TRY
        BEGIN TRANSACTION;
        EXEC dbo.SP_KhoaGhiQuanLy;
        SELECT t.* INTO #DongCu
        FROM dbo.MONHOC t WITH (UPDLOCK, HOLDLOCK)
        JOIN @Dong d ON d.MAMH = t.MAMH;
        INSERT dbo.MONHOC (MAMH, TENMH) SELECT MAMH, TENMH FROM @Dong;

        SELECT cu.MAMH, cu.TENMH,
               moi.MAMH, moi.TENMH
        FROM @Dong d
        LEFT JOIN #DongCu cu ON d.MAMH = cu.MAMH
        LEFT JOIN dbo.MONHOC moi ON d.MAMH = moi.MAMH
        ORDER BY d.MAMH;
        COMMIT;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK;
        THROW;
    END CATCH;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_XoaMonHoc
    @MaMH nvarchar(4000) = NULL, @TenCu nvarchar(4000) = NULL,
    @DanhSach dbo.DongMonHocChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    DECLARE @Dong dbo.DongMonHocChoGhi;
    IF EXISTS (SELECT 1 FROM @DanhSach)
        INSERT @Dong SELECT * FROM @DanhSach;
    ELSE
        INSERT @Dong (MAMH, TENCU) VALUES (@MaMH, @TenCu);

    BEGIN TRY
        BEGIN TRANSACTION;
        EXEC dbo.SP_KhoaGhiQuanLy;
        SELECT t.* INTO #DongCu
        FROM dbo.MONHOC t WITH (UPDLOCK, HOLDLOCK)
        JOIN @Dong d ON d.MAMH = t.MAMH;
        DELETE mh FROM dbo.MONHOC mh JOIN @Dong d ON mh.MAMH = d.MAMH
        WHERE EXISTS (
            SELECT CONVERT(varbinary(8000), mh.TENMH) INTERSECT SELECT CONVERT(varbinary(8000), d.TENCU)
        );
        IF @@ROWCOUNT <> (SELECT COUNT(*) FROM @Dong)
            THROW 51012, N'Môn học đã thay đổi hoặc không còn tồn tại. Hãy tải lại danh sách.', 1;

        SELECT cu.MAMH, cu.TENMH,
               moi.MAMH, moi.TENMH
        FROM @Dong d
        LEFT JOIN #DongCu cu ON d.MAMH = cu.MAMH
        LEFT JOIN dbo.MONHOC moi ON d.MAMH = moi.MAMH
        ORDER BY d.MAMH;
        COMMIT;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK;
        IF ERROR_NUMBER() = 547
        BEGIN
            IF EXISTS (SELECT 1 FROM dbo.BODE WHERE MAMH IN (SELECT MAMH FROM @Dong))
                THROW 51013, N'Không thể xóa môn học vì bộ đề còn câu hỏi của môn này.', 1;
            IF EXISTS (SELECT 1 FROM dbo.GIAOVIEN_DANGKY WHERE MAMH IN (SELECT MAMH FROM @Dong))
                THROW 51014, N'Không thể xóa môn học vì vẫn còn ca thi đã đăng ký.', 1;
            IF EXISTS (SELECT 1 FROM dbo.BANGDIEM WHERE MAMH IN (SELECT MAMH FROM @Dong))
                THROW 51015, N'Không thể xóa môn học vì đã có điểm thi.', 1;
            IF EXISTS (SELECT 1 FROM dbo.TRANGTHAITHI WHERE MAMH IN (SELECT MAMH FROM @Dong))
                THROW 51016, N'Không thể xóa môn học vì vẫn còn bài thi đang làm.', 1;
        END;
        THROW;
    END CATCH;
END;
GO

DROP PROCEDURE IF EXISTS dbo.SP_PhucHoiMonHoc;
DROP PROCEDURE IF EXISTS dbo.SP_TaoBuocUndo;
DROP PROCEDURE IF EXISTS dbo.SP_KiemTraBuocUndo;
DROP PROCEDURE IF EXISTS dbo.SP_DocLanPhucHoiQuanLy;
DROP TABLE IF EXISTS dbo.LichSuQuanLy;
IF CERT_ID('TTN_Undo') IS NOT NULL DROP CERTIFICATE TTN_Undo;
COMMIT;
GO
