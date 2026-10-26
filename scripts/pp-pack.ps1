# Ricostruisce lo zip della soluzione da powerplatform/solutions/<Solution>
# e, con -Import, lo importa nell'ambiente del profilo pac attivo.
#
# Uso:   .\scripts\pp-pack.ps1 [-Import]
# Output: powerplatform\dist\<Solution>.zip (escluso da Git)
param(
    [string]$Solution = "LaboratorioIntegrato",
    [switch]$Import
)
$ErrorActionPreference = "Stop"

$root   = Split-Path -Parent $PSScriptRoot
$dist   = Join-Path $root "powerplatform\dist"
$zip    = Join-Path $dist "$Solution.zip"
$folder = Join-Path $root "powerplatform\solutions\$Solution"

function Invoke-Pac {
    & pac @args
    if ($LASTEXITCODE -ne 0) { throw "pac $($args -join ' ') non riuscito (codice $LASTEXITCODE)" }
}

New-Item -ItemType Directory -Force $dist | Out-Null
Invoke-Pac solution pack --zipfile $zip --folder $folder --packagetype Unmanaged
Write-Host "Creato $zip"

if ($Import) {
    Invoke-Pac solution import --path $zip
    Write-Host "Importata nell'ambiente del profilo pac attivo"
}
