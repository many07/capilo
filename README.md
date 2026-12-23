# Capilo

Página web para agendar citas en salones de belleza.

- Los **clientes** eligen fecha y hora en la página pública del negocio y envían una solicitud;
  elegir el servicio es opcional (sin servicio, la cita ocupa 1 hora). Con el enlace que reciben
  consultan si quedó Pendiente, Confirmada o Rechazada.
- Los **gestores** crean su cuenta en tres pasos (correo y cédula o pasaporte; nombre de usuario,
  nombre completo y contraseña; teléfono dominicano) y la confirman con un código de 6 dígitos que
  llega al teléfono (por WhatsApp, o por SMS si WhatsApp falla). Ingresan con su **usuario o
  teléfono** y su contraseña.
- Ya con la cuenta activa, agregan uno o varios **negocios** (nombre, dirección y RNC opcional), que
  se crean con 11 servicios por defecto y abiertos todos los días de 9:00 a.m. a 6:00 p.m., y
  administran servicios, horarios, bloqueos, cupo por hora, solicitudes y reservas manuales (también sin servicio, de 1 hora). Desde "Mi perfil" pueden validar su correo (opcional).
- La gestión de cada negocio se navega con un menú lateral a la izquierda (grupos Gestión y Facturación).
  En **Facturación** cada negocio arma facturas simples con sus servicios (el precio se puede escribir o
  cambiar solo para esa factura), numeradas 1, 2, 3… Los precios incluyen el ITBIS de 18 %, que la
  factura separa del subtotal. Se descargan en PDF y dicen "Documento sin valor fiscal" (no llevan NCF).
  La factura puede llevar el teléfono del cliente (opcional). En **Historial de clientes** se buscan,
  por teléfono, por nombre o por ambos, todos los servicios facturados a un cliente, con su total.
- El **administrador** de la plataforma da o quita acceso a negocios y bloquea cuentas.

Toda la interfaz está en español y funciona en celular y en escritorio. Las horas usan la zona
`America/Santo_Domingo`.

## Estructura

| Carpeta | Contenido |
|---------|-----------|
| `backend/` | API en Quarkus 3 (Java 21) con PostgreSQL; sirve también el frontend |
| `frontend/` | Interfaz en Angular |
| `specs/001-capilo-booking-v0/` | Especificación, plan, contratos y guía de validación de la V0 |
| `specs/003-account-signup-businesses/` | Cuenta con teléfono confirmado y negocios agregados después del registro |
| `specs/004-friendly-signup-username/` | Registro en tres pasos, nombre de usuario y negocio sin lista de servicios |
| `specs/005-default-opening-hours/` | Horario por defecto al agregar un negocio |
| `specs/006-simple-invoicing/` | Facturación simple con ITBIS incluido y descarga en PDF |
| `specs/007-client-service-history/` | Teléfono del cliente en la factura e historial de servicios por cliente |
| `specs/008-optional-booking-service/` | Pedir cita o crear reserva manual sin elegir un servicio (1 hora) |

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
| `CAPILO_ADMIN_PHONE`, `CAPILO_ADMIN_EMAIL`, `CAPILO_ADMIN_PASSWORD` | Crear el administrador inicial (solo si aún no existe uno). Su usuario es `admin`; ingresa con él o con el teléfono (10 dígitos, 809/829/849) | Para tener administrador |
| `CAPILO_SESSION_KEY` | Cifrar la cookie de sesión (32 caracteres o más) | En producción |
| `CAPILO_TWILIO_ACCOUNT_SID`, `CAPILO_TWILIO_AUTH_TOKEN` | Cuenta de Twilio para enviar los códigos al teléfono | En producción (en desarrollo el envío se simula y el código aparece en el log como `[mensaje simulado]`; en las pruebas no sale nada) |
| `CAPILO_TWILIO_WHATSAPP_FROM`, `CAPILO_TWILIO_WHATSAPP_TEMPLATE_SID` | Remitente de WhatsApp y plantilla *Authentication* aprobada | En producción |
| `CAPILO_TWILIO_SMS_FROM` | Remitente de los SMS (respaldo y reenvíos) | En producción |
| `QUARKUS_DATASOURCE_JDBC_URL`, `QUARKUS_DATASOURCE_USERNAME`, `QUARKUS_DATASOURCE_PASSWORD` | Base de datos PostgreSQL | En producción o sin Docker |
| `QUARKUS_MAILER_HOST`, `QUARKUS_MAILER_PORT`, `QUARKUS_MAILER_USERNAME`, `QUARKUS_MAILER_PASSWORD`, `QUARKUS_MAILER_FROM` | Servidor SMTP para el código que valida el correo desde "Mi perfil" | En producción (en desarrollo el correo se simula y el código aparece en el log; en las pruebas no sale ningún correo) |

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

> **Spec 003:** la migración `V3__account_phone_businesses.sql` **vacía la base de desarrollo** la
> primera vez que arranca (cuentas, negocios y reservas anteriores eran solo de prueba). Arranca con
> `CAPILO_ADMIN_PHONE`, `CAPILO_ADMIN_EMAIL` y `CAPILO_ADMIN_PASSWORD` para recrear el administrador.
>
> **Spec 004:** la migración `V4__username.sql` **vuelve a vaciar la base de desarrollo** y agrega el
> nombre de usuario a las cuentas. El administrador se recrea al arrancar con el usuario `admin`.
>
> **Spec 006:** la migración `V5__invoices.sql` solo agrega las tablas de facturas; los datos existentes
> se conservan.
>
> **Spec 007:** la migración `V6__invoice_client_phone.sql` solo agrega a las facturas la columna
> opcional del teléfono del cliente; las facturas existentes quedan sin teléfono.
>
> **Spec 008:** la migración `V7__booking_optional_service.sql` solo vuelve opcional el servicio de
> las citas; las citas existentes conservan el suyo.

Para ver los datos con DBeaver, pgAdmin o `psql`: servidor `localhost`, puerto `5434`, base `capilo`,
usuario `capilo` y la clave de `backend/.env`. Para borrar todos los datos y empezar de cero:
`docker compose -f backend/compose.db.yml down -v`.

## Validar

Las guías [specs/001-capilo-booking-v0/quickstart.md](specs/001-capilo-booking-v0/quickstart.md) y
[specs/003-account-signup-businesses/quickstart.md](specs/003-account-signup-businesses/quickstart.md)
describen recorridos que cualquier persona puede seguir usando la app para comprobar cada criterio
de aceptación.
