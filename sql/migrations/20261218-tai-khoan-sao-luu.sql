-- Chạy bằng sqlcmd -b sau migration sao lưu và cài chứng thư quản lý tài khoản.
USE THITRACNGHIEM;
SET XACT_ABORT ON;
BEGIN TRANSACTION;
DECLARE @Cert varbinary(max) = CERTENCODED(CERT_ID('TTN_QuanLyTaiKhoanGV_Cert'));
IF @Cert IS NULL THROW 51125, N'Thiếu chứng thư quản lý tài khoản.', 1;
DECLARE @Lenh nvarchar(max);
SELECT l.name AS TenLogin, l.sid INTO #GiaoVien
FROM sys.database_principals p
JOIN sys.database_role_members r ON p.principal_id = r.member_principal_id
JOIN sys.sql_logins l ON l.sid = p.sid
JOIN dbo.GIAOVIEN gv ON gv.MAGV = p.name
WHERE r.role_principal_id = USER_ID('GiaoVien');
DECLARE @Login sysname, @Sid varbinary(85), @TenUser sysname;

USE [master];
IF DATABASE_PRINCIPAL_ID('GiaoVien') IS NULL THROW 51125, N'Thiếu role GiaoVien trong master.', 1;
IF CERT_ID('TTN_QuanLyTaiKhoanGV_Cert') IS NULL
BEGIN
    SET @Lenh = N'CREATE CERTIFICATE TTN_QuanLyTaiKhoanGV_Cert FROM BINARY = ' + CONVERT(nvarchar(max), @Cert, 1);
    EXEC sys.sp_executesql @Lenh;
END;
IF CERTENCODED(CERT_ID('TTN_QuanLyTaiKhoanGV_Cert')) <> @Cert
    THROW 51125, N'Chứng thư không khớp.', 1;
IF USER_ID('TTN_QuanLyTaiKhoanGV_CertUser') IS NULL
    CREATE USER TTN_QuanLyTaiKhoanGV_CertUser FROM CERTIFICATE TTN_QuanLyTaiKhoanGV_Cert;
GRANT ALTER ANY USER TO TTN_QuanLyTaiKhoanGV_CertUser;
GRANT ALTER ON ROLE::GiaoVien TO TTN_QuanLyTaiKhoanGV_CertUser;

-- Ghép theo SID để giữ nguyên user đã có dù tên user khác login.
DECLARE ds CURSOR LOCAL FAST_FORWARD FOR SELECT TenLogin, sid FROM #GiaoVien;
OPEN ds;
FETCH NEXT FROM ds INTO @Login, @Sid;
WHILE @@FETCH_STATUS = 0
BEGIN
    SET @TenUser = (SELECT name FROM sys.database_principals WHERE sid = @Sid AND type = 'S' AND principal_id > 4);
    IF @TenUser IS NULL
    BEGIN
        SET @TenUser = @Login;
        SET @Lenh = N'CREATE USER ' + QUOTENAME(@TenUser) + N' FOR LOGIN ' + QUOTENAME(@Login);
        EXEC sys.sp_executesql @Lenh;
    END;
    IF NOT EXISTS (SELECT 1 FROM sys.database_role_members WHERE role_principal_id = USER_ID('GiaoVien')
                   AND member_principal_id = USER_ID(@TenUser))
    BEGIN
        SET @Lenh = N'ALTER ROLE [GiaoVien] ADD MEMBER ' + QUOTENAME(@TenUser);
        EXEC sys.sp_executesql @Lenh;
    END;
    FETCH NEXT FROM ds INTO @Login, @Sid;
END;
CLOSE ds;
DEALLOCATE ds;

USE [msdb];
IF DATABASE_PRINCIPAL_ID('GiaoVien') IS NULL THROW 51125, N'Thiếu role GiaoVien trong msdb.', 1;
IF CERT_ID('TTN_QuanLyTaiKhoanGV_Cert') IS NULL
BEGIN
    SET @Lenh = N'CREATE CERTIFICATE TTN_QuanLyTaiKhoanGV_Cert FROM BINARY = ' + CONVERT(nvarchar(max), @Cert, 1);
    EXEC sys.sp_executesql @Lenh;
