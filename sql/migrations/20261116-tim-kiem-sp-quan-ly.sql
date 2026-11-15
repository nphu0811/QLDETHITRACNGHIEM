USE [THITRACNGHIEM];
GO
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
GO

-- 1. Giữ nguyên bộ SP_Lay... như ban đầu (tải toàn bộ danh sách).
CREATE OR ALTER PROCEDURE dbo.SP_LayMonHoc
AS
BEGIN
    SET NOCOUNT ON;

    SELECT
        RTRIM(MAMH) AS MAMH,
        TENMH
    FROM dbo.MONHOC
    ORDER BY TENMH;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_LayLopQuanLy
AS
BEGIN
    SET NOCOUNT ON;
    SELECT RTRIM(MALOP) AS MALOP, TENLOP FROM dbo.LOP ORDER BY MALOP;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_LaySinhVienQuanLy
    @MaLop nvarchar(15)
AS
BEGIN
    SET NOCOUNT ON;
    SELECT RTRIM(MASV) AS MASV, HO, TEN, NGAYSINH, DIACHI, RTRIM(MALOP) AS MALOP
    FROM dbo.SINHVIEN
    WHERE MALOP = @MaLop
    ORDER BY MASV;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_LayGiaoVienQuanLy
AS
BEGIN
    SET NOCOUNT ON;
    SELECT RTRIM(MAGV) AS MAGV, HO, TEN, RTRIM(SODTLL) AS SODTLL, DIACHI
    FROM dbo.GIAOVIEN ORDER BY TEN, HO, MAGV;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_LayBoDeQuanLy
AS
BEGIN
    SET NOCOUNT ON;
    SELECT CAUHOI, RTRIM(MAMH) AS MAMH, TRINHDO, NOIDUNG, A, B, C, D, DAP_AN, RTRIM(MAGV) AS MAGV
    FROM dbo.BODE ORDER BY CAUHOI;
END;
GO

-- 2. Bộ SP_Tim... riêng dùng SELECT ... LIKE cho chức năng tìm kiếm trên 4 form quản lý.
CREATE OR ALTER PROCEDURE dbo.SP_TimMonHoc
    @TuKhoa nvarchar(500)
