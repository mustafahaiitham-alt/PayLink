param(
    [Parameter(Mandatory = $true)]
    [string]$ImageTag
)

$ErrorActionPreference = "Stop"
Set-Location (Split-Path -Parent $PSScriptRoot)
$env:PAYLINK_IMAGE = "paylink:$ImageTag"

docker image inspect $env:PAYLINK_IMAGE *> $null
if ($LASTEXITCODE -ne 0) {
    throw "Image $env:PAYLINK_IMAGE is not available locally."
}

docker compose up -d --no-build
if ($LASTEXITCODE -ne 0) {
    throw "Rollback deployment failed."
}

for ($attempt = 0; $attempt -lt 30; $attempt++) {
    try {
        $health = Invoke-RestMethod `
            -Uri "http://localhost:8080/health" `
            -TimeoutSec 5
        if ($health.status -eq "UP") {
            Write-Output "Health check passed."
            Write-Output "Rolled back to $env:PAYLINK_IMAGE"
            return
        }
    } catch {
        Start-Sleep -Seconds 5
    }
}

docker compose logs --no-color app
throw "Rollback health check failed."
