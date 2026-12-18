-- Chạy toàn bộ file trên cùng kết nối với sqlcmd -b. Sao lưu lịch sử cũ trước khi chuyển phiên bản.
USE [THITRACNGHIEM];
SET XACT_ABORT ON;
BEGIN TRANSACTION;
IF CERT_ID('TTN_Undo') IS NULL
    CREATE CERTIFICATE TTN_Undo WITH SUBJECT = 'Xac thuc du lieu Undo';

-- Chỉ SP nghiệp vụ gọi hai thủ tục nội bộ. Không cấp EXECUTE trực tiếp cho người dùng.

GO

CREATE OR ALTER PROCEDURE dbo.SP_TaoBuocUndo
    @Nhom varchar(20), @PhamVi nvarchar(15), @ThaoTac char(1),
    @Truoc nvarchar(max), @Sau nvarchar(max), @Buoc nvarchar(max) OUTPUT
WITH EXECUTE AS OWNER
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @NoiDung nvarchar(max) = (
        SELECT ORIGINAL_LOGIN() AS TaiKhoan, @Nhom AS Nhom, @PhamVi AS PhamVi,
            @ThaoTac AS ThaoTac, JSON_QUERY(@Truoc) AS Truoc, JSON_QUERY(@Sau) AS Sau
        FOR JSON PATH, WITHOUT_ARRAY_WRAPPER
    );
    DECLARE @Ky varbinary(8000) = SIGNBYCERT(CERT_ID('TTN_Undo'), HASHBYTES('SHA2_256', @NoiDung));
    IF @Ky IS NULL THROW 51124, N'Không thể xác thực bước phục hồi.', 1;
    SET @Buoc = CONVERT(nvarchar(max), @Ky, 2) + N'.' + @NoiDung;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_KiemTraBuocUndo
    @Buoc nvarchar(max), @Nhom varchar(20), @PhamVi nvarchar(15),
    @Lenh char(1) OUTPUT, @DuLieu nvarchar(max) OUTPUT, @Sau nvarchar(max) OUTPUT
