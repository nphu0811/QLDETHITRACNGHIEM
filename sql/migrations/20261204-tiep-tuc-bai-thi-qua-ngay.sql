-- Nâng cấp từ schema tách bảng 20261204. Chạy trên database cần nâng cấp.
-- Java gửi tổng thời gian đã thi; tiếp tục bài dở được phép qua ngày.
-- Không thay đổi thời gian đã lưu, điểm hoặc các lựa chọn hiện có.
SET NOCOUNT ON;
SET XACT_ABORT ON;
GO
BEGIN TRY
    BEGIN TRANSACTION;
    IF COL_LENGTH(N'dbo.TRANGTHAITHI',N'THOIGIANDATHI_MS') IS NULL
        THROW 51204,N'Chạy migration 20261204-dong-bo-bai-thi.sql trước khi nâng cấp.',1;
    IF COL_LENGTH(N'dbo.TRANGTHAITHI',N'PHIEN') IS NOT NULL
        EXEC(N'ALTER TABLE dbo.TRANGTHAITHI DROP COLUMN PHIEN');
    IF COL_LENGTH(N'dbo.TRANGTHAITHI',N'CAPNHATCUOI') IS NOT NULL
        EXEC(N'ALTER TABLE dbo.TRANGTHAITHI DROP COLUMN CAPNHATCUOI');
    COMMIT;
END TRY
BEGIN CATCH
    IF XACT_STATE()<>0 ROLLBACK;
    THROW;
END CATCH;
GO

-- Nội bộ: bên gọi giữ applock BaiThi:MASV trong transaction.
CREATE OR ALTER PROCEDURE dbo.SP_CapNhatThoiGianThi
    @MASV nchar(8), @MAMH nchar(5), @LAN smallint, @THOIGIANDATHI_MS bigint
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @DaThi bigint,@ToiDa bigint;
    SELECT @DaThi=THOIGIANDATHI_MS,@ToiDa=CONVERT(bigint,THOIGIAN)*60000
    FROM dbo.TRANGTHAITHI WHERE MASV=@MASV AND MAMH=@MAMH AND LAN=@LAN;
    IF @DaThi IS NULL THROW 50004,N'Bài thi đã nộp hoặc không tồn tại.',1;
    IF @THOIGIANDATHI_MS IS NULL OR @THOIGIANDATHI_MS<0 OR @THOIGIANDATHI_MS>@ToiDa
        THROW 50005,N'Thời gian đã thi không hợp lệ.',1;
    IF @THOIGIANDATHI_MS<@DaThi
        THROW 50008,N'Thời gian đã thi đã thay đổi. Vui lòng mở lại bài.',1;
    UPDATE dbo.TRANGTHAITHI SET THOIGIANDATHI_MS=@THOIGIANDATHI_MS
    WHERE MASV=@MASV AND MAMH=@MAMH AND LAN=@LAN;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_DocBaiThi
    @MASV nchar(8), @MAMH nchar(5) = NULL, @LAN smallint = NULL
