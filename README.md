# Galileo BANK API

API REST (Java 21 + Spring Boot) de la banca móvil Galileo BANK. Monolito modular preparado para evolucionar a microservicios.

## Ejecutar

```powershell
.\mvnw.cmd spring-boot:run      # desarrollo
.\mvnw.cmd test                 # pruebas unitarias
docker build -t galileo-bank-api .
```

- Salud: `GET /actuator/health`
- Documentación OpenAPI (solo fuera de `prod`): `/swagger-ui.html` y `/v3/api-docs`

## Configuración y secretos

Ningún secreto vive en el repositorio. La conexión a SQL Server y la clave JWT se inyectan como
variables de entorno desde el gestor de secretos.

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