WITH EXECUTE AS OWNER
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @ViTri int = CHARINDEX(N'.', @Buoc);
    IF ISNULL(@ViTri, 0) < 2 THROW 51121, N'Thiếu dữ liệu phục hồi.', 1;
    DECLARE @Ky varbinary(8000) = TRY_CONVERT(varbinary(8000), LEFT(@Buoc, @ViTri - 1), 2);
    DECLARE @NoiDung nvarchar(max) = SUBSTRING(@Buoc, @ViTri + 1, 2147483647);
    IF ISNULL(VERIFYSIGNEDBYCERT(CERT_ID('TTN_Undo'), HASHBYTES('SHA2_256', @NoiDung), @Ky), 0) <> 1
        THROW 51124, N'Dữ liệu phục hồi không hợp lệ.', 1;
    IF JSON_VALUE(@NoiDung, '$.TaiKhoan') <> ORIGINAL_LOGIN()
        OR JSON_VALUE(@NoiDung, '$.Nhom') <> @Nhom
        OR JSON_VALUE(@NoiDung, '$.PhamVi') <> ISNULL(@PhamVi, N'')
        THROW 51124, N'Bước phục hồi thuộc tài khoản hoặc bảng khác.', 1;
    SET @Lenh = CASE JSON_VALUE(@NoiDung, '$.ThaoTac') WHEN 'I' THEN 'D' WHEN 'D' THEN 'I' ELSE 'U' END;
    SET @Sau = JSON_QUERY(@NoiDung, '$.Sau');
    SET @DuLieu = CASE WHEN @Lenh = 'D' THEN @Sau ELSE JSON_QUERY(@NoiDung, '$.Truoc') END;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_GhiBoDe
    @ThaoTac char(1), @CauHoi int = NULL, @MaMH nvarchar(5) = NULL, @TrinhDo char(1) = NULL,
    @NoiDung nvarchar(200) = NULL, @A nvarchar(200) = NULL, @B nvarchar(200) = NULL,
    @C nvarchar(200) = NULL, @D nvarchar(200) = NULL, @DapAn char(1) = NULL,
    @DanhSach dbo.DongCauHoiChoGhi READONLY,
    @Buoc nvarchar(max) = NULL
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    IF @ThaoTac IS NULL OR @ThaoTac NOT IN ('I', 'U', 'D', 'R')
        THROW 51100, N'Thao tác không hợp lệ.', 1;
    DECLARE @MaGV sysname = USER_NAME();
    IF NOT EXISTS (SELECT 1 FROM dbo.GIAOVIEN WHERE MAGV = @MaGV)
        THROW 51105, N'Không xác định được giáo viên đăng nhập.', 1;

    DECLARE @Dong dbo.DongCauHoiChoGhi;
    DECLARE @Lenh char(1) = @ThaoTac, @DuLieu nvarchar(max), @Sau nvarchar(max);
    BEGIN TRY
        BEGIN TRANSACTION;
        EXEC dbo.SP_KhoaGhiQuanLy;

        IF @ThaoTac = 'R'
        BEGIN
            EXEC dbo.SP_KiemTraBuocUndo @Buoc, 'BODE', N'',
                @Lenh OUTPUT, @DuLieu OUTPUT, @Sau OUTPUT;
            INSERT @Dong (STT, CAUHOI, MAMH, TRINHDO, NOIDUNG, A, B, C, D, DAP_AN, MAGV)
            SELECT ROW_NUMBER() OVER (ORDER BY CAUHOI), CAUHOI, MAMH, TRINHDO, NOIDUNG, A, B, C, D, DAP_AN, MAGV
            FROM OPENJSON(@DuLieu)
                WITH (CAUHOI int, MAMH nvarchar(5), TRINHDO char(1), NOIDUNG nvarchar(500),
                      A nvarchar(200), B nvarchar(200), C nvarchar(200), D nvarchar(200),
                      DAP_AN char(1), MAGV nvarchar(8));
        END
        ELSE IF @ThaoTac IN ('I', 'U') AND EXISTS (SELECT 1 FROM @DanhSach)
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

        IF @ThaoTac = 'I'
        BEGIN
            DECLARE @SoCuoi int = (SELECT COALESCE(MAX(CAUHOI), 0) FROM dbo.BODE WITH (UPDLOCK, HOLDLOCK));
            WITH DanhSo AS (SELECT STT, ROW_NUMBER() OVER (ORDER BY STT) AS SoThuTu FROM @Dong)
            UPDATE d SET CAUHOI = @SoCuoi + s.SoThuTu FROM @Dong d JOIN DanhSo s ON s.STT = d.STT;
        END;

        DECLARE @SoDong int = (SELECT COUNT(*) FROM @Dong);
        DECLARE @Truoc nvarchar(max) = N'[]';
        IF @ThaoTac <> 'I'
            SET @Truoc = ISNULL((
                SELECT bd.* FROM dbo.BODE bd WITH (UPDLOCK, HOLDLOCK)
                JOIN @Dong d ON d.CAUHOI = bd.CAUHOI
                ORDER BY bd.CAUHOI FOR JSON PATH, INCLUDE_NULL_VALUES
            ), N'[]');

        IF @ThaoTac = 'R' AND CONVERT(varbinary(max), @Truoc) <> CONVERT(varbinary(max), @Sau)
            THROW 51122, N'Dữ liệu câu hỏi đã thay đổi kể từ lần ghi. Không thể phục hồi đợt này.', 1;

        IF @Lenh = 'I'
            INSERT dbo.BODE (CAUHOI, MAMH, TRINHDO, NOIDUNG, A, B, C, D, DAP_AN, MAGV)
            SELECT CAUHOI, MAMH, TRINHDO, NOIDUNG, A, B, C, D, DAP_AN, MAGV FROM @Dong;
        ELSE IF @Lenh = 'U'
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

        IF @ThaoTac <> 'R'
        BEGIN
            IF @Lenh = 'D'
                SET @Sau = N'[]';
            ELSE
                SET @Sau = ISNULL((
                    SELECT bd.* FROM dbo.BODE bd JOIN @Dong d ON d.CAUHOI = bd.CAUHOI
                    ORDER BY bd.CAUHOI FOR JSON PATH, INCLUDE_NULL_VALUES
                ), N'[]');
            EXEC dbo.SP_TaoBuocUndo 'BODE', N'', @ThaoTac, @Truoc, @Sau, @Buoc OUTPUT;
        END;
        COMMIT;
        IF @ThaoTac <> 'R' SELECT @Buoc AS BuocUndo;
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
    @DanhSach dbo.DongCaThiChoGhi READONLY,
    @Buoc nvarchar(max) = NULL
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    IF @ThaoTac IS NULL OR @ThaoTac NOT IN ('I', 'U', 'D', 'R')
        THROW 51100, N'Thao tác không hợp lệ.', 1;
    DECLARE @MaGV sysname = USER_NAME();
    DECLARE @HomNay date = CONVERT(date, DATEADD(hour, 7, SYSUTCDATETIME()));
    IF NOT EXISTS (SELECT 1 FROM dbo.GIAOVIEN WHERE MAGV = @MaGV)
        THROW 51105, N'Không xác định được giáo viên đăng nhập.', 1;
    DECLARE @Dong dbo.DongCaThiChoGhi;
    DECLARE @Lenh char(1) = @ThaoTac, @DuLieu nvarchar(max), @Sau nvarchar(max);
    BEGIN TRY
        BEGIN TRANSACTION;
        EXEC dbo.SP_KhoaGhiQuanLy;
        IF @ThaoTac = 'R'
        BEGIN
            EXEC dbo.SP_KiemTraBuocUndo @Buoc, 'CATHI', N'',
                @Lenh OUTPUT, @DuLieu OUTPUT, @Sau OUTPUT;
            INSERT @Dong (MALOP, MAMH, LAN, TRINHDO, NGAYTHI, SOCAUTHI, THOIGIAN, MAGV)
            SELECT MALOP, MAMH, LAN, TRINHDO, NGAYTHI, SOCAUTHI, THOIGIAN, MAGV FROM OPENJSON(@DuLieu)
                WITH (MALOP nvarchar(15), MAMH nvarchar(5), LAN smallint, TRINHDO char(1),
                      NGAYTHI datetime, SOCAUTHI smallint, THOIGIAN smallint, MAGV nvarchar(8));
        END
        ELSE IF @ThaoTac IN ('I', 'U') AND EXISTS (SELECT 1 FROM @DanhSach)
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
        DECLARE @Truoc nvarchar(max) = N'[]';
        IF @ThaoTac <> 'I'
            SET @Truoc = ISNULL((
                SELECT dk.* FROM dbo.GIAOVIEN_DANGKY dk WITH (UPDLOCK, HOLDLOCK)
                JOIN @Dong d ON d.MALOP = dk.MALOP AND d.MAMH = dk.MAMH AND d.LAN = dk.LAN
                ORDER BY dk.MALOP, dk.MAMH, dk.LAN FOR JSON PATH, INCLUDE_NULL_VALUES
            ), N'[]');
        IF @ThaoTac = 'R' AND CONVERT(varbinary(max), @Truoc) <> CONVERT(varbinary(max), @Sau)
            THROW 51122, N'Dữ liệu ca thi đã thay đổi kể từ lần ghi. Không thể phục hồi đợt này.', 1;
        IF @ThaoTac = 'R' AND @Lenh IN ('I', 'U') AND EXISTS (SELECT 1 FROM @Dong WHERE NGAYTHI <= @HomNay)
            THROW 51108, N'Không thể phục hồi ca thi đã qua ngày thi.', 1;
        IF (@Lenh = 'D' OR @ThaoTac = 'R') AND EXISTS (
            SELECT 1 FROM @Dong d
            JOIN dbo.SINHVIEN sv WITH (HOLDLOCK) ON sv.MALOP = d.MALOP
            WHERE EXISTS (SELECT 1 FROM dbo.BANGDIEM bd WITH (HOLDLOCK)
                          WHERE bd.MASV = sv.MASV AND bd.MAMH = d.MAMH AND bd.LAN = d.LAN)
               OR EXISTS (SELECT 1 FROM dbo.TRANGTHAITHI tt WITH (HOLDLOCK)
                          WHERE tt.MASV = sv.MASV AND tt.MAMH = d.MAMH AND tt.LAN = d.LAN)
        )
            THROW 51108, N'Có ca thi đã có bài làm hoặc điểm thi.', 1;
        IF @Lenh = 'I'
            INSERT dbo.GIAOVIEN_DANGKY (MAGV, MALOP, MAMH, LAN, TRINHDO, NGAYTHI, SOCAUTHI, THOIGIAN)
            SELECT MAGV, MALOP, MAMH, LAN, TRINHDO, NGAYTHI, SOCAUTHI, THOIGIAN FROM @Dong;
        ELSE IF @Lenh = 'U'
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
        IF @ThaoTac <> 'R'
        BEGIN
            IF @Lenh = 'D'
                SET @Sau = N'[]';
            ELSE
                SET @Sau = ISNULL((
                    SELECT dk.* FROM dbo.GIAOVIEN_DANGKY dk
                    JOIN @Dong d ON d.MALOP = dk.MALOP AND d.MAMH = dk.MAMH AND d.LAN = dk.LAN
                    ORDER BY dk.MALOP, dk.MAMH, dk.LAN FOR JSON PATH, INCLUDE_NULL_VALUES
                ), N'[]');
            EXEC dbo.SP_TaoBuocUndo 'CATHI', N'', @ThaoTac, @Truoc, @Sau, @Buoc OUTPUT;
        END;
        COMMIT;
        IF @ThaoTac <> 'R' SELECT @Buoc AS BuocUndo;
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
    @DanhSach dbo.DongGiaoVienChoGhi READONLY,
    @Buoc nvarchar(max) = NULL
