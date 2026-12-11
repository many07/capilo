# Capilo

Página web para agendar citas en salones de belleza (versión V0).

- Los **clientes** eligen servicio, fecha y hora en la página pública del negocio y envían una
  solicitud; con el enlace que reciben consultan si quedó Pendiente, Confirmada o Rechazada.
- Los **gestores** se registran con su negocio, confirman su correo con un código de 6 dígitos y
  administran servicios, horarios, bloqueos, cupo por hora, solicitudes y reservas manuales.
- El **administrador** de la plataforma da o quita acceso a negocios y bloquea cuentas.

Toda la interfaz está en español y funciona en celular y en escritorio. Las horas usan la zona
`America/Santo_Domingo`.

## Estructura

| Carpeta | Contenido |
|---------|-----------|
| `backend/` | API en Quarkus 3 (Java 21) con PostgreSQL; sirve también el frontend |
| `frontend/` | Interfaz en Angular |
| `specs/001-capilo-booking-v0/` | Especificación, plan, contratos y guía de validación |

## Requisitos

- JDK 21
- Node.js LTS (Quarkus lo usa para compilar el frontend)
- Docker en marcha. En desarrollo la base de datos es **permanente**: un contenedor `capilo-db`
  (PostgreSQL 18, puerto 5434) que guarda los datos en el volumen `capilo-db-data` y arranca solo con
  Docker Desktop. Las pruebas automáticas usan siempre un PostgreSQL temporal aparte.

## Variables de entorno

Las claves nunca se escriben en archivos del repositorio: se pasan como variables de entorno.

| Variable | Para qué | ¿Obligatoria? |
|----------|----------|---------------|
| `CAPILO_DB_PASSWORD` | Clave de la base de datos de desarrollo; va en `backend/.env` (ver `backend/.env.example`) | En desarrollo |
| `CAPILO_ADMIN_EMAIL`, `CAPILO_ADMIN_PASSWORD` | Crear el administrador inicial (solo si aún no existe uno) | Para tener administrador |
| `CAPILO_SESSION_KEY` | Cifrar la cookie de sesión (32 caracteres o más) | En producción |
| `CAPILO_PUBLIC_URL` | Dirección pública usada en los enlaces de los correos (por defecto `http://localhost:8080`) | En producción |
| `QUARKUS_DATASOURCE_JDBC_URL`, `QUARKUS_DATASOURCE_USERNAME`, `QUARKUS_DATASOURCE_PASSWORD` | Base de datos PostgreSQL | En producción o sin Docker |
| `QUARKUS_MAILER_HOST`, `QUARKUS_MAILER_PORT`, `QUARKUS_MAILER_USERNAME`, `QUARKUS_MAILER_PASSWORD`, `QUARKUS_MAILER_FROM` | Servidor SMTP para el código de registro y para restablecer contraseñas | En producción (en desarrollo el correo se simula y el código o el enlace aparecen en el log; en las pruebas no sale ningún correo) |

## Cómo ejecutar

La primera vez, crea la base de datos de desarrollo (después arranca sola con Docker Desktop):

```bash
cp backend/.env.example backend/.env    # y escribe una clave en CAPILO_DB_PASSWORD
docker compose -f backend/compose.db.yml up -d
```

Luego:

```bash
cd backend
./mvnw quarkus:dev     # app completa en http://localhost:8080
./mvnw test            # pruebas automáticas
./mvnw package         # compilación para producción (target/quarkus-app/)
```

En Windows usa `mvnw.cmd` en lugar de `./mvnw`.

Para ver los datos con DBeaver, pgAdmin o `psql`: servidor `localhost`, puerto `5434`, base `capilo`,
usuario `capilo` y la clave de `backend/.env`. Para borrar todos los datos y empezar de cero:
`docker compose -f backend/compose.db.yml down -v`.

## Validar

La guía [specs/001-capilo-booking-v0/quickstart.md](specs/001-capilo-booking-v0/quickstart.md)
describe recorridos que cualquier persona puede seguir usando la app para comprobar cada criterio
de aceptación.