END;
IF CERTENCODED(CERT_ID('TTN_QuanLyTaiKhoanGV_Cert')) <> @Cert
    THROW 51125, N'Chứng thư không khớp.', 1;
IF USER_ID('TTN_QuanLyTaiKhoanGV_CertUser') IS NULL
    CREATE USER TTN_QuanLyTaiKhoanGV_CertUser FROM CERTIFICATE TTN_QuanLyTaiKhoanGV_Cert;
GRANT ALTER ANY USER TO TTN_QuanLyTaiKhoanGV_CertUser;
GRANT ALTER ON ROLE::GiaoVien TO TTN_QuanLyTaiKhoanGV_CertUser;

-- Ghép theo SID để giữ nguyên user đã có dù tên user khác login.
DECLARE ds CURSOR LOCAL FAST_FORWARD FOR SELECT TenLogin, sid FROM #GiaoVien;
OPEN ds;
FETCH NEXT FROM ds INTO @Login, @Sid;
WHILE @@FETCH_STATUS = 0
BEGIN
    SET @TenUser = (SELECT name FROM sys.database_principals WHERE sid = @Sid AND type = 'S' AND principal_id > 4);
    IF @TenUser IS NULL
    BEGIN
        SET @TenUser = @Login;
        SET @Lenh = N'CREATE USER ' + QUOTENAME(@TenUser) + N' FOR LOGIN ' + QUOTENAME(@Login);
        EXEC sys.sp_executesql @Lenh;
    END;
    IF NOT EXISTS (SELECT 1 FROM sys.database_role_members WHERE role_principal_id = USER_ID('GiaoVien')
                   AND member_principal_id = USER_ID(@TenUser))
    BEGIN
        SET @Lenh = N'ALTER ROLE [GiaoVien] ADD MEMBER ' + QUOTENAME(@TenUser);
        EXEC sys.sp_executesql @Lenh;
    END;
    FETCH NEXT FROM ds INTO @Login, @Sid;
END;
CLOSE ds;
DEALLOCATE ds;
DROP TABLE #GiaoVien;
USE THITRACNGHIEM;
GO