AS
BEGIN
    SET NOCOUNT ON;
    IF @MAMH IS NULL OR @LAN IS NULL
        SELECT TOP (1) @MAMH = MAMH, @LAN = LAN FROM dbo.BANGDIEM
        WHERE MASV = @MASV
        ORDER BY COALESCE(NGAYNOP, CONVERT(datetime2(3), NGAYTHI)) DESC, MAMH, LAN DESC;
    IF EXISTS (SELECT 1 FROM dbo.BANGDIEM WHERE MASV = @MASV AND MAMH = @MAMH AND LAN = @LAN)
        SELECT ct.MASV, ct.MAMH, ct.LAN, ct.THUTU, ct.CAUHOI, mh.TENMH,
            bd.NGAYTHI, bd.TRINHDO, bd.SOCAUTHI, bd.THOIGIAN, bd.BATDAU,
            bd.THOIGIANDATHI_MS, 1 AS CAUDANGXEM, b.TRINHDO AS TRINHDOCAU,
            b.NOIDUNG, b.A, b.B, b.C, b.D, b.DAP_AN, ct.CAUTRALOI, bd.NGAYNOP,
            CAST(1 AS bit) AS DANOP, CAST(0 AS bigint) AS CONLAI_MS, bd.DIEM,
            SUM(CASE WHEN ct.CAUTRALOI <> N'' AND ct.CAUTRALOI = b.DAP_AN THEN 1 ELSE 0 END) OVER () AS SOCAUDUNG
        FROM dbo.CHITIETBAITHI ct JOIN dbo.BANGDIEM bd
            ON bd.MASV = ct.MASV AND bd.MAMH = ct.MAMH AND bd.LAN = ct.LAN
        JOIN dbo.BODE b ON b.CAUHOI = ct.CAUHOI JOIN dbo.MONHOC mh ON mh.MAMH = ct.MAMH
        WHERE ct.MASV = @MASV AND ct.MAMH = @MAMH AND ct.LAN = @LAN ORDER BY ct.THUTU;
    ELSE
        SELECT ct.MASV, ct.MAMH, ct.LAN, ct.THUTU, ct.CAUHOI, mh.TENMH,
            t.NGAYTHI, t.TRINHDO, t.SOCAUTHI, t.THOIGIAN, t.BATDAU,
            t.THOIGIANDATHI_MS, t.CAUDANGXEM, b.TRINHDO AS TRINHDOCAU,
            b.NOIDUNG, b.A, b.B, b.C, b.D, CAST(NULL AS char(1)) AS DAP_AN, ct.CAUTRALOI,
            CAST(NULL AS datetime2(3)) AS NGAYNOP, CAST(0 AS bit) AS DANOP,
            CONVERT(bigint, t.THOIGIAN) * 60000 - t.THOIGIANDATHI_MS AS CONLAI_MS,
            CAST(0 AS float) AS DIEM, 0 AS SOCAUDUNG
        FROM dbo.CT_TRANGTHAITHI ct JOIN dbo.TRANGTHAITHI t
            ON t.MASV = ct.MASV AND t.MAMH = ct.MAMH AND t.LAN = ct.LAN
        JOIN dbo.BODE b ON b.CAUHOI = ct.CAUHOI JOIN dbo.MONHOC mh ON mh.MAMH = ct.MAMH
        WHERE ct.MASV = @MASV AND ct.MAMH = @MAMH AND ct.LAN = @LAN ORDER BY ct.THUTU;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_NopBaiThi
    @MASV nchar(8), @MAMH nchar(5), @LAN smallint, @THOIGIANDATHI_MS bigint = NULL
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    BEGIN TRY
        BEGIN TRANSACTION;
        DECLARE @Khoa int, @TenKhoa nvarchar(255) = N'BaiThi:' + RTRIM(@MASV);
        EXEC @Khoa = sys.sp_getapplock @Resource = @TenKhoa,
            @LockMode = 'Exclusive', @LockOwner = 'Transaction', @LockTimeout = 10000;
        IF @Khoa < 0 THROW 50001, N'Bài thi đang được xử lý, vui lòng thử lại.', 1;
        IF NOT EXISTS (SELECT 1 FROM dbo.BANGDIEM WHERE MASV = @MASV AND MAMH = @MAMH AND LAN = @LAN)
        BEGIN
            IF NOT EXISTS(SELECT 1 FROM dbo.TRANGTHAITHI WHERE MASV=@MASV AND MAMH=@MAMH AND LAN=@LAN)
                THROW 50004,N'Không tìm thấy bài đang thi.',1;
            IF @THOIGIANDATHI_MS IS NOT NULL
                EXEC dbo.SP_CapNhatThoiGianThi @MASV,@MAMH,@LAN,@THOIGIANDATHI_MS;
            DECLARE @Tong int, @Dung int, @SoCau int;
            SELECT @SoCau = SOCAUTHI FROM dbo.TRANGTHAITHI
            WHERE MASV = @MASV AND MAMH = @MAMH AND LAN = @LAN;
            SELECT @Tong = COUNT(*), @Dung = SUM(CASE WHEN ct.CAUTRALOI <> N'' AND ct.CAUTRALOI = b.DAP_AN THEN 1 ELSE 0 END)
            FROM dbo.CT_TRANGTHAITHI ct JOIN dbo.BODE b ON b.CAUHOI = ct.CAUHOI
            WHERE ct.MASV = @MASV AND ct.MAMH = @MAMH AND ct.LAN = @LAN;
            IF @Tong = 0 OR @Tong <> @SoCau THROW 50004, N'Không tìm thấy đầy đủ câu hỏi của bài thi.', 1;
            INSERT dbo.BANGDIEM (MASV, MAMH, LAN, NGAYTHI, DIEM,
                TRINHDO, SOCAUTHI, THOIGIAN, BATDAU, THOIGIANDATHI_MS, NGAYNOP)
            SELECT MASV, MAMH, LAN, NGAYTHI, ROUND(10.0 * @Dung / @Tong, 2),
                TRINHDO, SOCAUTHI, THOIGIAN, BATDAU, THOIGIANDATHI_MS, SYSUTCDATETIME()
            FROM dbo.TRANGTHAITHI WHERE MASV = @MASV AND MAMH = @MAMH AND LAN = @LAN;
            INSERT dbo.CHITIETBAITHI (MASV, MAMH, LAN, THUTU, CAUHOI, CAUTRALOI)
            SELECT MASV, MAMH, LAN, THUTU, CAUHOI, CAUTRALOI FROM dbo.CT_TRANGTHAITHI
            WHERE MASV = @MASV AND MAMH = @MAMH AND LAN = @LAN;
            DELETE dbo.CT_TRANGTHAITHI WHERE MASV = @MASV AND MAMH = @MAMH AND LAN = @LAN;
            DELETE dbo.TRANGTHAITHI WHERE MASV = @MASV AND MAMH = @MAMH AND LAN = @LAN;
        END;
        COMMIT;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK;
        THROW;
    END CATCH;
    EXEC dbo.SP_DocBaiThi @MASV, @MAMH, @LAN;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_MoBaiThi
    @MASV nchar(8), @MAMH nchar(5), @LAN smallint
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    DECLARE @Ngay date, @DaThi bigint, @Phut smallint;
    DECLARE @HomNay date = CONVERT(date, DATEADD(hour, 7, SYSUTCDATETIME()));
    BEGIN TRY
        BEGIN TRANSACTION;
        DECLARE @Khoa int, @TenKhoa nvarchar(255) = N'BaiThi:' + RTRIM(@MASV);
        EXEC @Khoa = sys.sp_getapplock @Resource = @TenKhoa,
            @LockMode = 'Exclusive', @LockOwner = 'Transaction', @LockTimeout = 10000;
        IF @Khoa < 0 THROW 50001, N'Bài thi đang được xử lý, vui lòng thử lại.', 1;
        SELECT @MAMH = MAMH, @LAN = LAN, @Ngay = NGAYTHI, @DaThi = THOIGIANDATHI_MS, @Phut = THOIGIAN
        FROM dbo.TRANGTHAITHI WHERE MASV = @MASV;
        IF @Ngay IS NULL AND NOT EXISTS (SELECT 1 FROM dbo.BANGDIEM WHERE MASV = @MASV AND MAMH = @MAMH AND LAN = @LAN)
        BEGIN
            DECLARE @TrinhDo char(1), @SoCau smallint;
            SELECT @Ngay = CONVERT(date, dk.NGAYTHI), @TrinhDo = dk.TRINHDO,
                @SoCau = dk.SOCAUTHI, @Phut = dk.THOIGIAN
            FROM dbo.SINHVIEN sv JOIN dbo.GIAOVIEN_DANGKY dk ON dk.MALOP = sv.MALOP
            WHERE sv.MASV = @MASV AND dk.MAMH = @MAMH AND dk.LAN = @LAN;
            IF @Ngay IS NULL OR @Ngay <> @HomNay
                THROW 50002, N'Ca thi phải thuộc lớp và đúng ngày thi.', 1;
            IF @SoCau NOT BETWEEN 10 AND 100 OR @Phut NOT BETWEEN 15 AND 60
                OR @TrinhDo NOT IN ('A', 'B', 'C') OR @SoCau IS NULL OR @Phut IS NULL OR @TrinhDo IS NULL
                THROW 50002, N'Thông số ca thi không hợp lệ.', 1;
            DECLARE @CungTrinhDo int = CASE WHEN @TrinhDo = 'C' THEN @SoCau ELSE CONVERT(int, ROUND(@SoCau * 0.7, 0)) END;
            DECLARE @ThapHon int = @SoCau - @CungTrinhDo;
            DECLARE @Cau TABLE (CAUHOI int PRIMARY KEY);
            INSERT @Cau SELECT TOP (@CungTrinhDo) CAUHOI FROM dbo.BODE WITH (HOLDLOCK)
            WHERE MAMH = @MAMH AND TRINHDO = @TrinhDo AND DAP_AN IN ('A', 'B', 'C', 'D')
                AND NOIDUNG IS NOT NULL AND A IS NOT NULL AND B IS NOT NULL AND C IS NOT NULL AND D IS NOT NULL
            ORDER BY NEWID();
            IF @@ROWCOUNT <> @CungTrinhDo THROW 50006, N'Bộ đề chưa đủ câu hỏi đúng trình độ.', 1;
            IF @ThapHon > 0
            BEGIN
                INSERT @Cau SELECT TOP (@ThapHon) CAUHOI FROM dbo.BODE WITH (HOLDLOCK)
                WHERE MAMH = @MAMH AND ((@TrinhDo = 'A' AND TRINHDO = 'B') OR (@TrinhDo = 'B' AND TRINHDO = 'C'))
                    AND DAP_AN IN ('A', 'B', 'C', 'D') AND NOIDUNG IS NOT NULL
                    AND A IS NOT NULL AND B IS NOT NULL AND C IS NOT NULL AND D IS NOT NULL ORDER BY NEWID();
                IF @@ROWCOUNT <> @ThapHon THROW 50006, N'Bộ đề chưa đủ câu hỏi trình độ thấp hơn.', 1;
            END;
            INSERT dbo.TRANGTHAITHI (MASV, MAMH, LAN, NGAYTHI, TRINHDO, SOCAUTHI, THOIGIAN,
                BATDAU, THOIGIANDATHI_MS, CAUDANGXEM)
            VALUES (@MASV, @MAMH, @LAN, @Ngay, @TrinhDo, @SoCau, @Phut, SYSUTCDATETIME(), 0, 1);
            INSERT dbo.CT_TRANGTHAITHI (MASV, MAMH, LAN, THUTU, CAUHOI, CAUTRALOI)
            SELECT @MASV, @MAMH, @LAN, ROW_NUMBER() OVER (ORDER BY NEWID()), CAUHOI, N'' FROM @Cau;
            SET @DaThi = 0;
        END;
        -- Bài dở giữ nguyên thời gian đã lưu, kể cả khi đã sang ngày khác.
        COMMIT;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK;
        THROW;
    END CATCH;
    IF @DaThi >= CONVERT(bigint, @Phut) * 60000
        EXEC dbo.SP_NopBaiThi @MASV, @MAMH, @LAN, @DaThi;
    ELSE EXEC dbo.SP_DocBaiThi @MASV, @MAMH, @LAN;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_LuuTienDoThi
    @MASV nchar(8), @MAMH nchar(5), @LAN smallint,
    @THUTU int, @CAUTRALOI nvarchar(1), @CAUDANGXEM int, @THOIGIANDATHI_MS bigint
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    BEGIN TRY
        BEGIN TRANSACTION;
        DECLARE @Khoa int, @TenKhoa nvarchar(255) = N'BaiThi:' + RTRIM(@MASV);
        EXEC @Khoa = sys.sp_getapplock @Resource = @TenKhoa,
            @LockMode = 'Exclusive', @LockOwner = 'Transaction', @LockTimeout = 10000;
        IF @Khoa < 0 THROW 50001, N'Bài thi đang được xử lý, vui lòng thử lại.', 1;
        EXEC dbo.SP_CapNhatThoiGianThi @MASV, @MAMH, @LAN, @THOIGIANDATHI_MS;
        DECLARE @SoCau int, @ConLai bigint;
        SELECT @SoCau = SOCAUTHI, @ConLai = CONVERT(bigint, THOIGIAN) * 60000 - THOIGIANDATHI_MS
        FROM dbo.TRANGTHAITHI WHERE MASV = @MASV AND MAMH = @MAMH AND LAN = @LAN;
        IF @ConLai <= 0
        BEGIN
            COMMIT;
            THROW 50003, N'Bài thi đã hết thời gian.', 1;
        END;
        IF @THUTU IS NULL OR @THUTU NOT BETWEEN 1 AND @SoCau
            OR @CAUDANGXEM IS NULL OR @CAUDANGXEM NOT BETWEEN 1 AND @SoCau
            OR (@CAUTRALOI IS NOT NULL AND @CAUTRALOI NOT IN (N'', N'A', N'B', N'C', N'D'))
            THROW 50005, N'Câu hỏi hoặc lựa chọn không hợp lệ.', 1;
        IF @CAUTRALOI IS NOT NULL
            UPDATE dbo.CT_TRANGTHAITHI SET CAUTRALOI = @CAUTRALOI
            WHERE MASV = @MASV AND MAMH = @MAMH AND LAN = @LAN AND THUTU = @THUTU;
        UPDATE dbo.TRANGTHAITHI SET CAUDANGXEM = @CAUDANGXEM
        WHERE MASV = @MASV AND MAMH = @MAMH AND LAN = @LAN;
        COMMIT;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK;
        THROW;
    END CATCH;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_DongBoThoiGianThi
    @MASV nchar(8), @MAMH nchar(5), @LAN smallint, @THOIGIANDATHI_MS bigint
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    DECLARE @ConLai bigint;
    BEGIN TRY
        BEGIN TRANSACTION;
        DECLARE @Khoa int, @TenKhoa nvarchar(255) = N'BaiThi:' + RTRIM(@MASV);
        EXEC @Khoa = sys.sp_getapplock @Resource = @TenKhoa,
            @LockMode = 'Exclusive', @LockOwner = 'Transaction', @LockTimeout = 10000;
        IF @Khoa < 0 THROW 50001, N'Bài thi đang được xử lý, vui lòng thử lại.', 1;
        EXEC dbo.SP_CapNhatThoiGianThi @MASV, @MAMH, @LAN, @THOIGIANDATHI_MS;
        SELECT @ConLai = CONVERT(bigint, THOIGIAN) * 60000 - THOIGIANDATHI_MS
        FROM dbo.TRANGTHAITHI WHERE MASV = @MASV AND MAMH = @MAMH AND LAN = @LAN;
        COMMIT;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK;
        THROW;
    END CATCH;
    SELECT @ConLai AS CONLAI_MS;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_TamDungBaiThi
    @MASV nchar(8), @MAMH nchar(5), @LAN smallint, @THOIGIANDATHI_MS bigint
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    BEGIN TRY
        BEGIN TRANSACTION;
        DECLARE @Khoa int, @TenKhoa nvarchar(255) = N'BaiThi:' + RTRIM(@MASV);
        EXEC @Khoa = sys.sp_getapplock @Resource = @TenKhoa,
            @LockMode = 'Exclusive', @LockOwner = 'Transaction', @LockTimeout = 10000;
        IF @Khoa < 0 THROW 50001, N'Bài thi đang được xử lý, vui lòng thử lại.', 1;
        EXEC dbo.SP_CapNhatThoiGianThi @MASV, @MAMH, @LAN, @THOIGIANDATHI_MS;
        COMMIT;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK;
        THROW;
    END CATCH;
END;
GO

IF DATABASE_PRINCIPAL_ID(N'sv') IS NOT NULL
BEGIN
    GRANT EXECUTE ON dbo.SP_MoBaiThi TO sv;
    GRANT EXECUTE ON dbo.SP_DocBaiThi TO sv;
    GRANT EXECUTE ON dbo.SP_LuuTienDoThi TO sv;
    GRANT EXECUTE ON dbo.SP_NopBaiThi TO sv;
    GRANT EXECUTE ON dbo.SP_DongBoThoiGianThi TO sv;
    GRANT EXECUTE ON dbo.SP_TamDungBaiThi TO sv;
END;
GO
