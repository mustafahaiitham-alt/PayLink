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

$env:PAYLINK_IMAGE = "paylink:$ImageTag"
docker compose build app
if ($LASTEXITCODE -ne 0) {
    throw "Docker image build failed."
}

docker compose up -d --no-build
if ($LASTEXITCODE -ne 0) {
    throw "Local deployment failed."
}

Write-Output "Deployed $env:PAYLINK_IMAGE"
