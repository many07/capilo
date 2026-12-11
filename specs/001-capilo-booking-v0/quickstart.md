# Quickstart: validar Capilo V0

Guía para levantar la app y comprobar los criterios de aceptación **usando solo la app**
(Principio IV). Detalles de la API en [contracts/rest-api.md](contracts/rest-api.md); modelo en
[data-model.md](data-model.md).

## Requisitos

- JDK 21
- Node.js LTS (lo usa Quinoa para compilar Angular)
- Docker en marcha (Dev Services crea un PostgreSQL temporal en desarrollo y pruebas), **o** un
  PostgreSQL 16+ propio indicado con `QUARKUS_DATASOURCE_JDBC_URL`, `…_USERNAME`, `…_PASSWORD`

## Variables de entorno

| Variable | Para qué | En desarrollo |
|----------|----------|---------------|
| `CAPILO_ADMIN_EMAIL`, `CAPILO_ADMIN_PASSWORD` | Crear el administrador inicial | Obligatorias |
| `CAPILO_SESSION_KEY` | Cifrar la cookie de sesión (≥ 32 caracteres) | Solo en producción; en desarrollo se genera una al arrancar |
| `QUARKUS_MAILER_*` | SMTP para restablecer contraseña | No hace falta: el correo es simulado y aparece en el log |

Nunca se escriben en archivos del repositorio (Principio V).

## Levantar

```bash
cd backend
./mvnw quarkus:dev        # backend + frontend en http://localhost:8080
./mvnw test               # pruebas automáticas del backend
```

## Recorridos de validación

Para cada recorrido, repetir en una ventana de escritorio y en modo celular (360 px de ancho) y
comprobar que no hay desplazamiento horizontal (SC-007, RF-30) y que todo el texto está en español
(RF-29).

### 1. Registro y primer negocio (CA-35, CA-36)

1. Abrir `/registro`, crear el gestor **Ana** con el negocio **Salón Luna** → pide el código de 6
   dígitos enviado al correo (en desarrollo aparece en el log como `[correo simulado] Código para…`);
   al escribirlo entra a su agenda. Detalles de la verificación en
   [specs/002-registration-otp/quickstart.md](../002-registration-otp/quickstart.md).
2. Repetir el registro con el mismo correo → mensaje de correo ya registrado.

### 2. Configuración del negocio (CA-03–CA-06, CA-15, CA-22, CA-23, CA-40, CA-41)

1. Servicios: crear **Corte** (45 min, RD$ 500) y **Diagnóstico** (30 min, 0). Intentar uno sin
   nombre, con duración 0 o precio negativo → se indica el dato a corregir.
2. Horarios: lunes 9:00–12:00 y 13:00–17:00. Intentar 11:00–13:00 → "se solapan". Intentar
   10:00–9:00 → rechazado.
3. Cupo: intentar 0, -1 y 1.5 → rechazado; guardar 1.
4. Cronometrar los pasos 1–3 desde cero: menos de 10 minutos (SC-002).

### 3. Solicitud del cliente final (CA-05, CA-11–CA-14, CA-39, SC-001, SC-006)

1. En una ventana privada abrir `/n/salon-luna` → se ven los servicios con duración y precio.
2. Elegir **Corte** un lunes futuro: aparece 11:15 y no aparece 11:30 (CA-05).
3. Enviar sin teléfono, o con teléfono `123` → se indica el dato a corregir.
4. Enviar a las 10:00 con nombre y teléfono válido → mensaje "a la espera de aprobación" y un
   enlace de estado. Solo se pidieron nombre y teléfono. Menos de 2 minutos en total.
5. Abrir el enlace → estado **Pendiente**.

### 4. Aprobar y rechazar (CA-17, CA-24–CA-27, CA-34, CA-39)

1. Desde otra ventana privada pedir también **Corte** el mismo lunes a las 10:00 → queda
   Pendiente (CA-17).
2. Como Ana, en la agenda ver ambas pendientes con nombre, teléfono, servicio y horario.
3. Aprobar la primera → **Confirmada**. Aprobar la segunda → sigue Pendiente con "El cupo de esa
   hora está agotado." (CA-26).
4. Rechazar la segunda → **Rechazada**, sale de pendientes.
5. Abrir los enlaces de estado de ambas → Confirmada y Rechazada.

### 5. Reserva manual y cupo por hora (CA-16, CA-19–CA-21)

1. Agregar el horario del martes 9:00–17:00. Reserva manual de **Corte** un martes futuro a las
   10:45 → Confirmada 10:45–11:30.
2. Otra reserva manual el martes a las 10:00 → "El cupo de esa hora está agotado." y los datos
   siguen en el formulario. A las 11:00 → se confirma (la de 10:45 no cuenta en 11:00–12:00).
3. Reserva manual fuera del horario o sobre un bloqueo → motivo y datos conservados.

### 6. Bloqueos (CA-07–CA-10)

1. Bloquear un lunes futuro de 14:00 a 15:00 sin razón, y un viernes completo con razón
   "Feriado".
2. Intentar un bloqueo con fin anterior al inicio → rechazado.
3. Con **Diagnóstico** (30 min), ese lunes en la página pública: 13:30 aparece (termina justo al
   empezar el bloqueo), 13:45 no (se cruza), 15:00 sí (empieza justo al terminar) — mismo caso que
   CA-09 desplazado dentro del horario de atención. Eliminar el bloqueo → 13:45 vuelve a aparecer
   (CA-10).

### 7. Agenda por rango (CA-01, CA-02)

1. Con reservas 8:00–9:00 y 9:30–10:30 del mismo día, filtrar 10:00–11:00 → solo 9:30–10:30.

### 8. Administración y accesos (CA-28–CA-33, CA-37, CA-38, SC-005)

1. Registrar un segundo gestor **Beto** con **Barbería Sol**.
2. Ingresar como administrador → ver ambos negocios con sus gestores.
3. Con Beto, escribir a mano la dirección de la agenda de Salón Luna → acceso denegado (SC-005).
4. Como admin, dar a Beto acceso a Salón Luna → Beto lo ve y lo gestiona. Revocarlo con la sesión
   de Beto abierta → su siguiente acción en Salón Luna se deniega; Barbería Sol sigue funcionando.
5. Con Beto, abrir `/admin` → acceso denegado.
6. Cerrar sesión y abrir la agenda → pide ingresar.
7. Como admin, bloquear a Beto con su sesión abierta → su siguiente acción se deniega y no puede
   volver a ingresar. Desbloquearlo → ingresa y conserva sus accesos.

### 9. Restablecer contraseña (CA-42, CA-43)

1. En `/olvide-contrasena` pedir el enlace para el correo de Ana → mensaje genérico; el enlace
   aparece en el log (correo simulado). Abrirlo, definir contraseña nueva e ingresar con ella.
2. Abrir el mismo enlace otra vez → "el enlace venció o ya se usó".
3. Pedir el enlace para un correo inexistente → mismo mensaje genérico; no hay correo en el log.

### 10. Concurrencia (CA-18)

1. Con cupo 1, crear dos solicitudes Pendientes para el mismo lunes a las 15:00.
2. Abrir la agenda en dos ventanas y pulsar Aprobar en una y luego en la otra, lo más rápido
   posible → una queda Confirmada y la otra sigue Pendiente con "El cupo de esa hora está agotado.".
3. Filtrar la agenda de 15:00 a 16:00 → exactamente una Confirmada.
4. Como respaldo, `./mvnw test` ejecuta la misma prueba con aprobaciones realmente simultáneas.
