-- Chạy toàn bộ bằng sqlcmd -b. Mỗi SP xử lý một danh sách trong một giao dịch.
-- Hiệu chỉnh nhận dữ liệu gốc và dữ liệu mới. Xóa nhận nguyên các dòng đã chọn.
-- EXCEPT so sánh cả NULL, varbinary phân biệt chữ hoa, dấu và khoảng trắng cuối.
-- UPDLOCK, HOLDLOCK giữ dữ liệu gốc đến khi giao dịch kết thúc.
USE THITRACNGHIEM;
SET XACT_ABORT ON;
BEGIN TRANSACTION;

-- Dữ liệu cũ và mới dùng chung cấu trúc hai cột, không cần TENCU nữa.
IF EXISTS (SELECT 1 FROM sys.table_types t JOIN sys.columns c ON c.object_id = t.type_table_object_id
           WHERE t.user_type_id = TYPE_ID('dbo.DongMonHocChoGhi') AND c.name = 'TENCU')
BEGIN
    DROP PROCEDURE IF EXISTS dbo.SP_ThemMonHoc, dbo.SP_HieuChinhMonHoc, dbo.SP_XoaMonHoc;
    DROP TYPE dbo.DongMonHocChoGhi;
END;
IF TYPE_ID('dbo.DongMonHocChoGhi') IS NULL
    EXEC(N'CREATE TYPE dbo.DongMonHocChoGhi AS TABLE (MAMH nvarchar(5) PRIMARY KEY, TENMH nvarchar(50))');
GO

GRANT EXECUTE, REFERENCES ON TYPE::dbo.DongMonHocChoGhi TO GiaoVien;
GO

