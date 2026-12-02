param([string]$BaseUrl = 'http://localhost:8080')
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Net.Http
$raizProyecto = Split-Path $PSScriptRoot -Parent
$salidaEvidencias = Join-Path $raizProyecto 'sustentacion/evidencias'
New-Item -ItemType Directory -Path $salidaEvidencias -Force | Out-Null
$archivoSemillas = Join-Path $raizProyecto 'src/main/java/com/example/seven/AmbiGPSBeta/config/DataLoaderConfig.java'
$semillas = Get-Content -LiteralPath $archivoSemillas -Raw
$resultadosEnsayo = [System.Collections.Generic.List[object]]::new()
$clienteEnsayo = [System.Net.Http.HttpClient]::new()
$clienteEnsayo.Timeout = [TimeSpan]::FromSeconds(15)
$idSolicitudEnsayo = $null
$idReciclajeEnsayo = $null
$tokenAdmin = $null
$falloEnsayo = $null

function Peticion([string]$Metodo, [string]$Ruta, $Cuerpo = $null, [string]$Token = '') {
    $mensaje = [System.Net.Http.HttpRequestMessage]::new([System.Net.Http.HttpMethod]::new($Metodo), $BaseUrl + $Ruta)
    try {
        if ($Token) { $mensaje.Headers.Authorization = [System.Net.Http.Headers.AuthenticationHeaderValue]::new('Bearer', $Token) }
        if ($null -ne $Cuerpo) {
            $mensaje.Content = [System.Net.Http.StringContent]::new(($Cuerpo | ConvertTo-Json -Depth 8), [System.Text.Encoding]::UTF8, 'application/json')
        }
        $respuesta = $clienteEnsayo.SendAsync($mensaje).GetAwaiter().GetResult()
        try {
            $bytes = $respuesta.Content.ReadAsByteArrayAsync().GetAwaiter().GetResult()
            $tipo = [string]$respuesta.Content.Headers.ContentType
            $texto = [System.Text.Encoding]::UTF8.GetString($bytes)
            $json = $null
            if ($tipo -like '*json*' -and $texto) { $json = $texto | ConvertFrom-Json }
            return @{ Codigo=[int]$respuesta.StatusCode; Bytes=$bytes; Tipo=$tipo; Json=$json }
        } finally { $respuesta.Dispose() }
    } finally { $mensaje.Dispose() }
}
function Comprobar([string]$Nombre, [string]$Metodo, [string]$Ruta, $Respuesta, [int]$Esperado, [string]$Detalle='') {
    $correcto = $Respuesta.Codigo -eq $Esperado
    $resultadosEnsayo.Add([pscustomobject]@{ Prueba=$Nombre; Metodo=$Metodo; Ruta=$Ruta; Esperado=$Esperado; Observado=$Respuesta.Codigo; Correcto=$correcto; Detalle=$Detalle })
    Write-Output "$Nombre : HTTP $($Respuesta.Codigo), esperado $Esperado"
    if (!$correcto) { throw "Fallo en '$Nombre': HTTP $($Respuesta.Codigo), esperado $Esperado." }
}
function IniciarSesion([string]$Variable, [string]$Correo) {
    $patron = [regex]::Escape($Variable) + '\.setPasswordHash\(passwordEncoder\.encode\("([^"]+)"'
    $coincidencia = [regex]::Match($semillas, $patron)
    if (!$coincidencia.Success) { throw "No se encontro la cuenta de demostracion $Variable." }
    $respuestaLogin = Peticion 'POST' '/api/auth/login' @{ correo=$Correo; password=$coincidencia.Groups[1].Value }
    if ($respuestaLogin.Codigo -ne 200) { throw "No se pudo autenticar $Correo. Compruebe las cuentas de demostracion." }
    return $respuestaLogin.Json.token
}
function EsperarGenerador {
    $limite = [DateTime]::UtcNow.AddSeconds(35)
    do {
        try {
            $verificar = Invoke-WebRequest 'http://127.0.0.1:8081/v3/api-docs' -UseBasicParsing -TimeoutSec 2
            if ($verificar.StatusCode -eq 200) { return }
        } catch { }
        Start-Sleep -Milliseconds 500
    } while ([DateTime]::UtcNow -lt $limite)
    throw 'El generador no arranco a tiempo. Revise target/ensayo/comprobantes-error.log.'
}

