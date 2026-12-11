# Power Apps collegate all'API da sole, appena il PC e' acceso (F-19).
#
# Registra un'attivita' di Windows che, all'accesso dell'utente, lancia "apri-tunnel.sh sempre":
# aspetta che Docker e l'API rispondano, avvia il gateway e tiene aperto il tunnel, riaprendolo se cade.
# db, api, web e gateway ripartono da soli con Docker (restart: unless-stopped in docker-compose.yml).
#
# Uso, da PowerShell nella cartella del progetto:
#   .\scripts\avvio-automatico.ps1 installa   registra l'attivita' e la avvia subito
#   .\scripts\avvio-automatico.ps1 stato      dice se l'attivita' c'e' e mostra le ultime righe del registro
#   .\scripts\avvio-automatico.ps1 rimuovi    ferma il tunnel e cancella l'attivita'
#
# Prima, una volta (docs/guida-avvio.md, parte 6): chiavi nuove e DEVTUNNEL_ID in .env, devtunnel user login,
# apri-tunnel.sh crea. In Docker Desktop: Settings > General > "Start Docker Desktop when you sign in".
# Il registro e' logs/tunnel.log (fuori da Git).
param(
    [Parameter(Mandatory = $true)]
    [ValidateSet("installa", "stato", "rimuovi")]
    [string]$Azione
)

$ErrorActionPreference = "Stop"
$Nome = "ARCADE Milano - tunnel Power Platform"
$Progetto = Split-Path -Parent $PSScriptRoot
$Bash = "C:\Program Files\Git\bin\bash.exe"
$Registro = Join-Path $Progetto "logs\tunnel.log"

switch ($Azione) {
    "installa" {
        if (-not (Test-Path $Bash)) { throw "Manca Git Bash in ${Bash}: installa Git for Windows." }
        $righe = Get-Content (Join-Path $Progetto ".env") -ErrorAction SilentlyContinue
        if (-not ($righe -match "^DEVTUNNEL_ID=.+")) {
            throw "Manca DEVTUNNEL_ID in .env: prima la parte 6 di docs/guida-avvio.md (chiavi, login, apri-tunnel.sh crea)."
        }
        New-Item -ItemType Directory -Force (Split-Path $Registro) | Out-Null
        # PowerShell nascosto che lancia Git Bash e scrive tutto nel registro
        $comando = "& '$Bash' scripts/apri-tunnel.sh sempre *>> '$Registro'"
        $programma = New-ScheduledTaskAction -Execute "powershell.exe" `
            -Argument "-NoProfile -WindowStyle Hidden -Command `"$comando`"" -WorkingDirectory $Progetto
        $quando = New-ScheduledTaskTrigger -AtLogOn -User "$env:USERDOMAIN\$env:USERNAME"
        # Nessun limite di durata: il tunnel resta aperto finche' il PC e' acceso
        $regole = New-ScheduledTaskSettingsSet -ExecutionTimeLimit ([TimeSpan]::Zero) -StartWhenAvailable `
            -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries -MultipleInstances IgnoreNew
        Register-ScheduledTask -TaskName $Nome -Action $programma -Trigger $quando -Settings $regole `
            -Description "Apre il Dev Tunnel verso l'API ARCADE per Power Platform (scripts/apri-tunnel.sh sempre)" -Force | Out-Null
        Start-ScheduledTask -TaskName $Nome
        "Attivita' registrata e avviata. Riparte a ogni accesso a Windows. Registro: $Registro"
    }
    "stato" {
        $attivita = Get-ScheduledTask -TaskName $Nome -ErrorAction SilentlyContinue
        if ($null -eq $attivita) { "Avvio automatico non installato."; break }
        "Attivita': $($attivita.State)"
        if (Test-Path $Registro) { "Ultime righe di ${Registro}:"; Get-Content $Registro -Tail 8 }
    }
    "rimuovi" {
        if (Get-ScheduledTask -TaskName $Nome -ErrorAction SilentlyContinue) {
            Stop-ScheduledTask -TaskName $Nome
            Unregister-ScheduledTask -TaskName $Nome -Confirm:$false
        }
        # Il tunnel gira in devtunnel.exe ("devtunnel host ..."), lanciato dall'attivita': se resta vivo lo si chiude
        Get-CimInstance Win32_Process -Filter "Name = 'devtunnel.exe'" |
            Where-Object { $_.CommandLine -match "\shost\s" } |
            ForEach-Object { Stop-Process -Id $_.ProcessId -Force }
        & $Bash scripts/apri-tunnel.sh ferma
        "Avvio automatico rimosso, tunnel chiuso e gateway spento."
    }
}
