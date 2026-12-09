-- Xóa SP lấy tài khoản giáo viên cũ; ứng dụng dùng SP_LayTatCaGiaoVienTaiKhoan.
-- Chỉ xóa dbo.SP_LayTaiKhoanGiaoVien. Có thể chạy lại.
SET NOCOUNT ON;
SET XACT_ABORT ON;

IF DB_NAME() <> N'THITRACNGHIEM'
    THROW 51209, N'Chọn database THITRACNGHIEM trước khi chạy.', 1;

IF OBJECT_ID(N'dbo.SP_LayTaiKhoanGiaoVien', N'P') IS NULL
BEGIN
    PRINT N'SP_LayTaiKhoanGiaoVien đã được xóa.';
    RETURN;
END;

BEGIN TRY
    BEGIN TRANSACTION;

    IF EXISTS (
        SELECT 1 FROM sys.sql_expression_dependencies
        WHERE referenced_id = OBJECT_ID(N'dbo.SP_LayTaiKhoanGiaoVien', N'P')
    )
        THROW 51210, N'Vẫn còn đối tượng SQL phụ thuộc SP_LayTaiKhoanGiaoVien.', 1;

    IF EXISTS (
        SELECT 1 FROM sys.sql_modules
        WHERE object_id <> OBJECT_ID(N'dbo.SP_LayTaiKhoanGiaoVien', N'P')
          AND definition LIKE N'%SP_LayTaiKhoanGiaoVien%'
    )
        THROW 51211, N'Vẫn còn module SQL tham chiếu SP_LayTaiKhoanGiaoVien.', 1;

    DROP PROCEDURE dbo.SP_LayTaiKhoanGiaoVien;

    COMMIT;
    PRINT N'Đã xóa dbo.SP_LayTaiKhoanGiaoVien.';
END TRY
BEGIN CATCH
    IF XACT_STATE() <> 0 ROLLBACK;
    THROW;
END CATCH;