WITH EXECUTE AS OWNER
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    IF @ThaoTac IS NULL OR @ThaoTac NOT IN ('I', 'U', 'D', 'R')
        THROW 51100, N'Thao tác không hợp lệ.', 1;

    DECLARE @Dong dbo.DongGiaoVienChoGhi;
    DECLARE @Lenh char(1) = @ThaoTac, @DuLieu nvarchar(max), @Sau nvarchar(max);
    BEGIN TRY
        BEGIN TRANSACTION;
        EXEC dbo.SP_KhoaGhiQuanLy;

        IF @ThaoTac = 'R'
        BEGIN
            EXEC dbo.SP_KiemTraBuocUndo @Buoc, 'GIAOVIEN', N'',
                @Lenh OUTPUT, @DuLieu OUTPUT, @Sau OUTPUT;
            INSERT @Dong (MAGV, HO, TEN, SODTLL, DIACHI)
            SELECT MAGV, HO, TEN, SODTLL, DIACHI FROM OPENJSON(@DuLieu)
                WITH (MAGV nvarchar(8), HO nvarchar(50), TEN nvarchar(10),
                      SODTLL nchar(15), DIACHI nvarchar(50));
        END
        ELSE IF @ThaoTac IN ('I', 'U') AND EXISTS (SELECT 1 FROM @DanhSach)
            INSERT @Dong SELECT * FROM @DanhSach;
        ELSE
            INSERT @Dong VALUES (@MaGV, @Ho, @Ten, @SoDT, @DiaChi);

        DECLARE @SoDong int = (SELECT COUNT(*) FROM @Dong);
        DECLARE @Truoc nvarchar(max) = N'[]';
        IF @ThaoTac <> 'I'
            SET @Truoc = ISNULL((
                SELECT gv.* FROM dbo.GIAOVIEN gv WITH (UPDLOCK, HOLDLOCK)
                JOIN @Dong d ON d.MAGV = gv.MAGV
                ORDER BY gv.MAGV FOR JSON PATH, INCLUDE_NULL_VALUES
            ), N'[]');

        IF @ThaoTac = 'R' AND CONVERT(varbinary(max), @Truoc) <> CONVERT(varbinary(max), @Sau)
            THROW 51122, N'Dữ liệu giáo viên đã thay đổi kể từ lần ghi. Không thể phục hồi đợt này.', 1;

        IF @Lenh = 'I'
            INSERT dbo.GIAOVIEN (MAGV, HO, TEN, SODTLL, DIACHI)
            SELECT MAGV, HO, TEN, SODTLL, DIACHI FROM @Dong;
        ELSE IF @Lenh = 'U'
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

        IF @ThaoTac <> 'R'
        BEGIN
            IF @Lenh = 'D'
                SET @Sau = N'[]';
            ELSE
                SET @Sau = ISNULL((
                    SELECT gv.* FROM dbo.GIAOVIEN gv JOIN @Dong d ON d.MAGV = gv.MAGV
                    ORDER BY gv.MAGV FOR JSON PATH, INCLUDE_NULL_VALUES
                ), N'[]');
            EXEC dbo.SP_TaoBuocUndo 'GIAOVIEN', N'', @ThaoTac, @Truoc, @Sau, @Buoc OUTPUT;
        END;
        COMMIT;
        IF @ThaoTac <> 'R' SELECT @Buoc AS BuocUndo;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK;
        THROW;
    END CATCH;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_GhiLop
    @ThaoTac char(1), @MaLop nvarchar(15) = NULL, @TenLop nvarchar(50) = NULL,
    @DanhSach dbo.DongLopChoGhi READONLY,
    @Buoc nvarchar(max) = NULL
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    IF @ThaoTac IS NULL OR @ThaoTac NOT IN ('I', 'U', 'D', 'R')
        THROW 51100, N'Thao tác không hợp lệ.', 1;

    DECLARE @Dong dbo.DongLopChoGhi;
    DECLARE @Lenh char(1) = @ThaoTac, @DuLieu nvarchar(max), @Sau nvarchar(max);
    BEGIN TRY
        BEGIN TRANSACTION;
        EXEC dbo.SP_KhoaGhiQuanLy;

        IF @ThaoTac = 'R'
        BEGIN
            EXEC dbo.SP_KiemTraBuocUndo @Buoc, 'LOP', N'',
                @Lenh OUTPUT, @DuLieu OUTPUT, @Sau OUTPUT;
            INSERT @Dong (MALOP, TENLOP)
            SELECT MALOP, TENLOP FROM OPENJSON(@DuLieu)
                WITH (MALOP nvarchar(15), TENLOP nvarchar(50));
        END
        ELSE IF @ThaoTac IN ('I', 'U') AND EXISTS (SELECT 1 FROM @DanhSach)
            INSERT @Dong SELECT * FROM @DanhSach;
        ELSE
            INSERT @Dong VALUES (@MaLop, @TenLop);

        DECLARE @SoDong int = (SELECT COUNT(*) FROM @Dong);
        DECLARE @Truoc nvarchar(max) = N'[]';
        IF @ThaoTac <> 'I'
            SET @Truoc = ISNULL((
                SELECT lop.* FROM dbo.LOP lop WITH (UPDLOCK, HOLDLOCK)
                JOIN @Dong d ON d.MALOP = lop.MALOP
                ORDER BY lop.MALOP FOR JSON PATH, INCLUDE_NULL_VALUES
            ), N'[]');

        IF @ThaoTac = 'R' AND CONVERT(varbinary(max), @Truoc) <> CONVERT(varbinary(max), @Sau)
            THROW 51122, N'Dữ liệu lớp đã thay đổi kể từ lần ghi. Không thể phục hồi đợt này.', 1;

        IF @Lenh = 'I'
            INSERT dbo.LOP (MALOP, TENLOP) SELECT MALOP, TENLOP FROM @Dong;
        ELSE IF @Lenh = 'U'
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

        IF @ThaoTac <> 'R'
        BEGIN
            IF @Lenh = 'D'
                SET @Sau = N'[]';
            ELSE
                SET @Sau = ISNULL((
                    SELECT lop.* FROM dbo.LOP lop JOIN @Dong d ON d.MALOP = lop.MALOP
                    ORDER BY lop.MALOP FOR JSON PATH, INCLUDE_NULL_VALUES
                ), N'[]');
            EXEC dbo.SP_TaoBuocUndo 'LOP', N'', @ThaoTac, @Truoc, @Sau, @Buoc OUTPUT;
        END;
        COMMIT;
        IF @ThaoTac <> 'R' SELECT @Buoc AS BuocUndo;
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
    @DanhSach dbo.DongSinhVienChoGhi READONLY,
    @Buoc nvarchar(max) = NULL
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    IF @ThaoTac IS NULL OR @ThaoTac NOT IN ('I', 'U', 'D', 'R')
        THROW 51100, N'Thao tác không hợp lệ.', 1;

    DECLARE @Dong dbo.DongSinhVienChoGhi;
    DECLARE @Lenh char(1) = @ThaoTac, @DuLieu nvarchar(max), @Sau nvarchar(max);
    BEGIN TRY
        BEGIN TRANSACTION;
        EXEC dbo.SP_KhoaGhiQuanLy;

        IF @ThaoTac = 'R'
        BEGIN
            EXEC dbo.SP_KiemTraBuocUndo @Buoc, 'SINHVIEN', @MaLop,
                @Lenh OUTPUT, @DuLieu OUTPUT, @Sau OUTPUT;
            INSERT @Dong (MASV, HO, TEN, NGAYSINH, DIACHI, MALOP)
            SELECT MASV, HO, TEN, NGAYSINH, DIACHI, MALOP FROM OPENJSON(@DuLieu)
                WITH (MASV nvarchar(8), HO nvarchar(50), TEN nvarchar(10),
                      NGAYSINH date, DIACHI nvarchar(100), MALOP nvarchar(15));
        END
        ELSE IF @ThaoTac IN ('I', 'U') AND EXISTS (SELECT 1 FROM @DanhSach)
        BEGIN
            INSERT @Dong SELECT * FROM @DanhSach;
            SELECT @MaLop = MIN(MALOP) FROM @Dong;
            IF @MaLop IS NULL OR EXISTS (SELECT 1 FROM @Dong WHERE MALOP IS NULL OR MALOP <> @MaLop)
                THROW 51123, N'Mỗi đợt ghi sinh viên phải thuộc cùng một lớp.', 1;
        END
        ELSE
            INSERT @Dong VALUES (@MaSV, @Ho, @Ten, @NgaySinh, @DiaChi, @MaLop);

        IF @Lenh = 'D'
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
        DECLARE @Truoc nvarchar(max) = N'[]';
        IF @ThaoTac <> 'I'
            SET @Truoc = ISNULL((
                SELECT sv.* FROM dbo.SINHVIEN sv WITH (UPDLOCK, HOLDLOCK)
                JOIN @Dong d ON d.MASV = sv.MASV
                ORDER BY sv.MASV FOR JSON PATH, INCLUDE_NULL_VALUES
            ), N'[]');

        IF @ThaoTac = 'R' AND CONVERT(varbinary(max), @Truoc) <> CONVERT(varbinary(max), @Sau)
            THROW 51122, N'Dữ liệu sinh viên đã thay đổi kể từ lần ghi. Không thể phục hồi đợt này.', 1;

        IF @Lenh = 'I'
            INSERT dbo.SINHVIEN (MASV, HO, TEN, NGAYSINH, DIACHI, MALOP)
            SELECT MASV, HO, TEN, NGAYSINH, DIACHI, MALOP FROM @Dong;
        ELSE IF @Lenh = 'U'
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

        IF @ThaoTac <> 'R'
        BEGIN
            IF @Lenh = 'D'
                SET @Sau = N'[]';
            ELSE
                SET @Sau = ISNULL((
                    SELECT sv.* FROM dbo.SINHVIEN sv JOIN @Dong d ON d.MASV = sv.MASV
                    ORDER BY sv.MASV FOR JSON PATH, INCLUDE_NULL_VALUES
                ), N'[]');
            EXEC dbo.SP_TaoBuocUndo 'SINHVIEN', @MaLop, @ThaoTac, @Truoc, @Sau, @Buoc OUTPUT;
        END;
        COMMIT;
        IF @ThaoTac <> 'R' SELECT @Buoc AS BuocUndo;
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
        DECLARE @Truoc nvarchar(max) = (
            SELECT mh.* FROM dbo.MONHOC mh WITH (UPDLOCK, HOLDLOCK)
            JOIN @Dong d ON d.MAMH = mh.MAMH
            ORDER BY mh.MAMH FOR JSON PATH, INCLUDE_NULL_VALUES
        );

        UPDATE mh SET TENMH = d.TENMH
        FROM dbo.MONHOC mh JOIN @Dong d ON d.MAMH = mh.MAMH
        WHERE EXISTS (
            SELECT CONVERT(varbinary(8000), mh.TENMH) INTERSECT SELECT CONVERT(varbinary(8000), d.TENCU)
        );
        IF @@ROWCOUNT <> @SoDong
            THROW 51012, N'Có môn học đã thay đổi hoặc không còn tồn tại. Hãy tải lại danh sách.', 1;

        DECLARE @Sau nvarchar(max) = (
            SELECT mh.* FROM dbo.MONHOC mh JOIN @Dong d ON d.MAMH = mh.MAMH
            ORDER BY mh.MAMH FOR JSON PATH, INCLUDE_NULL_VALUES
        );
        DECLARE @Buoc nvarchar(max);
        EXEC dbo.SP_TaoBuocUndo 'MONHOC', N'', 'U', @Truoc, @Sau, @Buoc OUTPUT;
        COMMIT;
        SELECT @Buoc AS BuocUndo;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK;
        THROW;
    END CATCH;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_PhucHoiMonHoc
    @Buoc nvarchar(max)
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    DECLARE @Dong dbo.DongMonHocChoGhi;
    DECLARE @Lenh char(1), @DuLieu nvarchar(max), @Sau nvarchar(max);
    BEGIN TRY
        BEGIN TRANSACTION;
        EXEC dbo.SP_KhoaGhiQuanLy;
        EXEC dbo.SP_KiemTraBuocUndo @Buoc, 'MONHOC', N'',
            @Lenh OUTPUT, @DuLieu OUTPUT, @Sau OUTPUT;
        INSERT @Dong (MAMH, TENMH)
        SELECT MAMH, TENMH FROM OPENJSON(@DuLieu) WITH (MAMH nvarchar(5), TENMH nvarchar(50));

        DECLARE @HienTai nvarchar(max) = ISNULL((
            SELECT mh.* FROM dbo.MONHOC mh WITH (UPDLOCK, HOLDLOCK)
            JOIN @Dong d ON d.MAMH = mh.MAMH
            ORDER BY mh.MAMH FOR JSON PATH, INCLUDE_NULL_VALUES
        ), N'[]');
        IF CONVERT(varbinary(max), @HienTai) <> CONVERT(varbinary(max), @Sau)
            THROW 51122, N'Dữ liệu môn học đã thay đổi kể từ lần ghi. Không thể phục hồi đợt này.', 1;

        IF @Lenh = 'I'
            INSERT dbo.MONHOC (MAMH, TENMH) SELECT MAMH, TENMH FROM @Dong;
        ELSE IF @Lenh = 'U'
            UPDATE mh SET TENMH = d.TENMH FROM dbo.MONHOC mh JOIN @Dong d ON d.MAMH = mh.MAMH;
        ELSE
            DELETE mh FROM dbo.MONHOC mh JOIN @Dong d ON d.MAMH = mh.MAMH;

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
        INSERT dbo.MONHOC (MAMH, TENMH) SELECT MAMH, TENMH FROM @Dong;

        DECLARE @Sau nvarchar(max) = (
            SELECT mh.* FROM dbo.MONHOC mh JOIN @Dong d ON d.MAMH = mh.MAMH
            ORDER BY mh.MAMH FOR JSON PATH, INCLUDE_NULL_VALUES
        );
        DECLARE @Buoc nvarchar(max);
        EXEC dbo.SP_TaoBuocUndo 'MONHOC', N'', 'I', N'[]', @Sau, @Buoc OUTPUT;
        COMMIT;
        SELECT @Buoc AS BuocUndo;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK;
        THROW;
    END CATCH;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_XoaMonHoc
    @MaMH nvarchar(4000), @TenCu nvarchar(4000)
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    BEGIN TRY
        BEGIN TRANSACTION;
        EXEC dbo.SP_KhoaGhiQuanLy;
        DECLARE @Truoc nvarchar(max) = (
            SELECT mh.* FROM dbo.MONHOC mh WITH (UPDLOCK, HOLDLOCK)
            WHERE MAMH = @MaMH FOR JSON PATH, INCLUDE_NULL_VALUES
        );
        DELETE FROM dbo.MONHOC
        WHERE MAMH = @MaMH AND EXISTS (
            SELECT CONVERT(varbinary(8000), TENMH) INTERSECT SELECT CONVERT(varbinary(8000), @TenCu)
        );
        IF @@ROWCOUNT = 0
            THROW 51012, N'Môn học đã thay đổi hoặc không còn tồn tại. Hãy tải lại danh sách.', 1;

        DECLARE @Buoc nvarchar(max);
        EXEC dbo.SP_TaoBuocUndo 'MONHOC', N'', 'D', @Truoc, N'[]', @Buoc OUTPUT;
        COMMIT;
        SELECT @Buoc AS BuocUndo;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK;
        IF ERROR_NUMBER() = 547
        BEGIN
            IF EXISTS (SELECT 1 FROM dbo.BODE WHERE MAMH = @MaMH)
                THROW 51013, N'Không thể xóa môn học vì bộ đề còn câu hỏi của môn này.', 1;
            IF EXISTS (SELECT 1 FROM dbo.GIAOVIEN_DANGKY WHERE MAMH = @MaMH)
                THROW 51014, N'Không thể xóa môn học vì vẫn còn ca thi đã đăng ký.', 1;
            IF EXISTS (SELECT 1 FROM dbo.BANGDIEM WHERE MAMH = @MaMH)
                THROW 51015, N'Không thể xóa môn học vì đã có điểm thi.', 1;
            IF EXISTS (SELECT 1 FROM dbo.TRANGTHAITHI WHERE MAMH = @MaMH)
                THROW 51016, N'Không thể xóa môn học vì vẫn còn bài thi đang làm.', 1;
        END;
        THROW;
    END CATCH;
END;
GO

DROP PROCEDURE IF EXISTS dbo.SP_DocLanPhucHoiQuanLy;
DROP TABLE IF EXISTS dbo.LichSuQuanLy;
COMMIT;
GO