try {
    & (Join-Path $PSScriptRoot 'Controlar-Microservicio.ps1') -Accion iniciar
    EsperarGenerador
    $sinToken = Peticion 'GET' '/api/tipos-material'
    Comprobar 'Ruta privada sin token' 'GET' '/api/tipos-material' $sinToken 401
    $loginInvalido = Peticion 'POST' '/api/auth/login' @{correo='usuario1@ambigps.com';password='clave-deliberadamente-incorrecta'}
    Comprobar 'Login incorrecto' 'POST' '/api/auth/login' $loginInvalido 401
    $tokenAdmin = IniciarSesion 'admin' 'admin@ambigps.com'
    $tokenUsuario = IniciarSesion 'usuario1' 'usuario1@ambigps.com'
    $tokenReciclador = IniciarSesion 'reciclador1' 'reciclador1@ambigps.com'
    $resultadosEnsayo.Add([pscustomobject]@{Prueba='Login de tres roles';Metodo='POST';Ruta='/api/auth/login';Esperado=200;Observado=200;Correcto=$true;Detalle='ADMIN, USUARIO y RECICLADOR. Tokens omitidos del reporte.'})
    $cuentas = (Peticion 'GET' '/api/usuarios' $null $tokenAdmin).Json
    $ciudadano = $cuentas | Where-Object correo -eq 'usuario1@ambigps.com'
    $reciclador = $cuentas | Where-Object correo -eq 'reciclador1@ambigps.com'
    $catalogo = Peticion 'GET' '/api/tipos-material' $null $tokenUsuario
    Comprobar 'Catalogo autorizado' 'GET' '/api/tipos-material' $catalogo 200
    $vidrio = $catalogo.Json | Where-Object nombre -eq 'Vidrio'
    if (!$ciudadano -or !$reciclador -or !$vidrio) { throw 'Faltan las cuentas o el material Vidrio de demostracion.' }
    $denegado = Peticion 'GET' '/api/roles' $null $tokenUsuario
    Comprobar 'Roles denegados a USUARIO' 'GET' '/api/roles' $denegado 403
    $rolesAdmin = Peticion 'GET' '/api/roles' $null $tokenAdmin
    Comprobar 'Roles autorizados a ADMIN' 'GET' '/api/roles' $rolesAdmin 200
    $solicitud = Peticion 'POST' '/api/solicitudes' @{usuario=@{idUsuario=$ciudadano.idUsuario};tipoMaterial=@{idTipoMaterial=$vidrio.idTipoMaterial}} $tokenUsuario
    $idSolicitudEnsayo = $solicitud.Json.idSolicitud
    Comprobar 'Crear solicitud' 'POST' '/api/solicitudes' $solicitud 201 "idSolicitud=$idSolicitudEnsayo; estado=$($solicitud.Json.estado)"
    if ($solicitud.Json.estado -ne 'PENDIENTE') { throw 'La solicitud no inicia PENDIENTE.' }
    $rutaAsignar = "/api/solicitudes/$idSolicitudEnsayo/asignar/$($reciclador.idUsuario)"
    $asignada = Peticion 'PATCH' $rutaAsignar $null $tokenReciclador
    Comprobar 'Asignar reciclador' 'PATCH' $rutaAsignar $asignada 200 "estado=$($asignada.Json.estado)"
    if ($asignada.Json.estado -ne 'ASIGNADO') { throw 'No se asigno la solicitud.' }
    $reciclaje = Peticion 'POST' '/api/reciclajes' @{solicitud=@{idSolicitud=$idSolicitudEnsayo};pesoKg=2.50;descripcion='Ensayo automatizado de sustentacion AmbiGPS: vidrio, datos de demostracion'} $tokenReciclador
    $idReciclajeEnsayo = $reciclaje.Json.idReciclaje
    Comprobar 'Registrar reciclaje' 'POST' '/api/reciclajes' $reciclaje 201 "idReciclaje=$idReciclajeEnsayo; pesoKg=2.50"
    $rutaEstado = "/api/solicitudes/$idSolicitudEnsayo/estado/COMPLETADO"
    $completada = Peticion 'PATCH' $rutaEstado $null $tokenReciclador
    Comprobar 'Completar solicitud' 'PATCH' $rutaEstado $completada 200 "estado=$($completada.Json.estado); fechaFinalizacion=$($completada.Json.fechaFinalizacion)"
    if ($completada.Json.estado -ne 'COMPLETADO' -or !$completada.Json.fechaFinalizacion) { throw 'Falta el estado o la fecha de finalizacion.' }
    $rutaPdf = "/api/reciclajes/$idReciclajeEnsayo/comprobante"
    $pdf = Peticion 'GET' $rutaPdf $null $tokenReciclador
    Comprobar 'PDF integrado desde 8080' 'GET' $rutaPdf $pdf 200 "Content-Type=$($pdf.Tipo); bytes=$($pdf.Bytes.Length)"
    if ($pdf.Tipo -notlike 'application/pdf*' -or [System.Text.Encoding]::ASCII.GetString($pdf.Bytes,0,5) -ne '%PDF-') { throw 'El documento recibido no es PDF.' }
    [System.IO.File]::WriteAllBytes((Join-Path $salidaEvidencias 'comprobante_ensayo.pdf'), $pdf.Bytes)
    Comprobar 'PDF sin autenticacion' 'GET' $rutaPdf (Peticion 'GET' $rutaPdf) 401
    Comprobar 'PDF denegado a USUARIO' 'GET' $rutaPdf (Peticion 'GET' $rutaPdf $null $tokenUsuario) 403
    & (Join-Path $PSScriptRoot 'Controlar-Microservicio.ps1') -Accion detener
    Comprobar 'Generador detenido' 'GET' $rutaPdf (Peticion 'GET' $rutaPdf $null $tokenReciclador) 503
    Comprobar 'Backend sigue disponible' 'GET' '/api/tipos-material' (Peticion 'GET' '/api/tipos-material' $null $tokenReciclador) 200
    & (Join-Path $PSScriptRoot 'Controlar-Microservicio.ps1') -Accion iniciar
    EsperarGenerador
    Comprobar 'PDF recuperado sin reiniciar backend' 'GET' $rutaPdf (Peticion 'GET' $rutaPdf $null $tokenReciclador) 200
} catch { $falloEnsayo = $_; Write-Warning $_.Exception.Message }
finally {
    if ($tokenAdmin -and $idReciclajeEnsayo) {
        Comprobar 'Retirar reciclaje del ensayo' 'DELETE' "/api/reciclajes/$idReciclajeEnsayo" (Peticion 'DELETE' "/api/reciclajes/$idReciclajeEnsayo" $null $tokenAdmin) 204
    }
    if ($tokenAdmin -and $idSolicitudEnsayo) {
        Comprobar 'Retirar solicitud del ensayo' 'DELETE' "/api/solicitudes/$idSolicitudEnsayo" (Peticion 'DELETE' "/api/solicitudes/$idSolicitudEnsayo" $null $tokenAdmin) 204
    }
    $reporte = [pscustomobject]@{Fecha=(Get-Date).ToString('yyyy-MM-dd HH:mm:ss K');BaseUrl=$BaseUrl;IdSolicitud=$idSolicitudEnsayo;IdReciclaje=$idReciclajeEnsayo;Nota='Peticiones HTTP reales. Registros temporales retirados; sus eventos de auditoria permanecen. Tokens y contrasenas omitidos.';Resultados=$resultadosEnsayo.ToArray()}
    $reporte | ConvertTo-Json -Depth 8 | Set-Content -LiteralPath (Join-Path $salidaEvidencias 'ensayo_api.json') -Encoding UTF8
    $filas = foreach ($r in $resultadosEnsayo) {
        '<tr><td>'+[System.Net.WebUtility]::HtmlEncode($r.Prueba)+'</td><td>'+[System.Net.WebUtility]::HtmlEncode($r.Metodo+' '+$r.Ruta)+'</td><td>'+$r.Esperado+'</td><td>'+$r.Observado+'</td><td>'+$(if($r.Correcto){'APROBADO'}else{'FALLO'})+'</td></tr>'
    }
    $html = '<!doctype html><html lang="es"><meta charset="utf-8"><title>Ensayo real AmbiGPS</title><style>body{font:16px Arial;margin:40px;color:#172c22}h1{font-size:26px}table{border-collapse:collapse;width:100%}td,th{border:1px solid #ccc;padding:9px;text-align:left}th{background:#e8f0eb}small{color:#444}</style><h1>AmbiGPS — resultados del ensayo HTTP real</h1><p>'+ $reporte.Fecha +'</p><p>Backend 8080, MySQL y generador independiente 8081. Comprobacion automatizada, no captura de Swagger.</p><table><tr><th>Prueba</th><th>Peticion</th><th>Esperado</th><th>Observado</th><th>Resultado</th></tr>'+($filas -join '')+'</table><p>'+ $reporte.Nota +'</p><p><a href="comprobante_ensayo.pdf">Abrir PDF descargado desde la API principal</a></p></html>'
    $html | Set-Content -LiteralPath (Join-Path $salidaEvidencias 'ensayo_api.html') -Encoding UTF8
    $clienteEnsayo.Dispose()
}
if ($falloEnsayo) { throw $falloEnsayo }
Write-Output 'ENSAYO APROBADO. El generador queda iniciado. Evidencias en sustentacion/evidencias.'