AS
BEGIN
    SET NOCOUNT ON;

    DECLARE @Mau nvarchar(1024) = NULL;
    SET @TuKhoa = NULLIF(LTRIM(RTRIM(@TuKhoa)), N'');
    IF @TuKhoa IS NOT NULL
        SET @Mau = N'%' + REPLACE(REPLACE(REPLACE(REPLACE(@TuKhoa, N'\', N'\\'), N'%', N'\%'), N'_', N'\_'), N'[', N'\[') + N'%';

    SELECT
        RTRIM(MAMH) AS MAMH,
        TENMH
    FROM dbo.MONHOC
    WHERE @Mau IS NULL
       OR RTRIM(MAMH) LIKE @Mau ESCAPE N'\'
       OR TENMH LIKE @Mau ESCAPE N'\'
    ORDER BY TENMH;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_TimLopQuanLy
    @TuKhoa nvarchar(500)
AS
BEGIN
    SET NOCOUNT ON;

    DECLARE @Mau nvarchar(1024) = NULL;
    SET @TuKhoa = NULLIF(LTRIM(RTRIM(@TuKhoa)), N'');
    IF @TuKhoa IS NOT NULL
        SET @Mau = N'%' + REPLACE(REPLACE(REPLACE(REPLACE(@TuKhoa, N'\', N'\\'), N'%', N'\%'), N'_', N'\_'), N'[', N'\[') + N'%';

    SELECT RTRIM(MALOP) AS MALOP, TENLOP
    FROM dbo.LOP
    WHERE @Mau IS NULL
       OR RTRIM(MALOP) LIKE @Mau ESCAPE N'\'
       OR TENLOP LIKE @Mau ESCAPE N'\'
    ORDER BY MALOP;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_TimSinhVienQuanLy
    @MaLop nvarchar(15),
    @TuKhoa nvarchar(500)
AS
BEGIN
    SET NOCOUNT ON;

    DECLARE @Mau nvarchar(1024) = NULL;
    SET @TuKhoa = NULLIF(LTRIM(RTRIM(@TuKhoa)), N'');
    IF @TuKhoa IS NOT NULL
        SET @Mau = N'%' + REPLACE(REPLACE(REPLACE(REPLACE(@TuKhoa, N'\', N'\\'), N'%', N'\%'), N'_', N'\_'), N'[', N'\[') + N'%';

    SELECT RTRIM(MASV) AS MASV, HO, TEN, NGAYSINH, DIACHI, RTRIM(MALOP) AS MALOP
    FROM dbo.SINHVIEN
    WHERE MALOP = @MaLop
      AND (
          @Mau IS NULL
          OR RTRIM(MASV) LIKE @Mau ESCAPE N'\'
          OR HO LIKE @Mau ESCAPE N'\'
          OR TEN LIKE @Mau ESCAPE N'\'
          OR (ISNULL(HO, N'') + N' ' + ISNULL(TEN, N'')) LIKE @Mau ESCAPE N'\'
          OR ISNULL(DIACHI, N'') LIKE @Mau ESCAPE N'\'
      )
    ORDER BY MASV;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_TimGiaoVienQuanLy
    @TuKhoa nvarchar(500)
AS
BEGIN
    SET NOCOUNT ON;

    DECLARE @Mau nvarchar(1024) = NULL;
    SET @TuKhoa = NULLIF(LTRIM(RTRIM(@TuKhoa)), N'');
    IF @TuKhoa IS NOT NULL
        SET @Mau = N'%' + REPLACE(REPLACE(REPLACE(REPLACE(@TuKhoa, N'\', N'\\'), N'%', N'\%'), N'_', N'\_'), N'[', N'\[') + N'%';

    SELECT RTRIM(MAGV) AS MAGV, HO, TEN, RTRIM(SODTLL) AS SODTLL, DIACHI
    FROM dbo.GIAOVIEN
    WHERE @Mau IS NULL
       OR RTRIM(MAGV) LIKE @Mau ESCAPE N'\'
       OR HO LIKE @Mau ESCAPE N'\'
       OR TEN LIKE @Mau ESCAPE N'\'
       OR (ISNULL(HO, N'') + N' ' + ISNULL(TEN, N'')) LIKE @Mau ESCAPE N'\'
       OR RTRIM(ISNULL(SODTLL, N'')) LIKE @Mau ESCAPE N'\'
       OR ISNULL(DIACHI, N'') LIKE @Mau ESCAPE N'\'
    ORDER BY TEN, HO, MAGV;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_TimBoDeQuanLy
    @TuKhoa nvarchar(500)
AS
BEGIN
    SET NOCOUNT ON;

    DECLARE @Mau nvarchar(1024) = NULL;
    SET @TuKhoa = NULLIF(LTRIM(RTRIM(@TuKhoa)), N'');
    IF @TuKhoa IS NOT NULL
        SET @Mau = N'%' + REPLACE(REPLACE(REPLACE(REPLACE(@TuKhoa, N'\', N'\\'), N'%', N'\%'), N'_', N'\_'), N'[', N'\[') + N'%';

    SELECT CAUHOI, RTRIM(MAMH) AS MAMH, TRINHDO, NOIDUNG, A, B, C, D, DAP_AN, RTRIM(MAGV) AS MAGV
    FROM dbo.BODE
    WHERE @Mau IS NULL
       OR CONVERT(nvarchar(20), CAUHOI) LIKE @Mau ESCAPE N'\'
       OR RTRIM(MAMH) LIKE @Mau ESCAPE N'\'
       OR NOIDUNG LIKE @Mau ESCAPE N'\'
       OR RTRIM(ISNULL(MAGV, N'')) LIKE @Mau ESCAPE N'\'
    ORDER BY CAUHOI;
END;
GO

IF DATABASE_PRINCIPAL_ID(N'GiaoVien') IS NOT NULL
BEGIN
    GRANT EXECUTE ON OBJECT::dbo.SP_LayMonHoc TO [GiaoVien];
    GRANT EXECUTE ON OBJECT::dbo.SP_LayLopQuanLy TO [GiaoVien];
    GRANT EXECUTE ON OBJECT::dbo.SP_LaySinhVienQuanLy TO [GiaoVien];
    GRANT EXECUTE ON OBJECT::dbo.SP_LayGiaoVienQuanLy TO [GiaoVien];
    GRANT EXECUTE ON OBJECT::dbo.SP_LayBoDeQuanLy TO [GiaoVien];

    GRANT EXECUTE ON OBJECT::dbo.SP_TimMonHoc TO [GiaoVien];
    GRANT EXECUTE ON OBJECT::dbo.SP_TimLopQuanLy TO [GiaoVien];
    GRANT EXECUTE ON OBJECT::dbo.SP_TimSinhVienQuanLy TO [GiaoVien];
    GRANT EXECUTE ON OBJECT::dbo.SP_TimGiaoVienQuanLy TO [GiaoVien];
    GRANT EXECUTE ON OBJECT::dbo.SP_TimBoDeQuanLy TO [GiaoVien];
END;
GO

IF DATABASE_PRINCIPAL_ID(N'sv') IS NOT NULL
BEGIN
    GRANT EXECUTE ON OBJECT::dbo.SP_LayMonHoc TO [sv];
END;
GO