CREATE OR ALTER PROCEDURE dbo.SP_TaoTaiKhoanQuanLy
    @MaGV nvarchar(8), @Login nvarchar(4000), @MatKhau nvarchar(4000)
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;
    SET @Login = TRIM(@Login);
    IF @Login IS NULL OR DATALENGTH(@Login) NOT BETWEEN 2 AND 256
        OR @MatKhau IS NULL OR DATALENGTH(@MatKhau) NOT BETWEEN 2 AND 256
        THROW 51111, N'Tên đăng nhập hoặc mật khẩu không hợp lệ.', 1;

    BEGIN TRY
        BEGIN TRAN;
        IF NOT EXISTS (SELECT 1 FROM dbo.GIAOVIEN WITH (UPDLOCK, HOLDLOCK) WHERE MAGV = @MaGV)
            THROW 51103, N'Giáo viên không còn tồn tại.', 1;
        IF DATABASE_PRINCIPAL_ID(@MaGV) IS NOT NULL OR SUSER_ID(@Login) IS NOT NULL
            THROW 51104, N'Giáo viên đã có tài khoản hoặc tên đăng nhập đã tồn tại.', 1;

        DECLARE @Lenh nvarchar(max) = N'CREATE LOGIN ' + QUOTENAME(@Login)
            + N' WITH PASSWORD = N' + QUOTENAME(@MatKhau, '''') + N', CHECK_POLICY = ON;';
        EXEC sys.sp_executesql @Lenh;

        SET @Lenh = N'CREATE USER ' + QUOTENAME(@MaGV) + N' FOR LOGIN ' + QUOTENAME(@Login) + N';'
            + N'ALTER ROLE [GiaoVien] ADD MEMBER ' + QUOTENAME(@MaGV) + N';';
        EXEC sys.sp_executesql @Lenh;
        SET @Lenh = N'CREATE USER ' + QUOTENAME(@Login) + N' FOR LOGIN ' + QUOTENAME(@Login) + N';'
            + N'ALTER ROLE [GiaoVien] ADD MEMBER ' + QUOTENAME(@Login) + N';';
        EXEC master.sys.sp_executesql @Lenh;
        EXEC msdb.sys.sp_executesql @Lenh;
        COMMIT;
    END TRY
    BEGIN CATCH
        IF @@TRANCOUNT > 0 ROLLBACK;
        THROW;
    END CATCH;
END;
GO

CREATE OR ALTER PROCEDURE dbo.SP_XoaTaiKhoanGiaoVien
    @MaGV nvarchar(8), @SidTaiKhoan varbinary(85)
AS
BEGIN
    SET NOCOUNT ON;
    SET XACT_ABORT ON;

    BEGIN TRY
        BEGIN TRAN;

        -- Dùng cùng khóa bản ghi với SP tạo tài khoản để tránh thao tác đồng thời.
        IF NOT EXISTS (SELECT 1 FROM dbo.GIAOVIEN WITH (UPDLOCK, HOLDLOCK) WHERE MAGV = @MaGV)
            THROW 51103, N'Giáo viên không còn tồn tại.', 1;

        DECLARE @UserId int, @Login sysname, @LoginId int, @LoginSid varbinary(85);
        SELECT @UserId = p.principal_id, @Login = l.name, @LoginId = l.principal_id, @LoginSid = p.sid
        FROM sys.database_principals p
        JOIN sys.database_role_members m ON m.member_principal_id = p.principal_id
        LEFT JOIN sys.sql_logins l ON l.sid = p.sid
        WHERE p.name = @MaGV AND p.sid = @SidTaiKhoan AND p.type = 'S' AND p.authentication_type = 1
            AND m.role_principal_id = DATABASE_PRINCIPAL_ID(N'GiaoVien');

        IF @UserId IS NULL
            THROW 51112, N'Tài khoản đã thay đổi hoặc không tồn tại. Hãy bấm Làm mới.', 1;
        IF @LoginSid = SUSER_SID()
            THROW 51117, N'Hãy đăng nhập bằng tài khoản giáo viên khác để xóa tài khoản đang dùng.', 1;

        IF EXISTS (SELECT 1 FROM sys.server_role_members WHERE member_principal_id = @LoginId)
            OR EXISTS (
                SELECT 1 FROM sys.server_permissions
                WHERE grantee_principal_id = @LoginId AND state IN ('G', 'W')
                  AND (class <> 100 OR permission_name <> N'CONNECT SQL' OR state = 'W')
            )
            OR EXISTS (SELECT 1 FROM sys.databases WHERE owner_sid = @LoginSid)
            OR EXISTS (
                SELECT 1 FROM sys.database_role_members
                WHERE member_principal_id = @UserId
                  AND role_principal_id <> DATABASE_PRINCIPAL_ID(N'GiaoVien')
            )
            OR EXISTS (
                SELECT 1 FROM sys.database_permissions
                WHERE grantee_principal_id = @UserId AND state IN ('G', 'W')
                  AND (class <> 0 OR permission_name <> N'CONNECT' OR state = 'W')
            )
            THROW 51114, N'Tài khoản này phải do quản trị viên SQL Server xóa.', 1;

        DECLARE @Lenh nvarchar(max);
        DECLARE @TenUser sysname;

        SET @TenUser = (SELECT name FROM master.sys.database_principals
                        WHERE sid = @LoginSid AND type = 'S' AND principal_id > 4);
        IF @TenUser IS NOT NULL
        BEGIN
            IF EXISTS (SELECT 1 FROM master.sys.database_principals u
                JOIN master.sys.database_role_members m ON m.member_principal_id = u.principal_id
                JOIN master.sys.database_principals r ON r.principal_id = m.role_principal_id
                WHERE u.sid = @LoginSid AND r.name <> 'GiaoVien')
                OR EXISTS (SELECT 1 FROM master.sys.database_permissions p
                JOIN master.sys.database_principals u ON u.principal_id = p.grantee_principal_id
                WHERE u.sid = @LoginSid AND (p.permission_name <> 'CONNECT' OR p.state <> 'G'))
                THROW 51114, N'Tài khoản có quyền riêng trong master. Hãy liên hệ quản trị viên.', 1;
            SET @Lenh = N'DROP USER ' + QUOTENAME(@TenUser);
            EXEC master.sys.sp_executesql @Lenh;
        END;

        SET @TenUser = (SELECT name FROM msdb.sys.database_principals
                        WHERE sid = @LoginSid AND type = 'S' AND principal_id > 4);
        IF @TenUser IS NOT NULL
        BEGIN
            IF EXISTS (SELECT 1 FROM msdb.sys.database_principals u
                JOIN msdb.sys.database_role_members m ON m.member_principal_id = u.principal_id
                JOIN msdb.sys.database_principals r ON r.principal_id = m.role_principal_id
                WHERE u.sid = @LoginSid AND r.name <> 'GiaoVien')
                OR EXISTS (SELECT 1 FROM msdb.sys.database_permissions p
                JOIN msdb.sys.database_principals u ON u.principal_id = p.grantee_principal_id
                WHERE u.sid = @LoginSid AND (p.permission_name <> 'CONNECT' OR p.state <> 'G'))
                THROW 51114, N'Tài khoản có quyền riêng trong msdb. Hãy liên hệ quản trị viên.', 1;
            SET @Lenh = N'DROP USER ' + QUOTENAME(@TenUser);
            EXEC msdb.sys.sp_executesql @Lenh;
        END;
        SET @Lenh = N'DROP USER ' + QUOTENAME(@MaGV) + N';';
        IF @Login IS NOT NULL
            SET @Lenh = @Lenh + N'DROP LOGIN ' + QUOTENAME(@Login) + N';';
        EXEC sys.sp_executesql @Lenh;

        COMMIT;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK;
        THROW;
    END CATCH;
END;
GO

ADD SIGNATURE TO dbo.SP_TaoTaiKhoanQuanLy BY CERTIFICATE TTN_QuanLyTaiKhoanGV_Cert;
ADD SIGNATURE TO dbo.SP_XoaTaiKhoanGiaoVien BY CERTIFICATE TTN_QuanLyTaiKhoanGV_Cert;
GO

CREATE OR ALTER PROCEDURE dbo.SP_LayLichSuSaoLuu
    @tep nvarchar(260) = N'C:\SQLBackup\THITRACNGHIEM.bak'
AS
BEGIN
    SET NOCOUNT ON;

    SELECT s.backup_set_uuid, s.position, s.backup_finish_date,
        CASE WHEN gv.MAGV IS NULL THEN COALESCE(s.user_name, N'Không rõ')
             ELSE CONCAT(RTRIM(gv.MAGV), N' - ', RTRIM(gv.HO), N' ', RTRIM(gv.TEN)) END AS nguoi_sao_luu
    FROM msdb.dbo.backupset AS s
    JOIN msdb.dbo.backupmediafamily AS f ON f.media_set_id = s.media_set_id
    LEFT JOIN sys.server_principals l ON l.name = s.user_name COLLATE DATABASE_DEFAULT AND l.create_date <= s.backup_start_date
    LEFT JOIN sys.database_principals p ON p.sid = l.sid AND p.type = 'S' AND p.create_date <= s.backup_start_date
    LEFT JOIN dbo.GIAOVIEN gv ON gv.MAGV = p.name
    WHERE s.database_name = N'THITRACNGHIEM'
      AND s.type = 'D'
      AND f.physical_device_name = @tep
    ORDER BY s.backup_finish_date DESC, s.backup_set_id DESC;
END;
GO

ADD SIGNATURE TO dbo.SP_LayLichSuSaoLuu BY CERTIFICATE TTN_QuanLyTaiKhoanGV_Cert;
COMMIT;
GO
