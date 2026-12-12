# Data Model: Registro por pasos y nombre de usuario

Cambios sobre el modelo de la [spec 003](../003-account-signup-businesses/data-model.md).
Migración nueva: `V4__username.sql`. Antes de cambiar el esquema, vacía todos los datos
(research §5).

## AppUser (`app_user`), cambia

| Campo | Tipo | Reglas |
|-------|------|--------|
| `username` | VARCHAR(30) | **Nuevo**. `NOT NULL`, en minúsculas, `CHECK (username ~ '^[a-z][a-z0-9._]{2,29}$')`. Índice único **completo** (sin `WHERE`): único entre todas las cuentas, activas o pendientes. Sirve para ingresar y reconocer la cuenta (spec, "Para qué sirve cada dato"). El administrador inicial tiene `admin` |
| `phone`, `email`, `documentType`, `documentNumber`, `fullName`, `phoneVerified`, `emailVerified`, `passwordHash`, `role`, `blocked`, `createdAt` | — | Sin cambios de datos. Se quitan las anotaciones de Security JPA (`@UserDefinition`, `@Username`, `@Password`, `@Roles`): el ingreso lo resuelve `AccountIdentityProvider` (research §1) |

**Reglas**:
- Ninguna otra cuenta, activa o pendiente, puede tener el mismo usuario. Por eso confirmar el
  teléfono no necesita comprobarlo.
- Registrarse de nuevo con el teléfono de una cuenta pendiente reemplaza también su usuario; el
  nuevo no puede pertenecer a otra cuenta.

## Business y ServiceOffering

Sin cambios de esquema. Al crear un negocio se insertan siempre los 11 servicios de
`DefaultServices` (spec 003, data-model → DefaultServices), sin precio y activos.

## Estado del registro en curso (frontend, no se guarda)

| Dato | Paso | Se conserva al volver |
|------|------|-----------------------|
| `email`, `documentType`, `documentNumber` | 1 | Sí |
| `username`, `fullName` | 2 | Sí |
| `password` | 2 | No: se borra al volver de paso (CA-08) |
| `phone` | 3 | Sí |

Vive en la memoria del componente `/registro`. Recargar la página lo borra.
