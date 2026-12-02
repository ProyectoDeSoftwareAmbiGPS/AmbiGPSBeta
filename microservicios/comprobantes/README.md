# Microservicio de comprobantes de AmbiGPS

## Función

Generar un comprobante PDF para un registro de reciclaje a partir de los datos recibidos en JSON. Los campos corresponden a una solicitud y uno de sus registros de reciclaje. La respuesta se genera en memoria y se descarga en la misma petición.

Este directorio es un proyecto Maven con su propio `pom.xml`, aplicación de Spring Boot, dependencias y configuración. Su contrato usa datos de entrada, sin importar las entidades Java del backend principal. La biblioteca Apache PDFBox crea el documento y Noto Sans proporciona la fuente con su licencia incluida.

## Ejecutar desde la raíz de AmbiGPSBeta

```powershell
.\mvnw.cmd -f microservicios/comprobantes/pom.xml spring-boot:run
```

El servicio escucha en `http://127.0.0.1:8081`. Se puede configurar el puerto con `COMPROBANTES_PORT` y la dirección de escucha con `COMPROBANTES_ADDRESS`. Esta versión de desarrollo usa la interfaz local.

Para empaquetarlo y ejecutarlo con Java:

```powershell
.\mvnw.cmd -f microservicios/comprobantes/pom.xml verify
java -jar microservicios/comprobantes/target/comprobantes-0.0.1-SNAPSHOT.jar
```

La compilación y las pruebas se ejecutan también con Maven instalado, usando `mvn verify` dentro de este directorio.

## Contrato REST

Swagger UI está disponible en `http://localhost:8081/swagger-ui.html`. Abrir `POST /api/comprobantes`, pulsar **Try it out** y después **Execute**. La interfaz muestra un JSON de ejemplo y ofrece la descarga del PDF en la respuesta HTTP 200.

`POST /api/comprobantes` recibe `Content-Type: application/json`. Usar el contenido de `ejemplo-comprobante.json` para una demostración con datos ficticios.

| Campo | Requisito |
| --- | --- |
| idSolicitud e idReciclaje | Enteros positivos obligatorios |
| fechaRecoleccion | Fecha y hora obligatorias en formato `2026-12-02T10:30:00`, con la hora local suministrada por quien consume |
| ciudadano y reciclador | Texto obligatorio, hasta 150 caracteres |
| material | Texto obligatorio, hasta 100 caracteres |
| pesoKg | Obligatorio, mínimo 0.01, hasta ocho cifras enteras y dos decimales |
| descripcion | Opcional, hasta 255 caracteres |

El resultado exitoso es HTTP 200 con `Content-Type: application/pdf` y un encabezado de descarga `Content-Disposition`. Los datos inválidos y el JSON malformado reciben HTTP 400. Un fallo de generación recibe HTTP 500. La fuente cubre los nombres y caracteres latinos usados en el ejemplo. Un carácter sin representación en la fuente recibe HTTP 400.

En Postman, crear una petición POST a `http://localhost:8081/api/comprobantes`, elegir Body, raw y JSON y pegar el ejemplo. Ejecutar la petición y guardar el cuerpo de la respuesta como PDF con la opción de descarga de Postman.

También se puede probar desde PowerShell:

```powershell
curl.exe --fail-with-body -X POST http://127.0.0.1:8081/api/comprobantes -H "Content-Type: application/json" --data-binary "@microservicios/comprobantes/ejemplo-comprobante.json" --output comprobante.pdf
```

El comando crea `comprobante.pdf` en la carpeta actual. El ejemplo usa identificadores ficticios y permite comprobar la generación antes de conectar el backend principal.

## Dos procesos independientes para la demostración

Abrir dos terminales en la raíz de AmbiGPSBeta.

En la primera terminal, con MySQL disponible, iniciar la aplicación principal:

```powershell
.\mvnw.cmd spring-boot:run
```

En la segunda terminal, iniciar el microservicio:

```powershell
.\mvnw.cmd -f microservicios/comprobantes/pom.xml spring-boot:run
```

Cada terminal debe mostrar su propio mensaje de Tomcat iniciado. AmbiGPS usa `http://localhost:8080` y Comprobantes usa `http://localhost:8081`. Sus páginas Swagger son `/swagger-ui.html` en cada puerto. El generador expone `POST /api/comprobantes` y la descripción de su contrato en `GET /v3/api-docs`.

Para comprobar los puertos y los identificadores de proceso en una tercera terminal de PowerShell:

```powershell
Get-NetTCPConnection -State Listen | Where-Object { $_.LocalPort -in 8080,8081 } | Select-Object LocalPort,OwningProcess
```

Los puertos deben pertenecer a procesos Java distintos. Se puede detener el microservicio con Ctrl+C en su terminal y comprobar que el backend sigue respondiendo en 8080. Para restaurarlo, repetir su comando de arranque.

