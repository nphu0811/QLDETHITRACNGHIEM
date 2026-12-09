# Kiểm tra Java/Swing/JDBC giả; không mở hoặc thay đổi database, stored procedure.
$ErrorActionPreference = 'Stop'
$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
Push-Location $projectRoot
try {
    $maven = 'C:\Program Files\Apache NetBeans\java\maven\bin\mvn.cmd'
    if (-not (Test-Path -LiteralPath $maven)) {
        $maven = (Get-Command mvn.cmd -ErrorAction Stop).Source
    }
    & $maven -q package dependency:build-classpath '-Dmdep.outputFile=target/classpath.txt'
    if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed' }
    & python tools/check_ui_forms.py
    if ($LASTEXITCODE -ne 0) { throw 'NetBeans form/source contracts failed' }
    $testClasspath = 'target\test-classes;target\classes;' + (Get-Content -LiteralPath target/classpath.txt -Raw).Trim()
    & java '-Dfile.encoding=UTF-8' '-Dstdout.encoding=UTF-8' '-Djava.awt.headless=true' -cp $testClasspath quanly.KiemTraChinhSuaBang
    if ($LASTEXITCODE -ne 0) { throw 'Editing state checks failed' }
    & java '-Dfile.encoding=UTF-8' '-Dstdout.encoding=UTF-8' '-Djava.awt.headless=true' -cp $testClasspath connectionSQLServer.KiemTraThamSoQuanLyDAO
    if ($LASTEXITCODE -ne 0) { throw 'DAO parameter checks failed' }
    & java '-Djava.awt.headless=false' -cp $testClasspath KiemTraKhoiTaoManHinh
    if ($LASTEXITCODE -ne 0) { throw 'Screen construction checks failed' }
} finally {
    Pop-Location
}
