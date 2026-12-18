param(
    [string]$ImageTag
)

$ErrorActionPreference = "Stop"
Set-Location (Split-Path -Parent $PSScriptRoot)

if ([string]::IsNullOrWhiteSpace($ImageTag)) {
    $ImageTag = (git rev-parse --short HEAD).Trim()
    if ($LASTEXITCODE -ne 0) {
        throw "Unable to determine the current Git commit."
    }
}

$previousImage = docker inspect --format '{{.Config.Image}}' paylink-app 2>$null
if ($LASTEXITCODE -ne 0) {
    $previousImage = $null
}

$env:PAYLINK_IMAGE = "paylink:$ImageTag"
docker compose build app
if ($LASTEXITCODE -ne 0) {
    throw "Docker image build failed."
}

docker compose up -d --no-build
if ($LASTEXITCODE -ne 0) {
    throw "Local deployment failed."
}

for ($attempt = 0; $attempt -lt 30; $attempt++) {
    try {
        $health = Invoke-RestMethod `
            -Uri "http://localhost:8080/health" `
            -TimeoutSec 5
        if ($health.status -eq "UP") {
            Write-Output "Health check passed."
            Write-Output "Deployed $env:PAYLINK_IMAGE"
            return
        }
    } catch {
        Start-Sleep -Seconds 5
    }
}

docker compose logs --no-color app
if (-not [string]::IsNullOrWhiteSpace($previousImage)) {
    $env:PAYLINK_IMAGE = $previousImage
    docker compose up -d --no-build
    if ($LASTEXITCODE -ne 0) {
        throw "Health check failed and automatic rollback failed."
    }
}
throw "Deployment health check failed."