El JAR de `target/comprobantes-0.0.1-SNAPSHOT.jar` permite iniciar el generador con `java -jar` después de empaquetarlo con Maven. Su configuración de dirección y puerto se establece mediante las variables descritas arriba, lo que permite mover el mismo JAR a otro entorno en una etapa posterior.

## Pruebas

`ComprobanteApiTest` inicia el servicio con un puerto aleatorio y comprueba la descarga, el contenido PDF con nombres acentuados, la validación de entradas, el JSON malformado y los campos de longitud máxima.

## Integración con AmbiGPSBeta

El backend expone `GET /api/reciclajes/{id}/comprobante`. Su configuración de seguridad permite ADMIN y RECICLADOR, igual que al resto de operaciones de reciclajes. Un USUARIO recibe 403 y una petición sin autenticación válida recibe 401. Esta regla autoriza por rol y permite a los recicladores consultar los registros del grupo de rutas.

La operación carga el reciclaje y su solicitud en MySQL, prepara los datos y realiza un POST HTTP a este microservicio. Envía los nombres del ciudadano y reciclador, el material, el peso y la fecha de registro del reciclaje como fecha del comprobante. La lectura de datos termina antes de esperar al generador. El consumidor descarga el PDF desde la respuesta del backend.

El backend configura `comprobantes.url` con la variable `COMPROBANTES_URL`, cuyo valor por defecto es `http://127.0.0.1:8081`. El tiempo de conexión es 2 segundos y el de respuesta es 5 segundos. Se pueden ajustar en `application.properties` del backend.

| Respuesta del backend | Situación |
| --- | --- |
| 200 con application/pdf | Comprobante generado por el microservicio |
| 404 | ID de reciclaje inexistente |
| 409 | Solicitud sin datos necesarios o sin reciclador asignado |
| 502 | Error HTTP del generador o una respuesta que no contiene PDF |
| 503 | Generador detenido o conexión fallida |
| 504 | Generador superó el tiempo límite |

Para la demostración, iniciar ambos procesos y abrir Swagger de AmbiGPS en el puerto 8080. Hacer login con una cuenta ADMIN o RECICLADOR, copiar el JWT y usar Authorize. Consultar `GET /api/reciclajes` y tomar el ID de un registro cuya solicitud tenga reciclador asignado. Ejecutar `GET /api/reciclajes/{id}/comprobante` y descargar el PDF. La petición se hace a 8080 y el backend consume el generador en 8081.

Para mostrar la independencia y el manejo de errores, detener el generador desde su terminal con Ctrl+C y repetir la descarga desde AmbiGPS. Se espera 503 con una explicación. Reiniciar el generador y repetir la descarga para volver a obtener el PDF. Si el registro no existe o tiene datos incompletos, se debe corregir esa situación antes de esta demostración de conexión.

Las pruebas `ComprobanteClientTest` verifican el intercambio HTTP, servicio detenido, tiempo de espera, errores del generador y respuestas inválidas. `ComprobanteDatosServiceTest` comprueba el mapeo de datos persistidos y los errores 404 y 409.

## Ensayo repetible y evidencias

Con el backend y MySQL iniciados, desde la raíz del repositorio:

```powershell
.\scripts\Ensayar-Sustentacion.ps1
```

El script usa las cuentas de demostración existentes, crea su propia solicitud y reciclaje, verifica los permisos, descarga el PDF desde 8080, detiene su generador, comprueba 503 y reinicia el generador para recuperar el PDF. Retira únicamente los registros creados para el ensayo y conserva sus eventos de auditoría. No guarda JWT ni contraseñas en los reportes de `sustentacion/evidencias`. El generador queda iniciado al terminar.

El script solo puede detener la instancia que inició y cuyo proceso reconoce; si otra instancia ocupa 8081, solicita usar su terminal y no la detiene. Para controlar la instancia iniciada por estos scripts:

```powershell
.\scripts\Controlar-Microservicio.ps1 -Accion estado
.\scripts\Controlar-Microservicio.ps1 -Accion detener
.\scripts\Controlar-Microservicio.ps1 -Accion iniciar
```

Si se inicia con `java -jar` en una terminal propia, detenerla con Ctrl+C. Los logs de la instancia administrada por scripts están en `target/ensayo`.

La suite completa del backend usa la configuración de `src/test/resources/application.properties` y el esquema exclusivo `ambigps_pruebas_automaticas`; `create-drop` recrea sus tablas. `TEST_DB_URL`, `TEST_DB_USERNAME` y `TEST_DB_PASSWORD` permiten configurar una base **exclusiva de pruebas**. No usar la URL de la base de demostración con estas pruebas.

GitHub Actions ejecuta dos trabajos: backend con MySQL temporal y microservicio sin base de datos. Se activa con push a `main`, `pruebas-darnelli` o `final-alejandro-darnelli`, PR hacia `main` y ejecución manual. Cada trabajo guarda sus reportes Surefire como un artefacto descargable.
