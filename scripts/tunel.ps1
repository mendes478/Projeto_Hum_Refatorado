# Túnel rápido da Cloudflare: endereço público provisório, que muda a cada execução.
# Grava o endereço em HUM_URL_BASE no .env e reinicia o app.
# Uso: powershell -ExecutionPolicy Bypass -File scripts\tunel.ps1
Set-Location (Join-Path $PSScriptRoot '..')
$arquivo = Join-Path (Get-Location) '.env'

if (-not (Test-Path $arquivo)) {
    Write-Host 'Crie o .env a partir do .env.example antes de subir o túnel.'
    exit 1
}

docker compose --profile tunel up -d --force-recreate tunel
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$url = $null
for ($i = 0; $i -lt 30 -and -not $url; $i++) {
    $logs = docker compose --profile tunel logs tunel 2>&1 | Out-String
    $achados = [regex]::Matches($logs, 'https://[a-z0-9-]+\.trycloudflare\.com')
    if ($achados.Count -gt 0) { $url = $achados[$achados.Count - 1].Value } else { Start-Sleep -Seconds 2 }
}
if (-not $url) {
    Write-Host 'O túnel não informou o endereço. Veja: docker compose --profile tunel logs tunel'
    exit 1
}

# Sem BOM: o docker compose não lê o .env com BOM.
$utf8 = New-Object System.Text.UTF8Encoding $false
$texto = [System.IO.File]::ReadAllText($arquivo, $utf8)
if ($texto -match '(?m)^HUM_URL_BASE=') {
    $texto = [regex]::Replace($texto, '(?m)^HUM_URL_BASE=[^\r\n]*', "HUM_URL_BASE=$url")
} else {
    if ($texto.Length -gt 0 -and -not $texto.EndsWith("`n")) { $texto += "`n" }
    $texto += "HUM_URL_BASE=$url`n"
}
[System.IO.File]::WriteAllText($arquivo, $texto, $utf8)

docker compose up -d
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Write-Host "Endereço público: $url"
