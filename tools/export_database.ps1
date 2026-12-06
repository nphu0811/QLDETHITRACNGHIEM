param([string]$Database="THITRACNGHIEM", [string]$Output="sql/THITRACNGHIEM-full.sql")
& python (Join-Path $PSScriptRoot "export_database.py") --database $Database --output $Output
exit $LASTEXITCODE
