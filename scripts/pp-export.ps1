# Esporta la soluzione Power Platform dall'ambiente del profilo pac attivo
# e la spacchetta in powerplatform/solutions/<Solution>, pronta per il commit.
#
# Uso:   .\scripts\pp-export.ps1
# Serve: Power Platform CLI (pac) e un profilo attivo (pac auth create --environment <url>).
# Vedi powerplatform/README.md.
param([string]$Solution = "LaboratorioIntegrato")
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

Write-Host "1/3 Pubblico le personalizzazioni"
Invoke-Pac solution publish

Write-Host "2/3 Esporto $Solution (non gestita)"
Invoke-Pac solution export --name $Solution --path $zip --overwrite

Write-Host "3/3 Spacchetto in $folder"
Invoke-Pac solution unpack --zipfile $zip --folder $folder --packagetype Unmanaged --allowDelete

Remove-Item $zip
Write-Host "`nFile cambiati:"
git -C $root status --short -- powerplatform/solutions
