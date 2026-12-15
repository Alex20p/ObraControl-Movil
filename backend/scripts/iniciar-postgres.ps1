$ErrorActionPreference = 'Stop'
$proyecto = Split-Path $PSScriptRoot -Parent
$control = Join-Path $proyecto 'data/pg-runtime/bin/pg_ctl.exe'
$cluster = Join-Path $proyecto 'data/pg-cluster'
if (!(Test-Path -LiteralPath $control) -or !(Test-Path -LiteralPath (Join-Path $cluster 'PG_VERSION'))) {
    throw 'Este equipo no tiene la instancia local preparada. Configura DB_URL, DB_USERNAME y DB_PASSWORD para tu servidor PostgreSQL.'
}
& $control -D $cluster status *> $null
if ($LASTEXITCODE -eq 0) {
    Write-Output 'PostgreSQL de ObraControl ya está activo.'
    exit 0
}
& $control -D $cluster -l (Join-Path $proyecto 'data/setup/postgres.log') -w start
exit $LASTEXITCODE
