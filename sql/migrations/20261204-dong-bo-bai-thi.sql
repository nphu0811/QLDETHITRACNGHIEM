-- Chạy trên database ứng dụng đã có (hoặc bản sao kiểm thử).
-- Không đổi tên database trong file. Sao lưu trước khi nâng cấp.
-- Có thể chạy lại. Các migration cũ chỉ là lịch sử, không chạy sau file này.
-- Bước chuyển đổi lịch sử. Sau file này phải chạy 20261204-tiep-tuc-bai-thi-qua-ngay.sql.
-- Không chạy lại riêng file này trên schema đã nâng cấp qua ngày.
SET NOCOUNT ON;
SET XACT_ABORT ON;
GO

BEGIN TRY
    BEGIN TRANSACTION;
    IF COL_LENGTH(N'dbo.TRANGTHAITHI', N'THUTU') IS NOT NULL
        EXEC sys.sp_executesql N'        -- Không bỏ bản chụp nếu ngân hàng đã mất/đổi câu hỏi của bài cũ.
        IF EXISTS (
            SELECT 1 FROM (
                SELECT CAUHOI, MAMH, TRINHDOCAU, NOIDUNG, A, B, C, D, DAP_AN FROM dbo.TRANGTHAITHI
                UNION ALL
                SELECT CAUHOI, MAMH, TRINHDOCAU, NOIDUNG, A, B, C, D, DAP_AN FROM dbo.CHITIETBAITHI
            ) t
            LEFT JOIN dbo.BODE b ON b.CAUHOI = t.CAUHOI
            WHERE b.CAUHOI IS NULL OR t.MAMH <> b.MAMH OR t.TRINHDOCAU <> b.TRINHDO
                OR CONVERT(varbinary(max), t.NOIDUNG) <> CONVERT(varbinary(max), b.NOIDUNG)
                OR CONVERT(varbinary(max), t.A) <> CONVERT(varbinary(max), b.A)
                OR CONVERT(varbinary(max), t.B) <> CONVERT(varbinary(max), b.B)
                OR CONVERT(varbinary(max), t.C) <> CONVERT(varbinary(max), b.C)
                OR CONVERT(varbinary(max), t.D) <> CONVERT(varbinary(max), b.D)
                OR t.DAP_AN <> b.DAP_AN
        ) THROW 51200, N''Ngân hàng khác bản chụp bài cũ. Cần đối chiếu trước khi chuyển dữ liệu.'', 1;

        SELECT * INTO #TrangThaiCu FROM dbo.TRANGTHAITHI WITH (TABLOCKX, HOLDLOCK);
        SELECT * INTO #ChiTietCu FROM dbo.CHITIETBAITHI WITH (TABLOCKX, HOLDLOCK);
        IF EXISTS (SELECT MASV FROM #TrangThaiCu GROUP BY MASV
                   HAVING COUNT(DISTINCT RTRIM(MAMH) + N'':'' + CONVERT(nvarchar(6), LAN)) > 1)
            THROW 51201, N''Một sinh viên đang có nhiều bài dở. Cần đối chiếu trước khi chuyển.'', 1;

        ALTER TABLE dbo.BANGDIEM ADD
            TRINHDO char(1) NULL,
            SOCAUTHI smallint NULL,
            THOIGIAN smallint NULL,
            BATDAU datetime2(3) NULL,
            THOIGIANDATHI_MS bigint NOT NULL CONSTRAINT DF_BANGDIEM_DaThi DEFAULT (0),
            NGAYNOP datetime2(3) NULL;
        EXEC sys.sp_executesql N''
            UPDATE bd SET TRINHDO = t.TRINHDO, SOCAUTHI = t.SOCAUTHI,
                THOIGIAN = t.THOIGIAN, BATDAU = t.BATDAU, NGAYNOP = t.NGAYNOP,
                THOIGIANDATHI_MS = CASE
                    WHEN DATEDIFF_BIG(millisecond, t.BATDAU, t.NGAYNOP) < 0 THEN 0
                    WHEN DATEDIFF_BIG(millisecond, t.BATDAU, t.NGAYNOP) > CONVERT(bigint, t.THOIGIAN) * 60000
                        THEN CONVERT(bigint, t.THOIGIAN) * 60000
                    ELSE DATEDIFF_BIG(millisecond, t.BATDAU, t.NGAYNOP) END
            FROM dbo.BANGDIEM bd JOIN #ChiTietCu t
                ON t.MASV = bd.MASV AND t.MAMH = bd.MAMH AND t.LAN = bd.LAN AND t.THUTU = 1;'';

        DROP TABLE dbo.CHITIETBAITHI;
        DROP TABLE dbo.TRANGTHAITHI;
        CREATE TABLE dbo.TRANGTHAITHI (
            MASV nchar(8) NOT NULL,
            MAMH nchar(5) NOT NULL,
            LAN smallint NOT NULL,
            NGAYTHI date NOT NULL,
            TRINHDO char(1) NOT NULL,
            SOCAUTHI smallint NOT NULL,
            THOIGIAN smallint NOT NULL,
            BATDAU datetime2(3) NOT NULL,
            THOIGIANDATHI_MS bigint NOT NULL CONSTRAINT DF_TRANGTHAITHI_DaThi DEFAULT (0),
            CAUDANGXEM int NOT NULL,
            CAPNHATCUOI datetime2(3) NULL,
            PHIEN uniqueidentifier NULL,
            CONSTRAINT PK_TRANGTHAITHI PRIMARY KEY (MASV, MAMH, LAN),
            CONSTRAINT UQ_TRANGTHAITHI_SinhVien UNIQUE (MASV),
            CONSTRAINT FK_TRANGTHAITHI_SINHVIEN FOREIGN KEY (MASV) REFERENCES dbo.SINHVIEN(MASV),
            CONSTRAINT FK_TRANGTHAITHI_MONHOC FOREIGN KEY (MAMH) REFERENCES dbo.MONHOC(MAMH),
            CONSTRAINT CK_TRANGTHAITHI_ViTri CHECK (CAUDANGXEM BETWEEN 1 AND SOCAUTHI),
            CONSTRAINT CK_TRANGTHAITHI_ThoiGian CHECK
                (THOIGIANDATHI_MS BETWEEN 0 AND CONVERT(bigint, THOIGIAN) * 60000)
        );
        CREATE TABLE dbo.CT_TRANGTHAITHI (
            MASV nchar(8) NOT NULL, MAMH nchar(5) NOT NULL, LAN smallint NOT NULL,
            THUTU int NOT NULL, CAUHOI int NOT NULL,
            CAUTRALOI nvarchar(1) NOT NULL CONSTRAINT DF_CT_TRANGTHAITHI_TraLoi DEFAULT N'''',
            CONSTRAINT PK_CT_TRANGTHAITHI PRIMARY KEY (MASV, MAMH, LAN, THUTU),
            CONSTRAINT UQ_CT_TRANGTHAITHI_Cau UNIQUE (MASV, MAMH, LAN, CAUHOI),
            CONSTRAINT FK_CT_TRANGTHAITHI_Bai FOREIGN KEY (MASV, MAMH, LAN)
                REFERENCES dbo.TRANGTHAITHI(MASV, MAMH, LAN),
            CONSTRAINT FK_CT_TRANGTHAITHI_BODE FOREIGN KEY (CAUHOI) REFERENCES dbo.BODE(CAUHOI),
            CONSTRAINT CK_CT_TRANGTHAITHI_TraLoi CHECK (CAUTRALOI IN (N'''', N''A'', N''B'', N''C'', N''D''))
        );
        CREATE TABLE dbo.CHITIETBAITHI (
            MASV nchar(8) NOT NULL, MAMH nchar(5) NOT NULL, LAN smallint NOT NULL,
            THUTU int NOT NULL, CAUHOI int NOT NULL, CAUTRALOI nvarchar(1) NOT NULL,
            CONSTRAINT PK_CHITIETBAITHI PRIMARY KEY (MASV, MAMH, LAN, THUTU),
            CONSTRAINT UQ_CHITIETBAITHI_Cau UNIQUE (MASV, MAMH, LAN, CAUHOI),
            CONSTRAINT FK_CHITIETBAITHI_BANGDIEM FOREIGN KEY (MASV, MAMH, LAN)
                REFERENCES dbo.BANGDIEM(MASV, MAMH, LAN),
            CONSTRAINT FK_CHITIETBAITHI_BODE FOREIGN KEY (CAUHOI) REFERENCES dbo.BODE(CAUHOI),
            CONSTRAINT CK_CHITIETBAITHI_TraLoi CHECK (CAUTRALOI IN (N'''', N''A'', N''B'', N''C'', N''D''))
        );
        -- SQL động tránh biên dịch nhầm với cấu trúc cũ trong cùng batch.
        EXEC sys.sp_executesql N''
            INSERT dbo.TRANGTHAITHI
                (MASV, MAMH, LAN, NGAYTHI, TRINHDO, SOCAUTHI, THOIGIAN, BATDAU,
                 THOIGIANDATHI_MS, CAUDANGXEM, CAPNHATCUOI, PHIEN)
            SELECT MASV, MAMH, LAN, NGAYTHI, TRINHDO, SOCAUTHI, THOIGIAN, BATDAU,
                CASE WHEN SYSUTCDATETIME() <= BATDAU THEN 0
                     WHEN SYSUTCDATETIME() >= HANKETTHUC THEN CONVERT(bigint, THOIGIAN) * 60000
                     ELSE DATEDIFF_BIG(millisecond, BATDAU, SYSUTCDATETIME()) END,
                CAUDANGXEM, NULL, NULL
            FROM #TrangThaiCu WHERE THUTU = 1;
            INSERT dbo.CT_TRANGTHAITHI (MASV, MAMH, LAN, THUTU, CAUHOI, CAUTRALOI)
            SELECT MASV, MAMH, LAN, THUTU, CAUHOI, CAUTRALOI FROM #TrangThaiCu;
            INSERT dbo.CHITIETBAITHI (MASV, MAMH, LAN, THUTU, CAUHOI, CAUTRALOI)
            SELECT MASV, MAMH, LAN, THUTU, CAUHOI, CAUTRALOI FROM #ChiTietCu;
            IF (SELECT COUNT(*) FROM dbo.CHITIETBAITHI) <> (SELECT COUNT(*) FROM #ChiTietCu)
                OR (SELECT COUNT(*) FROM dbo.CT_TRANGTHAITHI) <> (SELECT COUNT(*) FROM #TrangThaiCu)
                THROW 51202, N''''Số câu sau chuyển đổi không khớp.'''', 1;'';
';
    COMMIT;
END TRY
BEGIN CATCH
    IF XACT_STATE() <> 0 ROLLBACK;
    THROW;
END CATCH;
GO

-- Câu đã phát phải giữ nguyên để chấm và xem lại bằng mã câu.
CREATE OR ALTER TRIGGER dbo.TR_BODE_BaoVeCauDaThi ON dbo.BODE AFTER UPDATE
AS
BEGIN
    SET NOCOUNT ON;
    IF EXISTS (
        SELECT 1 FROM inserted i JOIN deleted d ON d.CAUHOI = i.CAUHOI
        WHERE (EXISTS (SELECT 1 FROM dbo.CT_TRANGTHAITHI t WHERE t.CAUHOI = i.CAUHOI)
            OR EXISTS (SELECT 1 FROM dbo.CHITIETBAITHI t WHERE t.CAUHOI = i.CAUHOI))
          AND EXISTS (
              SELECT i.MAMH, i.TRINHDO, CONVERT(varbinary(max), i.NOIDUNG),
                  CONVERT(varbinary(max), i.A), CONVERT(varbinary(max), i.B),
                  CONVERT(varbinary(max), i.C), CONVERT(varbinary(max), i.D), i.DAP_AN
              EXCEPT
              SELECT d.MAMH, d.TRINHDO, CONVERT(varbinary(max), d.NOIDUNG),
                  CONVERT(varbinary(max), d.A), CONVERT(varbinary(max), d.B),
                  CONVERT(varbinary(max), d.C), CONVERT(varbinary(max), d.D), d.DAP_AN
          )
    ) THROW 51124, N'Câu hỏi đã được sử dụng. Hãy tạo câu mới để giữ nguyên bài đã thi.', 1;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_DoiMatKhauQuanLy
    @Login nvarchar(4000), @MatKhauMoi nvarchar(4000)
AS
BEGIN
    SET NOCOUNT ON;
    SET @Login = TRIM(@Login);
    IF @Login IS NULL OR DATALENGTH(@Login) NOT BETWEEN 2 AND 256
        OR @MatKhauMoi IS NULL OR DATALENGTH(@MatKhauMoi) NOT BETWEEN 2 AND 256
        THROW 51111, N'Tên đăng nhập hoặc mật khẩu không hợp lệ.', 1;
    IF SUSER_SID(@Login) IS NULL OR SUSER_SID(@Login) <> SUSER_SID(ORIGINAL_LOGIN())
        OR SUSER_SID() <> SUSER_SID(ORIGINAL_LOGIN())
        THROW 51112, N'Chỉ được đổi mật khẩu của login đang đăng nhập.', 1;
    DECLARE @KetQua int;
    EXEC @KetQua = sys.sp_password @loginame = @Login, @new = @MatKhauMoi;
    IF @KetQua <> 0 THROW 51117, N'Đổi mật khẩu thất bại.', 1;
END;
GO

-- Nội bộ: bên gọi phải giữ applock BaiThi:MASV trong transaction.
-- Nhịp Java 2 giây; khoảng mất liên lạc > 10 giây được xem là sự cố.
-- Mở lại luôn đặt mốc mới, không cộng khoảng ứng dụng đã đóng.
CREATE OR ALTER PROCEDURE dbo.SP_CapNhatThoiGianThi
    @MASV nchar(8), @MAMH nchar(5), @LAN smallint, @PHIEN uniqueidentifier
AS
BEGIN
    SET NOCOUNT ON;
    IF NOT EXISTS (SELECT 1 FROM dbo.TRANGTHAITHI
        WHERE MASV = @MASV AND MAMH = @MAMH AND LAN = @LAN AND PHIEN = @PHIEN)
        THROW 50007, N'Phiên thi đã thay đổi. Vui lòng mở lại bài thi.', 1;
    DECLARE @BayGio datetime2(3) = SYSUTCDATETIME();
    UPDATE dbo.TRANGTHAITHI SET
        THOIGIANDATHI_MS = CASE
            WHEN THOIGIANDATHI_MS + d.Them >= CONVERT(bigint, THOIGIAN) * 60000
                THEN CONVERT(bigint, THOIGIAN) * 60000
            ELSE THOIGIANDATHI_MS + d.Them END,
        CAPNHATCUOI = @BayGio
    FROM dbo.TRANGTHAITHI t
    CROSS APPLY (SELECT CASE
        WHEN CAPNHATCUOI IS NOT NULL
            AND DATEDIFF_BIG(millisecond, CAPNHATCUOI, @BayGio) BETWEEN 0 AND 10000
            AND NGAYTHI = CONVERT(date, DATEADD(hour, 7, @BayGio))
        THEN DATEDIFF_BIG(millisecond, CAPNHATCUOI, @BayGio) ELSE 0 END AS Them) d
    WHERE t.MASV = @MASV AND t.MAMH = @MAMH AND t.LAN = @LAN;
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
            SUM(CASE WHEN ct.CAUTRALOI <> N'' AND ct.CAUTRALOI = b.DAP_AN THEN 1 ELSE 0 END) OVER () AS SOCAUDUNG,
            CAST(NULL AS uniqueidentifier) AS PHIEN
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
            CASE WHEN t.NGAYTHI <> CONVERT(date, DATEADD(hour, 7, SYSUTCDATETIME())) THEN 0
                 ELSE CONVERT(bigint, t.THOIGIAN) * 60000 - t.THOIGIANDATHI_MS END AS CONLAI_MS,
            CAST(0 AS float) AS DIEM, 0 AS SOCAUDUNG, t.PHIEN
        FROM dbo.CT_TRANGTHAITHI ct JOIN dbo.TRANGTHAITHI t
            ON t.MASV = ct.MASV AND t.MAMH = ct.MAMH AND t.LAN = ct.LAN
        JOIN dbo.BODE b ON b.CAUHOI = ct.CAUHOI JOIN dbo.MONHOC mh ON mh.MAMH = ct.MAMH
        WHERE ct.MASV = @MASV AND ct.MAMH = @MAMH AND ct.LAN = @LAN ORDER BY ct.THUTU;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_NopBaiThi
    @MASV nchar(8), @MAMH nchar(5), @LAN smallint, @PHIEN uniqueidentifier = NULL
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
            DECLARE @Ngay date, @PhienCu uniqueidentifier;
            SELECT @Ngay = NGAYTHI, @PhienCu = PHIEN FROM dbo.TRANGTHAITHI
            WHERE MASV = @MASV AND MAMH = @MAMH AND LAN = @LAN;
            IF @Ngay IS NULL THROW 50004, N'Không tìm thấy bài đang thi.', 1;
            IF @Ngay = CONVERT(date, DATEADD(hour, 7, SYSUTCDATETIME())) AND @PhienCu IS NOT NULL
            BEGIN
                IF @PHIEN IS NULL OR @PHIEN <> @PhienCu
                    THROW 50007, N'Phiên thi đã thay đổi. Vui lòng mở lại bài thi.', 1;
                EXEC dbo.SP_CapNhatThoiGianThi @MASV, @MAMH, @LAN, @PHIEN;
            END;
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
    DECLARE @Phien uniqueidentifier = NEWID(), @Ngay date, @DaThi bigint, @Phut smallint;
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
                BATDAU, THOIGIANDATHI_MS, CAUDANGXEM, CAPNHATCUOI, PHIEN)
            VALUES (@MASV, @MAMH, @LAN, @Ngay, @TrinhDo, @SoCau, @Phut, SYSUTCDATETIME(), 0, 1, NULL, NULL);
            INSERT dbo.CT_TRANGTHAITHI (MASV, MAMH, LAN, THUTU, CAUHOI, CAUTRALOI)
            SELECT @MASV, @MAMH, @LAN, ROW_NUMBER() OVER (ORDER BY NEWID()), CAUHOI, N'' FROM @Cau;
            SET @DaThi = 0;
        END;
        -- Mở lại: thay phiên và mốc liên lạc; giữ nguyên đề, lựa chọn và thời gian đã thi.
        UPDATE dbo.TRANGTHAITHI SET PHIEN = @Phien, CAPNHATCUOI = SYSUTCDATETIME()
        WHERE MASV = @MASV AND MAMH = @MAMH AND LAN = @LAN;
        COMMIT;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK;
        THROW;
    END CATCH;
    IF @Ngay < @HomNay OR @DaThi >= CONVERT(bigint, @Phut) * 60000
        EXEC dbo.SP_NopBaiThi @MASV, @MAMH, @LAN, @Phien;
    ELSE EXEC dbo.SP_DocBaiThi @MASV, @MAMH, @LAN;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_LuuTienDoThi
    @MASV nchar(8), @MAMH nchar(5), @LAN smallint,
    @THUTU int, @CAUTRALOI nvarchar(1), @CAUDANGXEM int, @PHIEN uniqueidentifier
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
        EXEC dbo.SP_CapNhatThoiGianThi @MASV, @MAMH, @LAN, @PHIEN;
        DECLARE @SoCau int, @ConLai bigint, @Ngay date;
        SELECT @SoCau = SOCAUTHI, @ConLai = CONVERT(bigint, THOIGIAN) * 60000 - THOIGIANDATHI_MS, @Ngay = NGAYTHI
        FROM dbo.TRANGTHAITHI WHERE MASV = @MASV AND MAMH = @MAMH AND LAN = @LAN;
        IF @ConLai <= 0 OR @Ngay <> CONVERT(date, DATEADD(hour, 7, SYSUTCDATETIME()))
        BEGIN
            COMMIT;
            THROW 50003, N'Bài thi đã hết thời gian hoặc đã qua ngày thi.', 1;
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
    @MASV nchar(8), @MAMH nchar(5), @LAN smallint, @PHIEN uniqueidentifier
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
        EXEC dbo.SP_CapNhatThoiGianThi @MASV, @MAMH, @LAN, @PHIEN;
        SELECT @ConLai = CASE WHEN NGAYTHI <> CONVERT(date, DATEADD(hour, 7, SYSUTCDATETIME())) THEN 0
            ELSE CONVERT(bigint, THOIGIAN) * 60000 - THOIGIANDATHI_MS END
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
    @MASV nchar(8), @MAMH nchar(5), @LAN smallint, @PHIEN uniqueidentifier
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
        EXEC dbo.SP_CapNhatThoiGianThi @MASV, @MAMH, @LAN, @PHIEN;
        UPDATE dbo.TRANGTHAITHI SET CAPNHATCUOI = NULL
        WHERE MASV = @MASV AND MAMH = @MAMH AND LAN = @LAN;
        COMMIT;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK;
        THROW;
    END CATCH;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_LayBaiThiDangDo @MASV nchar(8)
AS
BEGIN
    SET NOCOUNT ON;
    SELECT t.MAMH, mh.TENMH, t.NGAYTHI, t.LAN, t.TRINHDO, t.SOCAUTHI, t.THOIGIAN
    FROM dbo.TRANGTHAITHI t JOIN dbo.MONHOC mh ON mh.MAMH = t.MAMH WHERE t.MASV = @MASV;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_LayCaThiSinhVien
    @MASV nchar(8), @MAMH nchar(5) = NULL, @NGAYTHI date = NULL, @LAN smallint = NULL
AS
BEGIN
    SET NOCOUNT ON;
    DECLARE @HomNay date = CONVERT(date, DATEADD(hour, 7, SYSUTCDATETIME()));
    WITH CaThi AS (
        SELECT dk.MAMH, mh.TENMH, CONVERT(date, dk.NGAYTHI) AS NGAYTHI, dk.LAN, dk.TRINHDO, dk.SOCAUTHI, dk.THOIGIAN
        FROM dbo.SINHVIEN sv JOIN dbo.GIAOVIEN_DANGKY dk ON dk.MALOP = sv.MALOP
        JOIN dbo.MONHOC mh ON mh.MAMH = dk.MAMH
        WHERE sv.MASV = @MASV AND dk.NGAYTHI >= @HomNay
            AND NOT EXISTS (SELECT 1 FROM dbo.BANGDIEM bd WHERE bd.MASV = @MASV AND bd.MAMH = dk.MAMH AND bd.LAN = dk.LAN)
            AND NOT EXISTS (SELECT 1 FROM dbo.TRANGTHAITHI t WHERE t.MASV = @MASV AND t.MAMH = dk.MAMH AND t.LAN = dk.LAN)
        UNION ALL
        SELECT t.MAMH, mh.TENMH, t.NGAYTHI, t.LAN, t.TRINHDO, t.SOCAUTHI, t.THOIGIAN
        FROM dbo.TRANGTHAITHI t JOIN dbo.MONHOC mh ON mh.MAMH = t.MAMH WHERE t.MASV = @MASV
    )
    SELECT RTRIM(MAMH) AS MAMH, TENMH, NGAYTHI, LAN, RTRIM(TRINHDO) AS TRINHDO, SOCAUTHI, THOIGIAN
    FROM CaThi WHERE (@MAMH IS NULL OR MAMH = @MAMH) AND (@NGAYTHI IS NULL OR NGAYTHI = @NGAYTHI)
        AND (@LAN IS NULL OR LAN = @LAN) ORDER BY NGAYTHI, TENMH, LAN;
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
    GRANT EXECUTE ON dbo.SP_LayBaiThiDangDo TO sv;
    GRANT EXECUTE ON dbo.SP_LayCaThiSinhVien TO sv;
END;
IF CERT_ID(N'TTN_QuanLyTaiKhoanGV_Cert') IS NOT NULL
    ADD SIGNATURE TO OBJECT::dbo.SP_DoiMatKhauQuanLy BY CERTIFICATE [TTN_QuanLyTaiKhoanGV_Cert];
GRANT EXECUTE ON dbo.SP_DoiMatKhauQuanLy TO [GiaoVien];
GO

-- Đồng bộ SP quản lý với bảng trạng thái một dòng/bài.
CREATE OR ALTER PROCEDURE [dbo].[SP_DemCauHoiThi]
    @MaMH nvarchar(5), @TrinhDo char(1)
AS
BEGIN
    SET NOCOUNT ON;
    -- Đề A lấy 70% A và 30% B; đề B lấy 70% B và 30% C.
    SELECT COUNT(CASE WHEN TRINHDO = @TrinhDo THEN 1 END) AS CUNGTRINHDO,
           COUNT(CASE WHEN (@TrinhDo = 'A' AND TRINHDO = 'B')
                OR (@TrinhDo = 'B' AND TRINHDO = 'C') THEN 1 END) AS THAPHON
    FROM dbo.BODE
    WHERE MAMH = @MaMH AND DAP_AN IN ('A', 'B', 'C', 'D')
      AND NOIDUNG IS NOT NULL AND A IS NOT NULL AND B IS NOT NULL AND C IS NOT NULL AND D IS NOT NULL;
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
    IF @ThaoTac IS NULL OR @ThaoTac NOT IN ('I', 'U', 'D', 'R')
        THROW 51100, N'Thao tác không hợp lệ.', 1;
    DECLARE @MaGV sysname = USER_NAME();
    DECLARE @HomNay date = CONVERT(date, DATEADD(hour, 7, SYSUTCDATETIME()));
    IF NOT EXISTS (SELECT 1 FROM dbo.GIAOVIEN WHERE MAGV = @MaGV)
        THROW 51105, N'Không xác định được giáo viên đăng nhập.', 1;
    DECLARE @Dong dbo.DongCaThiChoGhi;
    DECLARE @Lenh char(1) = @ThaoTac, @MaLichSu bigint, @DuLieu nvarchar(max), @Sau nvarchar(max);
    BEGIN TRY
        BEGIN TRANSACTION;
        EXEC dbo.SP_KhoaGhiQuanLy;
        IF @ThaoTac = 'R'
        BEGIN
            EXEC dbo.SP_DocLanPhucHoiQuanLy 'CATHI', N'',
                @MaLichSu OUTPUT, @Lenh OUTPUT, @DuLieu OUTPUT, @Sau OUTPUT;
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
        IF @ThaoTac = 'R'
            UPDATE dbo.LichSuQuanLy SET DaPhucHoi = 1 WHERE Ma = @MaLichSu;
        ELSE
        BEGIN
            IF @Lenh = 'D'
                SET @Sau = N'[]';
            ELSE
                SET @Sau = ISNULL((
                    SELECT dk.* FROM dbo.GIAOVIEN_DANGKY dk
                    JOIN @Dong d ON d.MALOP = dk.MALOP AND d.MAMH = dk.MAMH AND d.LAN = dk.LAN
                    ORDER BY dk.MALOP, dk.MAMH, dk.LAN FOR JSON PATH, INCLUDE_NULL_VALUES
                ), N'[]');
            INSERT dbo.LichSuQuanLy (TaiKhoan, Nhom, PhamVi, ThaoTac, Truoc, Sau)
            VALUES (SUSER_SID(ORIGINAL_LOGIN()), 'CATHI', N'', @ThaoTac, @Truoc, @Sau);
        END;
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
    IF @ThaoTac IS NULL OR @ThaoTac NOT IN ('I', 'U', 'D', 'R')
        THROW 51100, N'Thao tác không hợp lệ.', 1;

    DECLARE @Dong dbo.DongSinhVienChoGhi;
    DECLARE @Lenh char(1) = @ThaoTac, @MaLichSu bigint, @DuLieu nvarchar(max), @Sau nvarchar(max);
    BEGIN TRY
        BEGIN TRANSACTION;
        EXEC dbo.SP_KhoaGhiQuanLy;

        IF @ThaoTac = 'R'
        BEGIN
            EXEC dbo.SP_DocLanPhucHoiQuanLy 'SINHVIEN', @MaLop,
                @MaLichSu OUTPUT, @Lenh OUTPUT, @DuLieu OUTPUT, @Sau OUTPUT;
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

        IF @ThaoTac = 'R'
            UPDATE dbo.LichSuQuanLy SET DaPhucHoi = 1 WHERE Ma = @MaLichSu;
        ELSE
        BEGIN
            IF @Lenh = 'D'
                SET @Sau = N'[]';
            ELSE
                SET @Sau = ISNULL((
                    SELECT sv.* FROM dbo.SINHVIEN sv JOIN @Dong d ON d.MASV = sv.MASV
                    ORDER BY sv.MASV FOR JSON PATH, INCLUDE_NULL_VALUES
                ), N'[]');
            INSERT dbo.LichSuQuanLy (TaiKhoan, Nhom, PhamVi, ThaoTac, Truoc, Sau)
            VALUES (SUSER_SID(ORIGINAL_LOGIN()), 'SINHVIEN', COALESCE(@MaLop, N''), @ThaoTac, @Truoc, @Sau);
        END;
        COMMIT;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK;
        THROW;
    END CATCH;
END;
GO
