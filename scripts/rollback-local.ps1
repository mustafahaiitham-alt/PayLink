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

Write-Output "Rolled back to $env:PAYLINK_IMAGE"
