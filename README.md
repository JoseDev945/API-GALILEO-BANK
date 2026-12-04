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

## Flujo de ramas

`feature/*` → `develop` → `staging` (QA) → `main` (producción). Cada rama de feature incluye sus
pruebas unitarias y pasa el pipeline antes de fusionarse.
