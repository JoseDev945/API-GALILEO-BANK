# Galileo BANK API

API REST (Java 21 + Spring Boot) de la banca móvil Galileo BANK. Monolito modular preparado para evolucionar a microservicios.

## Ejecutar

```powershell
.\mvnw.cmd spring-boot:run      # desarrollo
.\mvnw.cmd test                 # pruebas unitarias
docker build -t galileo-bank-api .
docker run -p 9090:9090 galileo-bank-api
```

- Puerto: `9090` por defecto (variable `PORT`). El `Dockerfile` hace `EXPOSE 9090`; si cambias `PORT`, ajusta el mapeo `-p`.
- Salud: `GET /actuator/health`
- Documentación OpenAPI (solo fuera de `prod`): `/swagger-ui.html` y `/v3/api-docs`

## Configuración y secretos

Ningún secreto vive en el repositorio. La conexión a SQL Server y la clave JWT se inyectan como
variables de entorno desde el gestor de secretos.

### Infisical (gestor de secretos)

La API puede traer sus secretos directamente de [Infisical](https://infisical.com) al arrancar. Es **opcional**:
sin `INFISICAL_ENABLED=true` no hace ninguna llamada de red (desarrollo y pruebas no lo necesitan).
Se autentica con una *identidad de máquina* (Universal Auth); esas dos credenciales son lo único que se inyecta
al contenedor, y todo lo demás (`JWT_SECRET`, `SPRING_MAIL_*`, conexión a SQL Server…) vive en Infisical.

| Variable | Para qué |
|---|---|
| `INFISICAL_ENABLED` | `true` para activar la carga de secretos (por defecto `false`) |
| `INFISICAL_URL` | Instancia de Infisical. Por defecto `https://us.infisical.com`; EU: `https://eu.infisical.com`; o la propia si está autoalojada. Solo HTTPS (HTTP únicamente en `localhost`) |
| `INFISICAL_CLIENT_ID` / `INFISICAL_CLIENT_SECRET` | Credenciales de la identidad de máquina (Universal Auth) |
| `INFISICAL_PROJECT_ID` | Id del proyecto en Infisical |
| `INFISICAL_ENVIRONMENT` | Slug del ambiente (`dev`, `staging`, `prod`) |
| `INFISICAL_SECRET_PATH` | Carpeta de la que se leen los secretos. Por defecto `/` (sin recursión ni imports) |

- Cada secreto se expone **con su mismo nombre como si fuera una variable de entorno**: crear `JWT_SECRET` o
  `SPRING_MAIL_HOST` en Infisical equivale a definirlos en el contenedor, sin cambiar nada más de la API.
- Una variable de entorno real **gana** sobre Infisical (sirve para forzar un valor en un despliegue concreto).
- **Falla cerrado:** si está activado y faltan variables, las credenciales son inválidas o Infisical no responde, la
  aplicación no arranca (no se levanta con secretos a medias). Los errores nombran la variable o el código HTTP,
  nunca valores ni el cuerpo de la respuesta; el log solo dice cuántos secretos se cargaron.
- **Reintenta si Infisical aún arranca:** tras reiniciar Docker, Infisical tarda ~1 min en atender aunque su puerto ya
  esté abierto. Ante falta de conexión o un 502/503/504 la API espera 5 s y reintenta hasta 18 veces (~90 s), avisando
  en el log. Un 401/403 u otro error **no** se reintenta.
- La identidad de máquina debe tener permiso de **solo lectura** sobre el ambiente y la carpeta indicados.
- Los secretos se leen una sola vez al arrancar: rotar uno exige reiniciar la instancia.
- Implementación: `shared.secrets.InfisicalEnvironmentPostProcessor` (usa `GET /api/v4/secrets` de Infisical).

## Observabilidad (OpenTelemetry)

La API exporta **trazas, métricas y logs** por OTLP a un OpenTelemetry Collector. El destino se
configura solo con variables de entorno estándar, sin recompilar:

| Variable | Para qué |
|---|---|
| `OTEL_EXPORTER_OTLP_ENDPOINT` | URL del collector, p. ej. `http://otel-collector:4318` |
| `OTEL_EXPORTER_OTLP_HEADERS` | Cabeceras de autenticación del backend (si las pide) |
| `DEPLOY_ENV` | Ambiente que aparece en los datos (`local`, `staging`, `prod`) |
| `TRACING_SAMPLING_PROBABILITY` | Fracción de peticiones trazadas (0.0–1.0). Por defecto 1.0, y 0.1 en `prod` |

- Cada petición continúa la traza que traiga el cliente (cabecera W3C `traceparent`) y su `traceId`
  aparece en cada línea de log, así que un error en logs se encuentra directo en la traza.
- Sin `OTEL_EXPORTER_OTLP_ENDPOINT` la API funciona igual, pero intentará exportar a `localhost:4318`
  y registrará avisos de conexión; en desarrollo local es normal.

## Resumen de arranque

Cuando la API termina de arrancar imprime en la terminal una línea por pieza, con su marca, para ver de un vistazo
qué quedó bien y qué no (sobre todo si de verdad está hablando con la base de datos):

| Marca | Significa |
|---|---|
| ✅ | La pieza está bien (p. ej. la base respondió a una conexión real) |
| ⚠️ | Funciona, pero no es lo que irías a producción (datos en memoria, correo al log, clave JWT aleatoria) |
| ❌ | Falló o está mal configurada (base que no responde, SMTP sin host). Sale con nivel `ERROR` |
| ➖ | No se usa a propósito (Infisical apagado, sin destino OTLP) |

En consolas que no pueden dibujar emojis (el PowerShell de Windows usa Cp1252 y los mostraría como `?`) las marcas
salen como texto: `[OK]`, `[AVISO]`, `[FALLO]` y `[--]`. Se decide solo según la codificación real de la consola
(`stdout.encoding`); con una consola UTF-8 (p. ej. `chcp 65001`) vuelven los emojis.

Revisa: persistencia, base de datos (abre y valida una conexión, y muestra el motor y el nombre de la base),
clave JWT, correo, secretos (Infisical) y observabilidad. Cierra con el puerto y los totales.

- **Solo informa:** no detiene la API. Con el perfil `sqlserver`, si la base no responde al arrancar, Spring ya
  aborta el arranque por su cuenta (el resumen no llega a imprimirse).
- **Nunca muestra secretos:** de la clave JWT solo dice si existe; de la base, jamás la URL ni el usuario.
- Implementación: `shared.startup.ResumenDeArranque`.

## Módulo `identity` (registro, acceso y perfil)

Arquitectura por capas dentro del módulo, con la dependencia siempre hacia adentro
(`web`/`infrastructure` → `application` → `domain`); una prueba de ArchUnit lo hace cumplir en cada build.

| Endpoint | Qué hace |
|---|---|
| `POST /api/v1/auth/registro` | Crea la cuenta (pendiente) y envía un código de 6 dígitos al correo |
| `POST /api/v1/auth/verificar` | Valida el código `{correo, codigo}` y activa la cuenta |
| `POST /api/v1/auth/reenviar-codigo` | Envía un código nuevo `{correo}` (invalida el anterior) |
| `POST /api/v1/auth/login` | `{usuario, clave}` → `{token, tipo: "Bearer", expiraEnSegundos}` (JWT HS256) |

Login: usuario inexistente y clave incorrecta dan el mismo `401 CREDENCIALES_INVALIDAS` (y tardan igual, se
compara contra un hash señuelo). Con la clave correcta pero el correo sin verificar responde `403 CUENTA_NO_VERIFICADA`.
Límite de intentos: tras `galileo.identity.login.max-attempts` (5) intentos de un mismo usuario dentro de
`galileo.identity.login.window` (15 min) el siguiente recibe `429 DEMASIADOS_INTENTOS_LOGIN` con cabecera
`Retry-After` (segundos) hasta que la ventana termine, aunque la clave sea correcta. El conteo no depende de que
el usuario exista (un usuario inventado se bloquea igual) y un inicio de sesión correcto lo reinicia. El contador
es en memoria (por instancia); el límite por IP corresponde a la puerta de entrada (proxy/WAF).
El JWT lleva solo el id de la cuenta (`sub`), el id opaco de la sesión (`sid`, ver «Sesiones y dispositivos»), emisor y vencimiento; no lleva datos personales.
Configuración: `JWT_SECRET` (Base64, mínimo 32 bytes; **obligatoria en `prod`**, en desarrollo se genera una
aleatoria al arrancar) y `galileo.security.jwt.access-ttl` (1 h por defecto). Aún no hay refresh token.


Verificación del correo: máximo de 5 intentos fallidos (`galileo.identity.verification.max-attempts`),
después el código se bloquea y hay que pedir otro. Errores propios (todos con `code` en el problem+json):
`CODIGO_INVALIDO` (422, mensaje fijo: no indica los intentos restantes porque delataría qué correos tienen un código pendiente), `CODIGO_EXPIRADO` (422), `CODIGO_BLOQUEADO` (422) y
`REENVIO_MUY_PRONTO` (429, con cabecera `Retry-After` en segundos). Para no revelar qué correos existen,
un correo desconocido o ya verificado recibe el mismo `CODIGO_INVALIDO` (mismo texto y, al compararse contra un
hash señuelo, mismo tiempo de respuesta) al verificar y la misma respuesta 200 (sin envío) al reenviar. Tras verificar, el front debe llamar al inicio de sesión (aún no implementado).

Contrato con el front (difiere del borrador del `RegistroDraft` en tres puntos):
- `fechaNacimiento` en ISO `yyyy-MM-dd` (el front convierte desde `DD/MM/AAAA`).
- `tipoDocumento`: `CEDULA` | `PASAPORTE`; `sexo`: `FEMENINO` | `MASCULINO`; `estadoCivil`: `SOLTERO` | `CASADO` | `OTRO`.
- No se envía `clave2`; la confirmación de contraseña se valida en el front.

Reglas: mayor de 18 años (calendario de Panamá), usuario/correo/documento únicos (también ante registros
simultáneos: el alta comprueba y guarda en un solo paso atómico, solo uno de ellos recibe 201 y los demás 409), contraseña de 8 a 64
caracteres guardada solo como hash BCrypt, código con vigencia de 10 min y espera de 60 s entre reenvíos.

Configuración (`galileo.*`): `mail.mode` = `log` (desarrollo, escribe el código en el log) o `smtp` (real;
usa `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT`, `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD`, `MAIL_FROM`).
`persistence` = `memory` (solo desarrollo). **El perfil `prod` exige `smtp` y `sqlserver`; mientras no exista
el adaptador de SQL Server la app no arranca en `prod`, a propósito.**

#### Cuentas en SQL Server (perfil `sqlserver`)

Con `SPRING_PROFILES_ACTIVE=sqlserver` las **cuentas de acceso** (`idn.Customer`, `idn.CustomerContact`, `idn.UserLogin`) se
guardan en SQL Server con JPA/Hibernate (`SqlServerUserRepository`) y sobreviven a los reinicios. Sin ese perfil la API
sigue en memoria y ni siquiera necesita base de datos (JDBC/Hibernate quedan apagados en `application.yml`).

- **El esquema es del dueño de la base** (viene en su imagen Docker, migraciones `V*.sql`): la API no crea ni altera tablas
  (`ddl-auto: none`, sin Flyway).
- **Conexión por variables de entorno** (en la práctica las trae Infisical): `SPRING_DATASOURCE_URL`
  (`jdbc:sqlserver://host:1433;databaseName=GalileoBank_Dev;encrypt=true;trustServerCertificate=true`),
  `SPRING_DATASOURCE_USERNAME` y `SPRING_DATASOURCE_PASSWORD`. También se aceptan los nombres de los secretos del
  dueño en Infisical (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`); si existen ambos, gana `SPRING_DATASOURCE_*`. Si falta la
  conexión, el arranque falla nombrando la variable que falta. El login debe pertenecer a **`rol_app_auth`**.
- **Permisos por columna:** la base solo deja a `rol_app_auth` actualizar ciertas columnas (estado, clave, correo
  verificado…); por eso las entidades usan `@DynamicUpdate` y solo escriben lo que cambia.
- Un cliente cuyo estado sea `SUSPENDED` o `CLOSED` se comporta como inexistente (login: «credenciales incorrectas»).
- La nacionalidad solo admite Panamá y la provincia debe estar en `ref.Province` (se compara sin tildes); si no,
  `422 NACIONALIDAD_NO_SOPORTADA` / `422 PROVINCIA_INVALIDA`. El celular se guarda solo con dígitos (`6123-4567` → `61234567`).
- **Pendiente** (siguientes tareas): sesiones, dispositivos y códigos de verificación siguen en memoria (`idn.DeviceSession`,
  `idn.Device`, `idn.OtpChallenge` ya existen en la base); editar el contacto desde la app lo hace en la base
  `rol_app_customer` bajo seguridad por filas, no `rol_app_auth`; y los demás módulos (cuentas, tarjetas…) aún no
  tienen adaptador de SQL Server, así que `prod` sigue sin arrancar a propósito.
- **Pruebas:** `SqlServerUsuariosIntegrationTest` levanta la imagen del dueño con Testcontainers (`galileobank-db:dev`, o la de
  `-Dgalileo.test.db-image=...`) y se conecta con un login de `rol_app_auth`. Si no hay Docker o la imagen no existe en la
  máquina, se **omite** (no falla). El mapeo `User` ↔ tablas se prueba aparte, sin Docker (`CustomerMapperTest`).

Perfil (requiere token; el cliente sale del `sub` del JWT, nunca de la URL):

| Endpoint | Qué hace |
|---|---|
| `GET /api/v1/perfil` | Datos personales y de contacto del cliente (incluye `iniciales` para el avatar y `celular` con código de país) |
| `PATCH /api/v1/perfil` | Edita `correo`, `codigoPais`, `celular` o `direccion`; solo cambia lo enviado. Un cuerpo vacío es `400`; un correo de otra cuenta es `409 CORREO_YA_REGISTRADO` |

Los datos personales (nombre, documento, nacimiento) no se editan desde la app. Cambiar el correo aún no exige confirmar el
correo nuevo con un código: mejora pendiente.

### Seguridad de la cuenta

| Endpoint | Qué hace |
|---|---|
| `GET /api/v1/seguridad` | `biometria`, `dosPasos`, `alertasAcceso`, `ultimoCambioClave` (instante) y `ultimoCambioClaveTexto` («hoy», «hace 3 meses»…). Si nunca cambió la clave vale la fecha de alta |
| `PATCH /api/v1/seguridad` | Cambia solo los interruptores enviados; un cuerpo vacío es `400`. Predeterminado: huella y alertas encendidas, dos pasos apagado |
| `POST /api/v1/seguridad/cambiar-clave` | `{ "actual", "nueva" }` (nueva de 8 a 64 caracteres). `204`. Errores: `422 CLAVE_ACTUAL_INCORRECTA`, `422 CLAVE_NUEVA_IGUAL`, `429 DEMASIADOS_INTENTOS_CLAVE` |

- La clave actual es obligatoria: un token robado, por sí solo, no basta para quedarse con la cuenta. Los intentos cuentan contra un límite propio por cliente (el mismo máximo y ventana que el login, con otra clave de contador) **antes** de comparar. El error de clave actual es `422` y no `401` a propósito: el front trata un 401 como sesión vencida.
- Cambiar la clave publica `PasswordChanged` (sin datos sensibles) y `notifications` crea el aviso de seguridad «Contraseña actualizada» (si el cliente no apagó esa categoría).
- Los cambios de cuenta usan `UserRepository.update` (atómico): un cambio de contacto simultáneo ya no puede devolver la contraseña vieja al guardar su copia.
- **Pendiente, a tener en cuenta:** `dosPasos` hoy **solo se guarda**: el inicio de sesión todavía no exige un segundo paso, así que no protege nada hasta que se implemente; `biometria` la resuelve el teléfono; las demás sesiones se cierran al cambiar la clave (ver «Sesiones y dispositivos»).

### Sesiones y dispositivos

Cada inicio de sesión abre una **sesión** y su id viaja en el token (claim `sid`, un UUID opaco: no lleva datos
personales). En cada petición el decodificador comprueba que esa sesión siga abierta, así que cerrarla invalida el
token **al instante**, aunque no haya vencido. Un token sin `sid` (o con una sesión cerrada) responde `401 NO_AUTENTICADO`.

| Endpoint | Qué hace |
|---|---|
| `GET /api/v1/dispositivos` | Lista de `{id, nombre, detalle, actual, icon, ultimoAcceso}`: la de este dispositivo primero y el resto de la más reciente a la más antigua. `detalle` es «Activo ahora» (menos de 5 min) o «Hace 2 días», «Hace 3 meses»… |
| `DELETE /api/v1/dispositivos/{id}` | Cierra la sesión de **otro** dispositivo. `204`. Errores: `404 DISPOSITIVO_NO_ENCONTRADO` (inexistente o ajeno, misma respuesta), `422 DISPOSITIVO_ACTUAL` (para salir de este dispositivo está el cierre de sesión) |
| `DELETE /api/v1/sesion` | Cierra la sesión de este dispositivo (cerrar sesión). `204`. Vive fuera de `/auth` porque esa ruta es pública y aquí hace falta saber quién cierra |

- Cambiar la contraseña (`POST /api/v1/seguridad/cambiar-clave`) cierra las sesiones de **todos los demás** dispositivos; la actual sigue abierta.
- Se conservan como máximo 10 sesiones por cliente (al iniciar sesión se descartan las vencidas y las más antiguas). La última actividad se anota como mucho una vez por minuto.
- El nombre del dispositivo sale de un vocabulario fijo («Chrome en Android», «Safari en iOS»…) deducido de la cabecera `User-Agent`; el texto del cliente nunca se copia. Es una pista para que el cliente reconozca sus sesiones, no una identificación fiable.
- **Límites a tener en cuenta:** no hay ciudad (la API no geolocaliza); las sesiones viven en memoria hasta que el dueño tenga lista la base de datos (un reinicio las cierra todas); `alertasAcceso` todavía no genera avisos al iniciar sesión.

## Módulo `support` (ayuda)

| Endpoint | Qué hace |
|---|---|
| `GET /api/v1/ayuda/faqs` | Preguntas frecuentes (`id`, `categoria`, `pregunta`, `respuesta`) |
| `GET /api/v1/ubicaciones?lat=&lng=&tipo=` | Sucursales y cajeros. Con `lat`+`lng` calcula `distanciaKm` (haversine, 1 decimal) y ordena por cercanía; `tipo` = `atm` o `sucursal` |

Son contenido de solo lectura. Hoy los catálogos están fijos en el código (datos de ejemplo del prototipo) detrás de
puertos (`FaqCatalog`, `PlaceCatalog`): cambiarlos por base de datos o un CMS no toca los casos de uso.
Si se envía solo una coordenada la API responde `422 UBICACION_INCOMPLETA`. Se omite `x`/`y` del front: eran
posiciones del mapa esquemático que desaparece con un mapa real.

## Idempotencia (`Idempotency-Key`)

Un doble toque del botón o un reenvío tras un corte de red no debe repetir una operación de dinero. En
`POST /api/v1/transferencias`, `POST /api/v1/pagos/programados` y `POST /api/v1/pagos/programados/{id}/pagar` el front
envía una cabecera `Idempotency-Key` (p. ej. un UUID generado al tocar el botón, **el mismo en los reintentos de ese
toque**):

| Situación | Respuesta |
|---|---|
| Primera vez | Se ejecuta y se guarda la respuesta (solo las 2xx) |
| Misma clave y misma solicitud | La misma respuesta, **sin ejecutar nada**, con `Idempotency-Replayed: true` |
| Misma clave con otra solicitud (otro monto, otro destino) | `422 CLAVE_IDEMPOTENCIA_REUTILIZADA` |
| Misma clave mientras la primera aún se procesa | `409 OPERACION_EN_CURSO` |
| Clave mal formada (8–100 caracteres: letras, números, `_ . : -`) | `400 CLAVE_IDEMPOTENCIA_INVALIDA` |
| Sin la cabecera | Se ejecuta como antes; con `galileo.idempotency.required=true`, `400 CLAVE_IDEMPOTENCIA_REQUERIDA` |

- Un error (saldo insuficiente, validación) **no consume la clave**: el cliente puede corregir y reintentar con la misma.
- La clave es por cliente (el `sub` del JWT): nadie puede repetir ni adivinar claves ajenas. Vence a las 24 h (`galileo.idempotency.ttl`).
- Implementación: `shared.config.IdempotencyFilter` (corre justo después de autenticar) y el puerto `shared.domain.IdempotencyStore`.
  El adaptador actual es **en memoria** (solo desarrollo: se olvida al reiniciar o con varias instancias); el de SQL Server debe
  guardar las claves en la base y reservarlas con una restricción única.
- **Front:** hoy no envía la cabecera, así que aún no está protegido; mientras no la envíe, la protección no actúa. Cuando la
  envíe en las tres operaciones se puede activar `galileo.idempotency.required=true`.

## Eventos entre módulos

## Fronteras entre módulos

Un módulo solo puede depender de otro a través de dos paquetes públicos; todo lo demás (dominio, casos de uso,
adaptadores, web) es privado:

| Paquete | Para qué | Ejemplo |
|---|---|---|
| `<módulo>.api` | Contrato **síncrono**: lo que exige respuesta inmediata y puede fallar | `accounts.api.AccountsApi.moveFunds` (saldo suficiente, cuenta válida) |
| `<módulo>.events` | Contrato **asíncrono**: reaccionar a algo que ya ocurrió | `identity.events.UserActivated` |

- La API se publica como interfaz con tipos propios (sin entidades del dominio). Si el módulo se separa como
  microservicio, solo cambia quién implementa la interfaz; los consumidores no se tocan.
- Cuando el modelo del módulo ajeno no le sirve al consumidor, este define su propio puerto y un adaptador que llama
  a la API del otro (p. ej. `cards.HolderNameProvider` → `identity.api.IdentityApi`).
- `FronterasDeModulos` (ArchUnit) lo hace cumplir en cada build para **todos** los módulos, también los futuros.
  No hay excepciones: si un módulo necesita algo de otro, o lo pide por su `api` o reacciona a un evento.

## Eventos entre módulos

Los módulos no se llaman entre sí: publican eventos (`shared.domain.DomainEvent`, nombrados en pasado y sin datos
sensibles) mediante el puerto `EventPublisher`. Hoy viajan por el bus de eventos de Spring dentro del mismo proceso;
si un módulo pasa a ser microservicio, solo cambia el adaptador (cola de mensajes). El contrato público de cada módulo
vive en su paquete `events` (p. ej. `identity.events.UserActivated`, que dispara la apertura de la cuenta de ahorros).
Con base de datos habrá que publicar después de confirmar la transacción.

## Seguridad de la API

Todo endpoint exige `Authorization: Bearer <jwt>` **salvo** la lista de `PublicPaths` (auth, ayuda, ubicaciones,
sonda de salud y documentación): se niega por defecto. Esa misma lista decide qué endpoints muestran candado en Swagger.
- Sin cookies. El único estado en el servidor es el registro de sesiones abiertas (claim `sid`), que permite cerrarlas al instante. CSRF sigue activo y se exime solo en rutas públicas y en peticiones con token Bearer (la credencial va en la cabecera, que el navegador no añade solo).
- 401 `NO_AUTENTICADO` (con `WWW-Authenticate: Bearer`) y 403 `ACCESO_DENEGADO` usan el mismo `problem+json` con `traceId`.
- **Sin CORS en la API.** El API Gateway (Kong) ya lo configura; si el backend también respondiera `Access-Control-*` habría cabeceras duplicadas
  y un navegador podría llamar a la API directamente, saltándose el gateway. Aquí nunca se emiten esas cabeceras, así que el navegador bloquea
  cualquier lectura directa. El único camino desde un navegador es Kong (CORS, límites y demás políticas se ajustan allí).
- Cabeceras seguras por defecto de Spring Security (`X-Content-Type-Options`, `Cache-Control`, ...).

## Módulo `accounts` (cuentas)

| Endpoint | Qué hace |
|---|---|
| `GET /api/v1/cuentas` | Productos del cliente autenticado: `id`, `tipo` (`ahorros`, `corriente` o `tarjeta`), `nombre`, `ultimos4`, `saldo`, `esDisponible` (solo tarjeta) |

- Al verificar el correo, `identity` publica `UserActivated` y `accounts` abre la **cuenta de ahorros** (saldo 0; idempotente).
- El id del cliente sale siempre del token (`AuthenticatedUser.idOf(principal)`), nunca de la URL: nadie puede pedir cuentas ajenas.
- El número completo (10 dígitos, aleatorio) nunca sale de la API; el cliente solo ve los últimos 4.
- El saldo total de la pantalla de inicio lo calcula el front sumando lo que no tiene `esDisponible` (una tarjeta es crédito disponible).
- Cuenta corriente y tarjeta se abrirán con su propio flujo (tarjetas / solicitud de productos).

## Módulo `movements` (movimientos)

| Endpoint | Qué hace |
|---|---|
| `GET /api/v1/movimientos` | Movimientos del cliente autenticado, del más reciente al más antiguo: `id`, `titulo`, `categoria`, `monto` (negativo = gasto), `grupo`, más `cuentaId` y `fecha` (UTC) |

Parámetros opcionales: `cuentaId` (el `id` de `/cuentas`) y `filtro` = `todos` (por defecto), `ingresos` o `gastos`, sin importar mayúsculas. Un `filtro` desconocido o un `cuentaId` que no es un id da `400`.

- `grupo` ("Hoy", "Ayer", "1 de diciembre", y "1 de diciembre de 2025" si es de otro año) lo calcula la API en **hora de Panamá**, no en UTC, para que una compra de las 9 p. m. no caiga en el día equivocado.
- El id del cliente sale siempre del token; pedir la `cuentaId` de otro cliente devuelve lista vacía, sin delatar que existe.
- El módulo no conoce las clases de `accounts`: guarda el id de la cuenta como referencia. Los movimientos nacen de eventos: `movements` escucha `transfers.events.TransferCompleted` y `payments.events.PaymentCompleted` y los asienta con `RecordMovementUseCase`, que pone la hora del servidor. Quien opera (transferencias, pagos) solo cuenta qué pasó; cómo se ve en el estado de cuenta lo decide `movements`.
- Los movimientos del mismo instante salen con el último asentado primero (el orden de llegada, no el id: los UUIDv7 son aleatorios dentro del mismo milisegundo).
- Los crean las transferencias; pagos y tarjetas se sumarán. Todavía no hay paginación.

## Módulo `transfers` (transferencias)

| Endpoint | Qué hace |
|---|---|
| `POST /api/v1/transferencias` | Ejecuta una transferencia y devuelve el comprobante (`201`) |
| `GET /api/v1/transferencias/comisiones` | Comisión de cada modo, para mostrarla antes de confirmar: `propias` 0.00, `terceros` 0.00, `otros` 0.25 |

Cuerpo del `POST`: `modo` (`propias`, `terceros` u `otros`), `origenId` (el `id` de `/cuentas`), `destino`, `monto` (USD, hasta 2 decimales, mayor que 0) y `concepto` (opcional, hasta 140). **Qué es `destino` depende del modo** (el front hoy manda un texto libre; debe cambiar a esto):

| Modo | `destino` |
|---|---|
| `propias` | el `id` de otra cuenta tuya |
| `terceros` | el número de cuenta de 10 dígitos de otro cliente de Galileo BANK |
| `otros` | texto del destino en el otro banco (3 a 60 caracteres) |

Respuesta: `modo`, `origenId`, `destino` (cuenta enmascarada, p. ej. «Cuenta de ahorros •••• 4821», o el texto del otro banco), `monto`, `concepto`, `comision`, `total` (monto + comisión), `referencia` (`GB` + 8 dígitos) y `fecha`.

- La **comisión la fija el servidor** según el modo; el cliente no puede mandarla. El origen paga `monto + comision`; el destino recibe `monto`.
- Solo se puede enviar desde cuentas de **depósito** propias (no desde la tarjeta). El saldo se comprueba **dentro** de la operación atómica de `accounts` (`AccountRepository.update`), así que cien transferencias simultáneas nunca gastan el mismo saldo dos veces.
- **Límites** (solo a terceros y otros bancos; entre cuentas propias no hay): máximo por transferencia **5000.00** (`422 LIMITE_POR_TRANSFERENCIA`) y acumulado por día **10000.00** (`422 LIMITE_DIARIO`, el mensaje dice cuánto le queda hoy). «El día» es el de `America/Panama`. Se ajustan por ambiente: `galileo.transfers.limits.per-transfer`, `.per-day` y `.zone` (p. ej. `GALILEO_TRANSFERS_LIMITS_PERDAY`). Se revisan antes de mover dinero y, por cliente, en un solo paso con el guardado; con varias instancias o SQL Server debe ser una transacción serializable o una reserva de cupo en la base.
- Errores `422`: `SALDO_INSUFICIENTE`, `CUENTA_ORIGEN_INVALIDA`, `DESTINO_NO_VALIDO`, `LIMITE_POR_TRANSFERENCIA` y `LIMITE_DIARIO`. Este último es **el mismo** para destino inexistente, de tarjeta, igual al origen o mal formado: no sirve para adivinar números de cuenta, y el número completo de un tercero nunca se guarda ni se devuelve.
- Cada transferencia publica `TransferCompleted` y `movements` asienta sus movimientos: una línea para quien paga (`monto + comision`) y, si el destino es de Galileo BANK, «Transferencia recibida» para quien recibe.
- `accounts` publica `AccountsApi.moveFunds` (mover dinero entre cuentas) como puerta de entrada para este módulo y para los pagos.
- **Depósitos:** el dinero entra con `AccountsApi.deposit` (canales internos: ventanilla, cajero, red interbancaria), **sin endpoint público**: acuñar saldo no puede estar al alcance de un cliente. Publica `accounts.events.FundsDeposited`; `movements` lo asienta como «Ingreso» y `notifications` avisa. Solo falla con `CUENTA_NO_ENCONTRADA` o `CUENTA_DEPOSITO_INVALIDA` (tarjeta). Las integraciones reales de esos canales las define el dueño.
- **Saldo de prueba (solo desarrollo):** con persistencia en memoria, `galileo.dev.funds.initial-balance` (o `GALILEO_DEV_FUNDS_INITIALBALANCE`) deposita ese saldo en la cuenta de ahorros de cada cliente que se activa, para probar transferencias y pagos de punta a punta. Sin valor no deposita nada, y con SQL Server (perfil `prod`) el oyente ni se crea.
- Pendiente: mientras la persistencia sea en memoria, la transferencia no es transaccional entre cuentas y movimientos (con SQL Server debe ir en una sola transacción).

## Módulo `cards` (tarjetas)

| Endpoint | Qué hace |
|---|---|
| `GET /api/v1/tarjetas` | Tarjetas del cliente: `id`, `tipo` (`debito` o `credito`), `red`, `ultimos4`, `titular`, `vence` (`MM/AA`), `bloqueada`, `comprasEnLinea`, `internacional` y, solo en crédito, `limite` y `disponible` |
| `PATCH /api/v1/tarjetas/{id}` | Cambia solo los interruptores enviados (`bloqueada`, `comprasEnLinea`, `internacional`). Un cuerpo vacío es `400`; una tarjeta ajena o inexistente es `404 TARJETA_NO_ENCONTRADA` (el mismo error) |

- Al verificar el correo, `identity` publica `UserActivated` y `cards` emite la **tarjeta de débito** VISA (idempotente, vigencia de 5 años, con compras en línea y sin uso internacional). El evento no lleva datos personales: el nombre del titular se pide a `identity` por `GetHolderNameUseCase`, que devuelve solo un texto (`ANA MORALES`).
- **Solo se guardan los últimos 4 dígitos.** El número completo lo maneja el procesador de tarjetas y no debe existir en nuestra base de datos ni en los logs.
- El id del cliente sale siempre del token. El `PATCH` es atómico (`CardRepository.update`): dos cambios simultáneos de interruptores distintos no se pisan.
- Pendiente: la tarjeta de **crédito** (el modelo y la respuesta ya la soportan, pero nada la emite: llegará con la solicitud de productos) y los demás interruptores no se aplican todavía a compras reales porque aún no hay compras.

## Módulo `notifications` (notificaciones)

| Endpoint | Qué hace |
|---|---|
| `GET /api/v1/notificaciones` | Bandeja del cliente, de la más reciente a la más antigua: `id`, `tipo`, `titulo`, `detalle`, `hora`, `grupo`, `leida`, `fecha` |
| `PATCH /api/v1/notificaciones/{id}/leida` | Marca una como leída (idempotente). Ajena o inexistente: `404 NOTIFICACION_NO_ENCONTRADA` |
| `PATCH /api/v1/notificaciones/leidas` | Marca todas como leídas (`204`, idempotente) |
| `GET /api/v1/notificaciones/preferencias` | `push`, `correo`, `sms` y las categorías `movimientos`, `pagos`, `seguridad`, `promociones` |
| `PATCH /api/v1/notificaciones/preferencias` | Cambia solo los interruptores enviados; un cuerpo vacío responde `400` |

- Las notificaciones **nacen de eventos**: `movements` publica `MovementRecorded` (sin datos personales) y este módulo crea el aviso «Dinero recibido» / «Cargo en tu cuenta». Los módulos no se llaman entre sí.
- Si el cliente apagó la categoría `movimientos`, el aviso no se crea. Predeterminado: push, correo, movimientos, pagos y seguridad activos; sms y promociones apagados.
- `grupo` («Hoy», «Ayer», día de la semana o «1 de diciembre») y `hora` se calculan en la zona del banco (America/Panama).
- Pendiente: el envío real por push, correo y SMS (hoy solo hay bandeja); los avisos de `pago` (por vencer) y `seguridad` ya se crean desde sus módulos.

## Módulo `contacts` (contactos frecuentes)

Las personas a las que el cliente ya le envió dinero, para la fila «Contactos frecuentes» de transferir. **Se arma sola**: `contacts` escucha `transfers.events.TransferCompleted` y anota al receptor cuando es otro cliente de Galileo BANK (las transferencias a otros bancos y entre cuentas propias no cuentan, porque no hay a quién anotar). No hay que agregar ni borrar contactos.

- `GET /api/v1/contactos/frecuentes?limite=8` (1 a 20) devuelve `[{ id, nombre, iniciales, tone }]`, igual que `Contact` del front: los de más envíos primero y, a igual cantidad, el más reciente. `id` es el del cliente receptor; `tone` (`blue|gold|green|navy`) se deduce del id, así que el color no cambia de un día a otro.
- El nombre lo da `identity.api.IdentityApi` y se muestra en formato título («Luis Pérez»). Se refresca en cada envío.
- Los eventos son síncronos y el dinero ya se movió: si anotar el contacto falla, se registra un aviso en el log y **la transferencia no se rompe**.
- Pendiente: el contacto no trae el número de cuenta (el evento de transferencias no lo lleva a propósito), así que «enviar de nuevo» desde el contacto necesita decidir antes si el banco guarda cuentas de terceros; y el adaptador de SQL Server.

## Módulo `chat` (chats entre clientes)

Mensajería 1 a 1 entre clientes de Galileo BANK, con el contrato de `ChatSummary` y `ChatMessage` del front. Alcance de esta primera versión: **mensajes de texto y tarjetas de transferencia**, con consulta periódica (*polling*), sin WebSockets. Grupos, fotos, archivos, stickers, GIF y voz quedan para después.

**Regla clave: solo se puede chatear con quien ya hubo una transferencia** (en cualquier sentido). La conversación nace sola cuando `chat` recibe `transfers.events.TransferCompleted` entre dos clientes de Galileo BANK, y la tarjeta de esa transferencia es su primer mensaje. Así un desconocido no puede escribirle a cualquiera. Hay una sola conversación por pareja. Las transferencias a otros bancos y entre cuentas propias no abren chat.

| Endpoint | Qué hace |
|---|---|
| `GET /api/v1/chats` | Mis chats, el de actividad más reciente primero: `{ id, nombre, iniciales, tone, ultimo, hora, noLeidos, contactoId, fecha }`. `contactoId` es el mismo `id` de `/contactos/frecuentes`. |
| `GET /api/v1/chats/{id}/mensajes?despues=N&limite=50` | Del más viejo al más nuevo. Sin `despues`, los últimos (1 a 100); con `despues=N`, solo los de `orden` mayor: el front pregunta «¿hay algo nuevo?» cada pocos segundos. **No** marca como visto. |
| `POST /api/v1/chats/{id}/mensajes` | `{ "texto": "…" }` (hasta 1000 caracteres) → `201` con el mensaje. El remitente sale del token. |
| `POST /api/v1/chats/{id}/visto` | `204`; deja todo visto (`noLeidos` vuelve a 0). Se puede repetir. |

- Mensaje: `{ id, de: "yo"|"otro", hora, tipo: "texto"|"transferencia", texto | monto + cuenta, orden, fecha }`. Los campos que no aplican al tipo no se envían. `hora` va en hora de Panamá (`8:05`); en la lista, la hora si fue hoy, «Ayer» o `3/12`.
- La tarjeta lleva la cuenta destino **enmascarada** (`Cuenta de ahorros •••• 4444`), nunca el número completo.
- Errores: `404 CHAT_NO_ENCONTRADO` (el mismo si no existe o no es tuyo), `400 VALIDACION_FALLIDA` (texto vacío o de más de 1000), `422 MENSAJE_VACIO` / `MENSAJE_MUY_LARGO` desde el caso de uso.
- Lo leído se lleva por número de mensaje, no por hora. Los eventos son síncronos y el dinero ya se movió: si dejar la tarjeta en el chat falla, se registra un aviso y **la transferencia no se rompe**.
- Pendiente: avisar de un mensaje nuevo (necesita los canales push), limitar la frecuencia de envío, el adaptador de SQL Server (el número de mensaje será una secuencia por conversación con clave única) y bloquear/silenciar.

## Módulo `payments` (pagos de servicios)

| Endpoint | Qué hace |
|---|---|
| `GET /api/v1/pagos/categorias` | Cuadrícula de la pantalla «Pagos»: `id`, `nombre`, `icon` (electricidad, agua, internet y TV, telefonía, tarjetas, préstamos) |
| `GET /api/v1/pagos/proximos` | Pagos programados del cliente, del que vence primero al que vence después: `id`, `titulo`, `vence` («Vence el 10 de dic.», «Vence hoy», «Venció el 3 de dic.»), `monto`, más `categoriaId`, `referencia` y `fechaVencimiento` |
| `POST /api/v1/pagos/programados` | Programa un pago: `categoriaId`, `referencia` (contrato/NIS, ≤ 40), `monto` (≥ 0.01, 2 decimales), `vence` (`AAAA-MM-DD`). `201` |
| `DELETE /api/v1/pagos/programados/{id}` | Cancela un pago programado (`204`). Ajeno o inexistente: `404 PAGO_NO_ENCONTRADO` |
| `POST /api/v1/pagos/programados/{id}/pagar` | Cobra el pago de una cuenta de depósito propia (`{ "origenId": "<id de /cuentas>" }`). Devuelve el comprobante: `id`, `titulo`, `referencia`, `monto`, `origenId`, `fecha` |

- Programar **no mueve dinero**: solo agrega el pago a «Próximos pagos». Pagar descuenta el saldo con `AccountsApi.moveFunds` (sin comisión, el dinero sale hacia el proveedor) y publica `PaymentCompleted`, con lo que `movements` asienta «Pago de Electricidad», categoría `Servicios`, que además genera el aviso «Cargo en tu cuenta».
- **Sin doble cobro:** el pago se reclama con una operación atómica antes de mover el dinero; si el cliente toca dos veces el botón, solo una petición cobra y la otra responde `404`. Si el cobro falla (`SALDO_INSUFICIENTE`, `CUENTA_ORIGEN_INVALIDA`) el pago vuelve a la lista.
- Errores `422`: `CATEGORIA_NO_VALIDA`, `FECHA_VENCIMIENTO_INVALIDA` (desde hoy en Panamá y dentro de 366 días), `LIMITE_PAGOS_PROGRAMADOS` (50 pendientes por cliente, para que una cuenta no llene la memoria), y al pagar `SALDO_INSUFICIENTE` o `CUENTA_ORIGEN_INVALIDA`.
- **Historial:** `GET /api/v1/pagos/historial?limite=50` (1 a 100) devuelve los pagos ya cobrados del cliente, el más reciente primero, con el mismo contrato que el comprobante de pagar (`PagoRealizadoResponse`). El comprobante se guarda antes de avisar a `movements`. Solo se guardan los cobros que de verdad se hicieron.
- **Recordatorio «tu pago vence pronto»:** un proceso periódico (`DuePaymentsReminderJob`, cada hora) busca los pagos programados que vencen en los próximos 3 días —o ya vencieron sin pagarse— y publica `payments.events.PaymentDueSoon` **una sola vez por pago**; `notifications` lo recibe y deja un aviso de tipo `pago` («Pago por vencer · Electricidad · $38.75 · vence mañana»), salvo que el cliente haya apagado la categoría «pagos». El aviso nunca lleva la referencia del cliente ante el proveedor. Se ajusta con `galileo.payments.reminders.enabled` (por defecto `true`), `.days-before` (3, de 0 a 30), `.zone` (`America/Panama`), `.interval` (`PT1H`) e `.initial-delay` (`PT1M`). Si un oyente falla, el aviso se libera y se reintenta en la próxima corrida. Con varias instancias, el registro de avisos (`PaymentReminderLog.claim`) debe ser atómico en la base (clave única por pago) para que no se repita.
- Pendiente: mientras la persistencia sea en memoria, el cobro no es transaccional entre `accounts` y `movements`.
- Las categorías están fijas en el código (`StaticPaymentCategoryCatalog`) detrás de un puerto; cuando haya convenios con proveedores se cambia por la base de datos.

## Formato de errores

Todo error se devuelve como `application/problem+json` (RFC 9457) con el mismo formato:

```json
{
  "title": "Unprocessable Content",
  "status": 422,
  "detail": "No tienes saldo suficiente.",
  "code": "SALDO_INSUFICIENTE",
  "traceId": "4bf92f3577b34da6a3ce929d0e0e4736"
}
```

| Situación | HTTP | `code` |
|---|---|---|
| Regla de negocio violada | 422 | definido por la regla (`SALDO_INSUFICIENTE`…) |
| Recurso inexistente | 404 | definido por el módulo |
| Conflicto con el estado actual | 409 | definido por el módulo |
| Datos inválidos | 400 | `VALIDACION_FALLIDA` (+ lista `errors` por campo) |
| JSON mal formado, método no permitido… | 4xx | `PETICION_INVALIDA` |
| Error inesperado | 500 | `ERROR_INTERNO` (sin detalles internos) |

El front debe decidir por `code`, no por el texto. `traceId` permite a soporte encontrar la traza y los logs.

## Núcleo compartido (`shared`)

- `Money`: dinero en USD con `BigDecimal` y 2 decimales; rechaza más decimales en vez de redondear.
- `DomainException` y subtipos: errores de negocio sin dependencia de HTTP.
- `IdGenerator` / `UuidV7Generator`: ids UUID v7 (ordenables por hora). En SQL Server guardarlos como
  `BINARY(16)` o `CHAR(36)`; `UNIQUEIDENTIFIER` ordena distinto y perdería la ventaja.
- `Clock` inyectable (UTC) para que las reglas con fechas sean testeables.

## Pipeline (GitHub Actions)

| Workflow | Cuándo | Qué exige |
|---|---|---|
| `ci.yml` | PR y push a `develop`, `staging`, `main` | `mvnw verify` (pruebas + cobertura ≥ 80 % + reglas Enforcer), escaneo de secretos (gitleaks), revisión de dependencias, build de la imagen y escaneo Trivy (HIGH/CRITICAL) |
| `codeql.yml` | PR, push y semanal | Análisis estático de seguridad del código Java |
| `cd.yml` | push a `staging` y `main` | Publica la imagen en `ghcr.io`; `main` usa el environment `production` con aprobación manual |

Para que sea estricto hay que activar en GitHub (*Settings → Branches*) la protección de `develop`, `staging` y `main`:
PR obligatorio, checks de `ci.yml` y `codeql.yml` como requeridos y sin push directo.

## Flujo de ramas

`feature/*` → `develop` → `staging` (QA) → `main` (producción). Cada rama de feature incluye sus
pruebas unitarias y pasa el pipeline antes de fusionarse.
