param(
    [int]$Port = 8080,
    [string]$Token = $env:CLOUDFLARE_TUNNEL_TOKEN
)

$ErrorActionPreference = 'Stop'

if (-not (Get-Command cloudflared -ErrorAction SilentlyContinue)) {
    Write-Error "No se encontró 'cloudflared' en el PATH. Instalalo con: scoop install cloudflared"
    exit 1
}

if (-not [string]::IsNullOrWhiteSpace($Token)) {
    Write-Host "Iniciando Cloudflare Tunnel con token (túnel nombrado)..." -ForegroundColor Cyan
    & cloudflared tunnel run --token $Token
    exit $LASTEXITCODE
}

$targetUrl = "http://localhost:$Port"
$listening = Test-NetConnection -ComputerName localhost -Port $Port -InformationLevel Quiet -WarningAction SilentlyContinue
if (-not $listening) {
    Write-Warning "El puerto $Port no está respondiendo todavía. Iniciá Spring Boot con: .\mvnw.cmd spring-boot:run"
}

Write-Host "Iniciando Cloudflare Quick Tunnel hacia $targetUrl ..." -ForegroundColor Cyan
Write-Host "Cuando aparezca la URL https://*.trycloudflare.com:" -ForegroundColor Yellow
Write-Host "  - Abrila desde cualquier dispositivo para probar la tienda/admin."
Write-Host "  - Si probás Mercado Pago (back_urls y webhook), iniciá Spring Boot con APP_BASE_URL=<esa-url>."
& cloudflared tunnel --url $targetUrl
