param(
    [string]$Server = 'lpc:.\SQLEXPRESS',
    [string]$JdbcServer = 'localhost:1433'
)
$ErrorActionPreference = 'Stop'
$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
Push-Location $projectRoot
$createdDatabase = $false
$backupFile = 'C:\SQLBackup\THITRACNGHIEM-verify-' + [Guid]::NewGuid().ToString('N') + '.bak'
function RunSql([string]$Database, [string]$Query) {
    $result = & sqlcmd -S $Server -E -C -b -l 5 -t 60 -d $Database -h -1 -W -Q $Query
    if ($LASTEXITCODE -ne 0) { throw "SQL failed on $Database" }
    return $result
}
try {
    $exists = (RunSql 'master' "SET NOCOUNT ON; SELECT COUNT(*) FROM sys.databases WHERE name=N'THITRACNGHIEM_VERIFY';" | Out-String).Trim()
    if ($exists -ne '0') { throw 'THITRACNGHIEM_VERIFY already exists. Refusing to overwrite it.' }
    $dataDirectory = (RunSql 'master' "SET NOCOUNT ON; SELECT CONVERT(nvarchar(260),SERVERPROPERTY('InstanceDefaultDataPath'));" | Out-String).Trim()
    $dataFile = ($dataDirectory + 'THITRACNGHIEM_VERIFY.mdf').Replace("'", "''")
    $logFile = ($dataDirectory + 'THITRACNGHIEM_VERIFY_log.ldf').Replace("'", "''")
    RunSql 'master' ("BACKUP DATABASE [THITRACNGHIEM] TO DISK=N'" + $backupFile + "' WITH COPY_ONLY,CHECKSUM,INIT;")
    $restoreQuery = "RESTORE DATABASE [THITRACNGHIEM_VERIFY] FROM DISK=N'" + $backupFile + "' WITH MOVE N'THITRACNGHIEM' TO N'" + $dataFile + "', MOVE N'THITRACNGHIEM_log' TO N'" + $logFile + "', CHECKSUM;"
    RunSql 'master' $restoreQuery
    $createdDatabase = $true
    RunSql 'master' 'ALTER DATABASE [THITRACNGHIEM_VERIFY] SET AUTO_CLOSE OFF;'
    $hasElapsed = (RunSql 'THITRACNGHIEM_VERIFY' "SET NOCOUNT ON; SELECT CASE WHEN COL_LENGTH(N'dbo.TRANGTHAITHI',N'THOIGIANDATHI_MS') IS NULL THEN 0 ELSE 1 END;" | Out-String).Trim()
    $scripts = @()
    if ($hasElapsed -eq '0') { $scripts += 'sql/migrations/20261204-dong-bo-bai-thi.sql' }
    $scripts += @('sql/migrations/20261204-tiep-tuc-bai-thi-qua-ngay.sql','sql/tests/tao-fixture-bai-thi.sql')
    foreach ($script in $scripts) {
        & sqlcmd -S $Server -E -C -b -l 5 -t 30 -d THITRACNGHIEM_VERIFY -f 65001 -i $script
        if ($LASTEXITCODE -ne 0) { throw "Failed: $script" }
    }
    New-Item -ItemType Directory -Path target -Force | Out-Null
    & sqlcmd -S $Server -E -C -b -l 5 -t 30 -d THITRACNGHIEM_VERIFY -f 65001 -i sql/tests/verify-luu-bai-thi.sql -o target/verify-sql.log
    if ($LASTEXITCODE -ne 0) { Get-Content target/verify-sql.log -Tail 6; throw 'SQL tests failed' }
    Select-String -LiteralPath target/verify-sql.log -Pattern 'PASS' | ForEach-Object { $_.Line }
    $maven = 'C:\Program Files\Apache NetBeans\java\maven\bin\mvn.cmd'
    if (-not (Test-Path -LiteralPath $maven)) { $maven = (Get-Command mvn.cmd -ErrorAction Stop).Source }
    & $maven -q test-compile dependency:build-classpath '-Dmdep.outputFile=target/classpath.txt'
    if ($LASTEXITCODE -ne 0) { throw 'Maven compilation failed' }
    & python tools/check_ui_forms.py
    if ($LASTEXITCODE -ne 0) { throw 'NetBeans form/source contracts failed' }
    $testClasspath = 'target\test-classes;target\classes;' + (Get-Content -LiteralPath target/classpath.txt -Raw).Trim()
    & 'C:\Program Files\Java\jdk-21.0.10\bin\java.exe' '-Dthitracnghiem.database=THITRACNGHIEM_VERIFY' "-Dthitracnghiem.server=$JdbcServer" -cp $testClasspath VerifyBonVanDe
    if ($LASTEXITCODE -ne 0) { throw 'JDBC/Swing integration tests failed' }
} finally {
    if ($createdDatabase) {
        RunSql 'master' 'ALTER DATABASE [THITRACNGHIEM_VERIFY] SET SINGLE_USER WITH ROLLBACK IMMEDIATE; DROP DATABASE [THITRACNGHIEM_VERIFY];'
    }
    if ($createdDatabase -and (Test-Path -LiteralPath $backupFile)) {
        $checkedBackup = [IO.Path]::GetFullPath($backupFile)
        if ($checkedBackup.StartsWith('C:\SQLBackup\THITRACNGHIEM-verify-', [StringComparison]::OrdinalIgnoreCase)) {
            Remove-Item -LiteralPath $checkedBackup
        }
    }
    Pop-Location
}
