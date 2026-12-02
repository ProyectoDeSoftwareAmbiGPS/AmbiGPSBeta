param([ValidateSet('iniciar', 'detener', 'estado')][string]$Accion = 'estado')
$ErrorActionPreference = 'Stop'
$raizProyecto = Split-Path $PSScriptRoot -Parent
$carpetaControl = Join-Path $raizProyecto 'target/ensayo'
$archivoPid = Join-Path $carpetaControl 'comprobantes.pid'
$jarServicio = Join-Path $raizProyecto 'microservicios/comprobantes/target/comprobantes-0.0.1-SNAPSHOT.jar'

function Obtener-ProcesoPropio {
    if (!(Test-Path -LiteralPath $archivoPid)) { return $null }
    $idGuardado = [int](Get-Content -LiteralPath $archivoPid -Raw).Trim()
    $procesoGuardado = Get-CimInstance Win32_Process -Filter "ProcessId = $idGuardado"
    if ($procesoGuardado -and $procesoGuardado.CommandLine -like '*-jar*comprobantes-0.0.1-SNAPSHOT.jar*') {
        return $procesoGuardado
    }
    return $null
}

$procesoPropio = Obtener-ProcesoPropio
if ($Accion -eq 'detener') {
    if ($procesoPropio) {
        Stop-Process -Id $procesoPropio.ProcessId
        Write-Output 'Microservicio detenido. El backend no se ha detenido.'
    } else { Write-Output 'No hay un microservicio iniciado por este script.' }
    return
}
if ($Accion -eq 'estado') {
    if ($procesoPropio) { Write-Output "Microservicio iniciado por este script: PID $($procesoPropio.ProcessId)" }
    else { Write-Output 'Este script no tiene un microservicio activo.' }
    return
}
if ($procesoPropio) { Write-Output 'El microservicio ya esta iniciado por este script.'; return }
if (Get-NetTCPConnection -State Listen -LocalPort 8081 -ErrorAction SilentlyContinue) {
    throw 'El puerto 8081 esta ocupado por otra instancia. Use esa terminal; este script no la detendra.'
}
if (!(Test-Path -LiteralPath $jarServicio)) {
    throw 'Falta el JAR. Ejecute: .\mvnw.cmd -f microservicios/comprobantes/pom.xml verify'
}
New-Item -ItemType Directory -Path $carpetaControl -Force | Out-Null
$javaServicio = (Get-Command java -ErrorAction Stop).Source
$nuevoProceso = Start-Process -FilePath $javaServicio -ArgumentList @('-jar', ('"' + $jarServicio + '"')) `
    -WorkingDirectory $raizProyecto -WindowStyle Hidden -PassThru `
    -RedirectStandardOutput (Join-Path $carpetaControl 'comprobantes.log') `
    -RedirectStandardError (Join-Path $carpetaControl 'comprobantes-error.log')
$nuevoProceso.Id | Set-Content -LiteralPath $archivoPid
Write-Output "Microservicio iniciandose en 8081. PID $($nuevoProceso.Id). Logs: target/ensayo."