CREATE OR ALTER PROCEDURE dbo.SP_ThemMonHoc
    @DanhSach dbo.DongMonHocChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    DECLARE @SoDong int = (SELECT COUNT(*) FROM @DanhSach);
    IF @SoDong = 0 THROW 51100, N'Danh sách trống.', 1;

    IF EXISTS (SELECT 1 FROM @DanhSach WHERE NULLIF(TRIM(MAMH), N'') IS NULL OR NULLIF(TRIM(TENMH), N'') IS NULL)
        THROW 51011, N'Vui lòng nhập mã và tên môn học.', 1;

    BEGIN TRANSACTION;
    EXEC dbo.SP_KhoaGhiQuanLy;

    INSERT dbo.MONHOC (MAMH, TENMH)
    SELECT MAMH, TENMH FROM @DanhSach;

    COMMIT;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_HieuChinhMonHoc
    @DuLieuCu dbo.DongMonHocChoGhi READONLY,
    @DanhSach dbo.DongMonHocChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    DECLARE @SoDong int = (SELECT COUNT(*) FROM @DanhSach);
    IF @SoDong = 0 THROW 51100, N'Danh sách trống.', 1;

    IF @SoDong <> (SELECT COUNT(*) FROM @DuLieuCu)
        THROW 51122, N'Số dòng trước và sau khi sửa không khớp.', 1;

    IF EXISTS (SELECT 1 FROM @DanhSach WHERE NULLIF(TRIM(MAMH), N'') IS NULL OR NULLIF(TRIM(TENMH), N'') IS NULL)
        THROW 51011, N'Vui lòng nhập mã và tên môn học.', 1;

    BEGIN TRANSACTION;
    EXEC dbo.SP_KhoaGhiQuanLy;

    IF EXISTS (
        SELECT c.MAMH, CONVERT(varbinary(max), c.TENMH)
        FROM @DuLieuCu c
        EXCEPT
        SELECT t.MAMH, CONVERT(varbinary(max), t.TENMH)
        FROM dbo.MONHOC t WITH (UPDLOCK, HOLDLOCK)
        JOIN @DanhSach d ON t.MAMH = d.MAMH
    )
        THROW 51122, N'Dữ liệu đã thay đổi. Hãy tải lại danh sách.', 1;

    UPDATE t SET TENMH = d.TENMH
    FROM dbo.MONHOC t JOIN @DanhSach d ON t.MAMH = d.MAMH;
    IF @@ROWCOUNT <> @SoDong THROW 51122, N'Dữ liệu đã thay đổi. Hãy tải lại danh sách.', 1;

    COMMIT;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_XoaMonHoc
    @DanhSach dbo.DongMonHocChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    DECLARE @SoDong int = (SELECT COUNT(*) FROM @DanhSach);
    IF @SoDong = 0 THROW 51100, N'Danh sách trống.', 1;

    BEGIN TRANSACTION;
    EXEC dbo.SP_KhoaGhiQuanLy;

    IF EXISTS (
        SELECT c.MAMH, CONVERT(varbinary(max), c.TENMH)
        FROM @DanhSach c
        EXCEPT
        SELECT t.MAMH, CONVERT(varbinary(max), t.TENMH)
        FROM dbo.MONHOC t WITH (UPDLOCK, HOLDLOCK)
        JOIN @DanhSach d ON t.MAMH = d.MAMH
    )
        THROW 51122, N'Dữ liệu đã thay đổi. Hãy tải lại danh sách.', 1;

    DELETE t
    FROM dbo.MONHOC t JOIN @DanhSach d ON t.MAMH = d.MAMH;
    IF @@ROWCOUNT <> @SoDong THROW 51122, N'Dữ liệu đã thay đổi. Hãy tải lại danh sách.', 1;

    COMMIT;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_ThemLop
    @DanhSach dbo.DongLopChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    DECLARE @SoDong int = (SELECT COUNT(*) FROM @DanhSach);
    IF @SoDong = 0 THROW 51100, N'Danh sách trống.', 1;

    BEGIN TRANSACTION;
    EXEC dbo.SP_KhoaGhiQuanLy;

    INSERT dbo.LOP (MALOP, TENLOP)
    SELECT MALOP, TENLOP FROM @DanhSach;

    COMMIT;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_HieuChinhLop
    @DuLieuCu dbo.DongLopChoGhi READONLY,
    @DanhSach dbo.DongLopChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    DECLARE @SoDong int = (SELECT COUNT(*) FROM @DanhSach);
    IF @SoDong = 0 THROW 51100, N'Danh sách trống.', 1;

    IF @SoDong <> (SELECT COUNT(*) FROM @DuLieuCu)
        THROW 51122, N'Số dòng trước và sau khi sửa không khớp.', 1;

    BEGIN TRANSACTION;
    EXEC dbo.SP_KhoaGhiQuanLy;

    IF EXISTS (
        SELECT c.MALOP, CONVERT(varbinary(max), c.TENLOP)
        FROM @DuLieuCu c
        EXCEPT
        SELECT t.MALOP, CONVERT(varbinary(max), t.TENLOP)
        FROM dbo.LOP t WITH (UPDLOCK, HOLDLOCK)
        JOIN @DanhSach d ON t.MALOP = d.MALOP
    )
        THROW 51122, N'Dữ liệu đã thay đổi. Hãy tải lại danh sách.', 1;

    UPDATE t SET TENLOP = d.TENLOP
    FROM dbo.LOP t JOIN @DanhSach d ON t.MALOP = d.MALOP;
    IF @@ROWCOUNT <> @SoDong THROW 51122, N'Dữ liệu đã thay đổi. Hãy tải lại danh sách.', 1;

    COMMIT;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_XoaLop
    @DanhSach dbo.DongLopChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    DECLARE @SoDong int = (SELECT COUNT(*) FROM @DanhSach);
    IF @SoDong = 0 THROW 51100, N'Danh sách trống.', 1;

    BEGIN TRANSACTION;
    EXEC dbo.SP_KhoaGhiQuanLy;

    IF EXISTS (
        SELECT c.MALOP, CONVERT(varbinary(max), c.TENLOP)
        FROM @DanhSach c
        EXCEPT
        SELECT t.MALOP, CONVERT(varbinary(max), t.TENLOP)
        FROM dbo.LOP t WITH (UPDLOCK, HOLDLOCK)
        JOIN @DanhSach d ON t.MALOP = d.MALOP
    )
        THROW 51122, N'Dữ liệu đã thay đổi. Hãy tải lại danh sách.', 1;

    DELETE t
    FROM dbo.LOP t JOIN @DanhSach d ON t.MALOP = d.MALOP;
    IF @@ROWCOUNT <> @SoDong THROW 51122, N'Dữ liệu đã thay đổi. Hãy tải lại danh sách.', 1;

    COMMIT;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_ThemSinhVien
    @DanhSach dbo.DongSinhVienChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    DECLARE @SoDong int = (SELECT COUNT(*) FROM @DanhSach);
    IF @SoDong = 0 THROW 51100, N'Danh sách trống.', 1;

    IF EXISTS (SELECT 1 FROM @DanhSach WHERE MALOP IS NULL)
        OR (SELECT COUNT(DISTINCT MALOP) FROM @DanhSach) <> 1
        THROW 51123, N'Mỗi đợt ghi sinh viên phải thuộc cùng một lớp.', 1;

    BEGIN TRANSACTION;
    EXEC dbo.SP_KhoaGhiQuanLy;

    INSERT dbo.SINHVIEN (MASV, HO, TEN, NGAYSINH, DIACHI, MALOP)
    SELECT MASV, HO, TEN, NGAYSINH, DIACHI, MALOP FROM @DanhSach;

    COMMIT;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_HieuChinhSinhVien
    @DuLieuCu dbo.DongSinhVienChoGhi READONLY,
    @DanhSach dbo.DongSinhVienChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    DECLARE @SoDong int = (SELECT COUNT(*) FROM @DanhSach);
    IF @SoDong = 0 THROW 51100, N'Danh sách trống.', 1;

    IF @SoDong <> (SELECT COUNT(*) FROM @DuLieuCu)
        THROW 51122, N'Số dòng trước và sau khi sửa không khớp.', 1;

    IF EXISTS (SELECT 1 FROM @DanhSach WHERE MALOP IS NULL)
        OR (SELECT COUNT(DISTINCT MALOP) FROM @DanhSach) <> 1
        THROW 51123, N'Mỗi đợt ghi sinh viên phải thuộc cùng một lớp.', 1;

    BEGIN TRANSACTION;
    EXEC dbo.SP_KhoaGhiQuanLy;

    IF EXISTS (
        SELECT c.MASV, CONVERT(varbinary(max), c.HO), CONVERT(varbinary(max), c.TEN),
               c.NGAYSINH, CONVERT(varbinary(max), c.DIACHI), c.MALOP
        FROM @DuLieuCu c
        EXCEPT
        SELECT t.MASV, CONVERT(varbinary(max), t.HO), CONVERT(varbinary(max), t.TEN),
               t.NGAYSINH, CONVERT(varbinary(max), t.DIACHI), t.MALOP
        FROM dbo.SINHVIEN t WITH (UPDLOCK, HOLDLOCK)
        JOIN @DanhSach d ON t.MASV = d.MASV
    )
        THROW 51122, N'Dữ liệu đã thay đổi. Hãy tải lại danh sách.', 1;

    UPDATE t SET HO = d.HO, TEN = d.TEN, NGAYSINH = d.NGAYSINH, DIACHI = d.DIACHI
    FROM dbo.SINHVIEN t JOIN @DanhSach d ON t.MASV = d.MASV AND t.MALOP = d.MALOP;
    IF @@ROWCOUNT <> @SoDong THROW 51122, N'Có sinh viên khác lớp hoặc đang có bài thi.', 1;

    COMMIT;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_XoaSinhVien
    @DanhSach dbo.DongSinhVienChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    DECLARE @SoDong int = (SELECT COUNT(*) FROM @DanhSach);
    IF @SoDong = 0 THROW 51100, N'Danh sách trống.', 1;

    IF EXISTS (SELECT 1 FROM @DanhSach WHERE MALOP IS NULL)
        OR (SELECT COUNT(DISTINCT MALOP) FROM @DanhSach) <> 1
        THROW 51123, N'Mỗi đợt ghi sinh viên phải thuộc cùng một lớp.', 1;

    BEGIN TRANSACTION;
    EXEC dbo.SP_KhoaGhiQuanLy;

    DECLARE @Khoa int, @TenKhoa nvarchar(255), @MaCanKhoa nvarchar(8);
    DECLARE sinhVienCanKhoa CURSOR LOCAL FAST_FORWARD FOR SELECT MASV FROM @DanhSach ORDER BY MASV;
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

    IF EXISTS (
        SELECT c.MASV, CONVERT(varbinary(max), c.HO), CONVERT(varbinary(max), c.TEN),
               c.NGAYSINH, CONVERT(varbinary(max), c.DIACHI), c.MALOP
        FROM @DanhSach c
        EXCEPT
        SELECT t.MASV, CONVERT(varbinary(max), t.HO), CONVERT(varbinary(max), t.TEN),
               t.NGAYSINH, CONVERT(varbinary(max), t.DIACHI), t.MALOP
        FROM dbo.SINHVIEN t WITH (UPDLOCK, HOLDLOCK)
        JOIN @DanhSach d ON t.MASV = d.MASV
    )
        THROW 51122, N'Dữ liệu đã thay đổi. Hãy tải lại danh sách.', 1;

    DELETE t
    FROM dbo.SINHVIEN t JOIN @DanhSach d ON t.MASV = d.MASV AND t.MALOP = d.MALOP
    WHERE NOT EXISTS (SELECT 1 FROM dbo.TRANGTHAITHI tt WHERE tt.MASV = t.MASV);
    IF @@ROWCOUNT <> @SoDong THROW 51122, N'Có sinh viên khác lớp hoặc đang có bài thi.', 1;

    COMMIT;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_ThemGiaoVien
    @DanhSach dbo.DongGiaoVienChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    DECLARE @SoDong int = (SELECT COUNT(*) FROM @DanhSach);
    IF @SoDong = 0 THROW 51100, N'Danh sách trống.', 1;

    BEGIN TRANSACTION;
    EXEC dbo.SP_KhoaGhiQuanLy;

    INSERT dbo.GIAOVIEN (MAGV, HO, TEN, SODTLL, DIACHI)
    SELECT MAGV, HO, TEN, SODTLL, DIACHI FROM @DanhSach;

    COMMIT;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_HieuChinhGiaoVien
    @DuLieuCu dbo.DongGiaoVienChoGhi READONLY,
    @DanhSach dbo.DongGiaoVienChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    DECLARE @SoDong int = (SELECT COUNT(*) FROM @DanhSach);
    IF @SoDong = 0 THROW 51100, N'Danh sách trống.', 1;

    IF @SoDong <> (SELECT COUNT(*) FROM @DuLieuCu)
        THROW 51122, N'Số dòng trước và sau khi sửa không khớp.', 1;

    BEGIN TRANSACTION;
    EXEC dbo.SP_KhoaGhiQuanLy;

    IF EXISTS (
        SELECT c.MAGV, CONVERT(varbinary(max), c.HO), CONVERT(varbinary(max), c.TEN),
               c.SODTLL, CONVERT(varbinary(max), c.DIACHI)
        FROM @DuLieuCu c
        EXCEPT
        SELECT t.MAGV, CONVERT(varbinary(max), t.HO), CONVERT(varbinary(max), t.TEN),
               t.SODTLL, CONVERT(varbinary(max), t.DIACHI)
        FROM dbo.GIAOVIEN t WITH (UPDLOCK, HOLDLOCK)
        JOIN @DanhSach d ON t.MAGV = d.MAGV
    )
        THROW 51122, N'Dữ liệu đã thay đổi. Hãy tải lại danh sách.', 1;

    UPDATE t SET HO = d.HO, TEN = d.TEN, SODTLL = d.SODTLL, DIACHI = d.DIACHI
    FROM dbo.GIAOVIEN t JOIN @DanhSach d ON t.MAGV = d.MAGV;
    IF @@ROWCOUNT <> @SoDong THROW 51122, N'Có giáo viên đã đăng ký ca thi.', 1;

    COMMIT;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_XoaGiaoVien
    @DanhSach dbo.DongGiaoVienChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    DECLARE @SoDong int = (SELECT COUNT(*) FROM @DanhSach);
    IF @SoDong = 0 THROW 51100, N'Danh sách trống.', 1;

    BEGIN TRANSACTION;
    EXEC dbo.SP_KhoaGhiQuanLy;

    IF EXISTS (SELECT 1 FROM @DanhSach WHERE DATABASE_PRINCIPAL_ID(RTRIM(MAGV)) IS NOT NULL)
        THROW 51104, N'Có giáo viên đã có tài khoản.', 1;

    IF EXISTS (
        SELECT c.MAGV, CONVERT(varbinary(max), c.HO), CONVERT(varbinary(max), c.TEN),
               c.SODTLL, CONVERT(varbinary(max), c.DIACHI)
        FROM @DanhSach c
        EXCEPT
        SELECT t.MAGV, CONVERT(varbinary(max), t.HO), CONVERT(varbinary(max), t.TEN),
               t.SODTLL, CONVERT(varbinary(max), t.DIACHI)
        FROM dbo.GIAOVIEN t WITH (UPDLOCK, HOLDLOCK)
        JOIN @DanhSach d ON t.MAGV = d.MAGV
    )
        THROW 51122, N'Dữ liệu đã thay đổi. Hãy tải lại danh sách.', 1;

    DELETE t
    FROM dbo.GIAOVIEN t JOIN @DanhSach d ON t.MAGV = d.MAGV
    WHERE NOT EXISTS (SELECT 1 FROM dbo.GIAOVIEN_DANGKY dk WHERE dk.MAGV = t.MAGV);
    IF @@ROWCOUNT <> @SoDong THROW 51122, N'Có giáo viên đã đăng ký ca thi.', 1;

    COMMIT;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_ThemBoDe
    @DanhSach dbo.DongCauHoiChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    DECLARE @SoDong int = (SELECT COUNT(*) FROM @DanhSach);
    IF @SoDong = 0 THROW 51100, N'Danh sách trống.', 1;

    DECLARE @MaGV sysname = USER_NAME();
    IF NOT EXISTS (SELECT 1 FROM dbo.GIAOVIEN WHERE MAGV = @MaGV)
        THROW 51105, N'Không xác định được giáo viên đăng nhập.', 1;

    IF EXISTS (SELECT CAUHOI FROM @DanhSach WHERE CAUHOI IS NOT NULL GROUP BY CAUHOI HAVING COUNT(*) > 1)
        THROW 51107, N'Trùng mã câu hỏi.', 1;

    IF EXISTS (
        SELECT 1 FROM @DanhSach
        WHERE TRINHDO IS NULL OR TRINHDO NOT IN ('A', 'B', 'C')
           OR DAP_AN IS NULL OR DAP_AN NOT IN ('A', 'B', 'C', 'D')
           OR NULLIF(TRIM(NOIDUNG), N'') IS NULL OR DATALENGTH(NOIDUNG) > 400
           OR NULLIF(TRIM(A), N'') IS NULL OR NULLIF(TRIM(B), N'') IS NULL
           OR NULLIF(TRIM(C), N'') IS NULL OR NULLIF(TRIM(D), N'') IS NULL OR MAMH IS NULL
    )
        THROW 51107, N'Chọn môn học, trình độ, đáp án và nhập đủ nội dung câu hỏi.', 1;

    BEGIN TRANSACTION;
    EXEC dbo.SP_KhoaGhiQuanLy;

    -- Câu mới chưa có mã. Khi thêm lại một câu đã xóa, giữ nguyên mã của câu đó.
    DECLARE @SoCuoi int = (SELECT COALESCE(MAX(CAUHOI), 0) FROM dbo.BODE WITH (UPDLOCK, HOLDLOCK));
    DECLARE @MaCau TABLE (STT int PRIMARY KEY, CAUHOI int UNIQUE);
    INSERT @MaCau (STT, CAUHOI)
    SELECT STT, COALESCE(CAUHOI, @SoCuoi + ROW_NUMBER() OVER (ORDER BY STT)) FROM @DanhSach;

    INSERT dbo.BODE (CAUHOI, MAMH, TRINHDO, NOIDUNG, A, B, C, D, DAP_AN, MAGV)
    SELECT m.CAUHOI, d.MAMH, d.TRINHDO, d.NOIDUNG, d.A, d.B, d.C, d.D, d.DAP_AN, @MaGV
    FROM @DanhSach d JOIN @MaCau m ON m.STT = d.STT;

    COMMIT;

    SELECT CAUHOI FROM @MaCau ORDER BY STT;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_HieuChinhBoDe
    @DuLieuCu dbo.DongCauHoiChoGhi READONLY,
    @DanhSach dbo.DongCauHoiChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    DECLARE @SoDong int = (SELECT COUNT(*) FROM @DanhSach);
    IF @SoDong = 0 THROW 51100, N'Danh sách trống.', 1;

    IF @SoDong <> (SELECT COUNT(*) FROM @DuLieuCu)
        THROW 51122, N'Số dòng trước và sau khi sửa không khớp.', 1;

    DECLARE @MaGV sysname = USER_NAME();
    IF NOT EXISTS (SELECT 1 FROM dbo.GIAOVIEN WHERE MAGV = @MaGV)
        THROW 51105, N'Không xác định được giáo viên đăng nhập.', 1;

    IF EXISTS (SELECT CAUHOI FROM @DanhSach WHERE CAUHOI IS NOT NULL GROUP BY CAUHOI HAVING COUNT(*) > 1)
        THROW 51107, N'Trùng mã câu hỏi.', 1;

    IF EXISTS (
        SELECT 1 FROM @DanhSach
        WHERE TRINHDO IS NULL OR TRINHDO NOT IN ('A', 'B', 'C')
           OR DAP_AN IS NULL OR DAP_AN NOT IN ('A', 'B', 'C', 'D')
           OR NULLIF(TRIM(NOIDUNG), N'') IS NULL OR DATALENGTH(NOIDUNG) > 400
           OR NULLIF(TRIM(A), N'') IS NULL OR NULLIF(TRIM(B), N'') IS NULL
           OR NULLIF(TRIM(C), N'') IS NULL OR NULLIF(TRIM(D), N'') IS NULL OR MAMH IS NULL
    )
        THROW 51107, N'Chọn môn học, trình độ, đáp án và nhập đủ nội dung câu hỏi.', 1;

    BEGIN TRANSACTION;
    EXEC dbo.SP_KhoaGhiQuanLy;

    IF EXISTS (
        SELECT c.CAUHOI, c.MAMH, CONVERT(varbinary(max), c.TRINHDO),
               CONVERT(varbinary(max), c.NOIDUNG), CONVERT(varbinary(max), c.A), CONVERT(varbinary(max), c.B),
               CONVERT(varbinary(max), c.C), CONVERT(varbinary(max), c.D), CONVERT(varbinary(max), c.DAP_AN),
               c.MAGV
        FROM @DuLieuCu c
        EXCEPT
        SELECT t.CAUHOI, t.MAMH, CONVERT(varbinary(max), t.TRINHDO),
               CONVERT(varbinary(max), t.NOIDUNG), CONVERT(varbinary(max), t.A), CONVERT(varbinary(max), t.B),
               CONVERT(varbinary(max), t.C), CONVERT(varbinary(max), t.D), CONVERT(varbinary(max), t.DAP_AN),
               t.MAGV
        FROM dbo.BODE t WITH (UPDLOCK, HOLDLOCK)
        JOIN @DanhSach d ON t.CAUHOI = d.CAUHOI
    )
        THROW 51122, N'Dữ liệu đã thay đổi. Hãy tải lại danh sách.', 1;

    UPDATE t SET MAMH = d.MAMH, TRINHDO = d.TRINHDO, NOIDUNG = d.NOIDUNG, A = d.A, B = d.B, C = d.C, D = d.D, DAP_AN = d.DAP_AN, MAGV = @MaGV
    FROM dbo.BODE t JOIN @DanhSach d ON t.CAUHOI = d.CAUHOI
    WHERE (t.MAGV = @MaGV OR t.MAGV IS NULL);
    IF @@ROWCOUNT <> @SoDong THROW 51122, N'Có câu hỏi thuộc giáo viên khác.', 1;

    COMMIT;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_XoaBoDe
    @DanhSach dbo.DongCauHoiChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    DECLARE @SoDong int = (SELECT COUNT(*) FROM @DanhSach);
    IF @SoDong = 0 THROW 51100, N'Danh sách trống.', 1;

    DECLARE @MaGV sysname = USER_NAME();
    IF NOT EXISTS (SELECT 1 FROM dbo.GIAOVIEN WHERE MAGV = @MaGV)
        THROW 51105, N'Không xác định được giáo viên đăng nhập.', 1;

    IF EXISTS (SELECT CAUHOI FROM @DanhSach WHERE CAUHOI IS NOT NULL GROUP BY CAUHOI HAVING COUNT(*) > 1)
        THROW 51107, N'Trùng mã câu hỏi.', 1;

    BEGIN TRANSACTION;
    EXEC dbo.SP_KhoaGhiQuanLy;

    IF EXISTS (
        SELECT c.CAUHOI, c.MAMH, CONVERT(varbinary(max), c.TRINHDO),
               CONVERT(varbinary(max), c.NOIDUNG), CONVERT(varbinary(max), c.A), CONVERT(varbinary(max), c.B),
               CONVERT(varbinary(max), c.C), CONVERT(varbinary(max), c.D), CONVERT(varbinary(max), c.DAP_AN),
               c.MAGV
        FROM @DanhSach c
        EXCEPT
        SELECT t.CAUHOI, t.MAMH, CONVERT(varbinary(max), t.TRINHDO),
               CONVERT(varbinary(max), t.NOIDUNG), CONVERT(varbinary(max), t.A), CONVERT(varbinary(max), t.B),
               CONVERT(varbinary(max), t.C), CONVERT(varbinary(max), t.D), CONVERT(varbinary(max), t.DAP_AN),
               t.MAGV
        FROM dbo.BODE t WITH (UPDLOCK, HOLDLOCK)
        JOIN @DanhSach d ON t.CAUHOI = d.CAUHOI
    )
        THROW 51122, N'Dữ liệu đã thay đổi. Hãy tải lại danh sách.', 1;

    DELETE t
    FROM dbo.BODE t JOIN @DanhSach d ON t.CAUHOI = d.CAUHOI
    WHERE (t.MAGV = @MaGV OR t.MAGV IS NULL);
    IF @@ROWCOUNT <> @SoDong THROW 51122, N'Có câu hỏi thuộc giáo viên khác.', 1;

    COMMIT;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_ThemCaThi
    @DanhSach dbo.DongCaThiChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    DECLARE @SoDong int = (SELECT COUNT(*) FROM @DanhSach);
    IF @SoDong = 0 THROW 51100, N'Danh sách trống.', 1;

    DECLARE @MaGV sysname = USER_NAME();
    IF NOT EXISTS (SELECT 1 FROM dbo.GIAOVIEN WHERE MAGV = @MaGV)
        THROW 51105, N'Không xác định được giáo viên đăng nhập.', 1;

    DECLARE @HomNay date = CONVERT(date, DATEADD(hour, 7, SYSUTCDATETIME()));

    BEGIN TRANSACTION;
    EXEC dbo.SP_KhoaGhiQuanLy;

    IF EXISTS (
        SELECT 1 FROM @DanhSach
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
            FROM @DanhSach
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

    IF EXISTS (
        SELECT 1 FROM @DanhSach d
        JOIN dbo.SINHVIEN sv WITH (HOLDLOCK) ON sv.MALOP = d.MALOP
        WHERE EXISTS (SELECT 1 FROM dbo.BANGDIEM bd WITH (HOLDLOCK)
                      WHERE bd.MASV = sv.MASV AND bd.MAMH = d.MAMH AND bd.LAN = d.LAN)
           OR EXISTS (SELECT 1 FROM dbo.TRANGTHAITHI tt WITH (HOLDLOCK)
                      WHERE tt.MASV = sv.MASV AND tt.MAMH = d.MAMH AND tt.LAN = d.LAN)
    )
        THROW 51108, N'Có ca thi đã có bài làm hoặc điểm thi.', 1;

    INSERT dbo.GIAOVIEN_DANGKY (MALOP, MAMH, LAN, TRINHDO, NGAYTHI, SOCAUTHI, THOIGIAN, MAGV)
    SELECT MALOP, MAMH, LAN, TRINHDO, NGAYTHI, SOCAUTHI, THOIGIAN, @MaGV FROM @DanhSach;

    COMMIT;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_HieuChinhCaThi
    @DuLieuCu dbo.DongCaThiChoGhi READONLY,
    @DanhSach dbo.DongCaThiChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    DECLARE @SoDong int = (SELECT COUNT(*) FROM @DanhSach);
    IF @SoDong = 0 THROW 51100, N'Danh sách trống.', 1;

    IF @SoDong <> (SELECT COUNT(*) FROM @DuLieuCu)
        THROW 51122, N'Số dòng trước và sau khi sửa không khớp.', 1;

    DECLARE @MaGV sysname = USER_NAME();
    IF NOT EXISTS (SELECT 1 FROM dbo.GIAOVIEN WHERE MAGV = @MaGV)
        THROW 51105, N'Không xác định được giáo viên đăng nhập.', 1;

    DECLARE @HomNay date = CONVERT(date, DATEADD(hour, 7, SYSUTCDATETIME()));

    BEGIN TRANSACTION;
    EXEC dbo.SP_KhoaGhiQuanLy;

    IF EXISTS (
        SELECT 1 FROM @DanhSach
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
            FROM @DanhSach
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

    IF EXISTS (
        SELECT 1 FROM @DanhSach d
        JOIN dbo.SINHVIEN sv WITH (HOLDLOCK) ON sv.MALOP = d.MALOP
        WHERE EXISTS (SELECT 1 FROM dbo.BANGDIEM bd WITH (HOLDLOCK)
                      WHERE bd.MASV = sv.MASV AND bd.MAMH = d.MAMH AND bd.LAN = d.LAN)
           OR EXISTS (SELECT 1 FROM dbo.TRANGTHAITHI tt WITH (HOLDLOCK)
                      WHERE tt.MASV = sv.MASV AND tt.MAMH = d.MAMH AND tt.LAN = d.LAN)
    )
        THROW 51108, N'Có ca thi đã có bài làm hoặc điểm thi.', 1;

    IF EXISTS (
        SELECT c.MALOP, c.MAMH, c.LAN,
               CONVERT(varbinary(max), c.TRINHDO), c.NGAYTHI, c.SOCAUTHI,
               c.THOIGIAN, c.MAGV
        FROM @DuLieuCu c
        EXCEPT
        SELECT t.MALOP, t.MAMH, t.LAN,
               CONVERT(varbinary(max), t.TRINHDO), t.NGAYTHI, t.SOCAUTHI,
               t.THOIGIAN, t.MAGV
        FROM dbo.GIAOVIEN_DANGKY t WITH (UPDLOCK, HOLDLOCK)
        JOIN @DanhSach d ON t.MALOP = d.MALOP AND t.MAMH = d.MAMH AND t.LAN = d.LAN
    )
        THROW 51122, N'Dữ liệu đã thay đổi. Hãy tải lại danh sách.', 1;

    UPDATE t SET TRINHDO = d.TRINHDO, NGAYTHI = d.NGAYTHI, SOCAUTHI = d.SOCAUTHI, THOIGIAN = d.THOIGIAN, MAGV = @MaGV
    FROM dbo.GIAOVIEN_DANGKY t JOIN @DanhSach d ON t.MALOP = d.MALOP AND t.MAMH = d.MAMH AND t.LAN = d.LAN
    WHERE (t.MAGV = @MaGV OR t.MAGV IS NULL)
      AND (t.NGAYTHI IS NULL OR t.NGAYTHI >= DATEADD(day, 1, @HomNay));
    IF @@ROWCOUNT <> @SoDong THROW 51122, N'Chỉ sửa hoặc xóa được ca chưa đến ngày thi thuộc quyền quản lý.', 1;

    COMMIT;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_XoaCaThi
    @DanhSach dbo.DongCaThiChoGhi READONLY
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    DECLARE @SoDong int = (SELECT COUNT(*) FROM @DanhSach);
    IF @SoDong = 0 THROW 51100, N'Danh sách trống.', 1;

    DECLARE @MaGV sysname = USER_NAME();
    IF NOT EXISTS (SELECT 1 FROM dbo.GIAOVIEN WHERE MAGV = @MaGV)
        THROW 51105, N'Không xác định được giáo viên đăng nhập.', 1;

    DECLARE @HomNay date = CONVERT(date, DATEADD(hour, 7, SYSUTCDATETIME()));

    BEGIN TRANSACTION;
    EXEC dbo.SP_KhoaGhiQuanLy;

    IF EXISTS (
        SELECT 1 FROM @DanhSach d
        JOIN dbo.SINHVIEN sv WITH (HOLDLOCK) ON sv.MALOP = d.MALOP
        WHERE EXISTS (SELECT 1 FROM dbo.BANGDIEM bd WITH (HOLDLOCK)
                      WHERE bd.MASV = sv.MASV AND bd.MAMH = d.MAMH AND bd.LAN = d.LAN)
           OR EXISTS (SELECT 1 FROM dbo.TRANGTHAITHI tt WITH (HOLDLOCK)
                      WHERE tt.MASV = sv.MASV AND tt.MAMH = d.MAMH AND tt.LAN = d.LAN)
    )
        THROW 51108, N'Có ca thi đã có bài làm hoặc điểm thi.', 1;

    IF EXISTS (
        SELECT c.MALOP, c.MAMH, c.LAN,
               CONVERT(varbinary(max), c.TRINHDO), c.NGAYTHI, c.SOCAUTHI,
               c.THOIGIAN, c.MAGV
        FROM @DanhSach c
        EXCEPT
        SELECT t.MALOP, t.MAMH, t.LAN,
               CONVERT(varbinary(max), t.TRINHDO), t.NGAYTHI, t.SOCAUTHI,
               t.THOIGIAN, t.MAGV
        FROM dbo.GIAOVIEN_DANGKY t WITH (UPDLOCK, HOLDLOCK)
        JOIN @DanhSach d ON t.MALOP = d.MALOP AND t.MAMH = d.MAMH AND t.LAN = d.LAN
    )
        THROW 51122, N'Dữ liệu đã thay đổi. Hãy tải lại danh sách.', 1;

    DELETE t
    FROM dbo.GIAOVIEN_DANGKY t JOIN @DanhSach d ON t.MALOP = d.MALOP AND t.MAMH = d.MAMH AND t.LAN = d.LAN
    WHERE (t.MAGV = @MaGV OR t.MAGV IS NULL)
      AND (t.NGAYTHI IS NULL OR t.NGAYTHI >= DATEADD(day, 1, @HomNay));
    IF @@ROWCOUNT <> @SoDong THROW 51122, N'Chỉ sửa hoặc xóa được ca chưa đến ngày thi thuộc quyền quản lý.', 1;

    COMMIT;
END;
GO

GRANT EXECUTE ON dbo.SP_ThemMonHoc TO GiaoVien;
GRANT EXECUTE ON dbo.SP_HieuChinhMonHoc TO GiaoVien;
GRANT EXECUTE ON dbo.SP_XoaMonHoc TO GiaoVien;
GRANT EXECUTE ON dbo.SP_ThemLop TO GiaoVien;
GRANT EXECUTE ON dbo.SP_HieuChinhLop TO GiaoVien;
GRANT EXECUTE ON dbo.SP_XoaLop TO GiaoVien;
GRANT EXECUTE ON dbo.SP_ThemSinhVien TO GiaoVien;
GRANT EXECUTE ON dbo.SP_HieuChinhSinhVien TO GiaoVien;
GRANT EXECUTE ON dbo.SP_XoaSinhVien TO GiaoVien;
GRANT EXECUTE ON dbo.SP_ThemGiaoVien TO GiaoVien;
GRANT EXECUTE ON dbo.SP_HieuChinhGiaoVien TO GiaoVien;
GRANT EXECUTE ON dbo.SP_XoaGiaoVien TO GiaoVien;
GRANT EXECUTE ON dbo.SP_ThemBoDe TO GiaoVien;
GRANT EXECUTE ON dbo.SP_HieuChinhBoDe TO GiaoVien;
GRANT EXECUTE ON dbo.SP_XoaBoDe TO GiaoVien;
GRANT EXECUTE ON dbo.SP_ThemCaThi TO GiaoVien;
GRANT EXECUTE ON dbo.SP_HieuChinhCaThi TO GiaoVien;
GRANT EXECUTE ON dbo.SP_XoaCaThi TO GiaoVien;

DROP PROCEDURE IF EXISTS dbo.SP_GhiLop;
DROP PROCEDURE IF EXISTS dbo.SP_GhiSinhVien;
DROP PROCEDURE IF EXISTS dbo.SP_GhiGiaoVien;
DROP PROCEDURE IF EXISTS dbo.SP_GhiBoDe;
DROP PROCEDURE IF EXISTS dbo.SP_GhiCaThiQuanLy;
COMMIT;
GO
