# Quickstart: validar la spec 004

Recorridos para comprobar la spec usando la app (Principio IV). Los códigos aparecen en el log
(`[mensaje simulado]`), como en la [spec 003](../003-account-signup-businesses/quickstart.md).

## Preparación

1. Arrancar la app como en la spec 003, con `CAPILO_ADMIN_PHONE`, `CAPILO_ADMIN_EMAIL` y
   `CAPILO_ADMIN_PASSWORD`. **La migración V4 vacía la base de desarrollo**.
2. Abrir `http://localhost:8080`.

## 1. Registro por pasos (CA-01 a CA-10)

1. "Crear cuenta". **Esperado**: "Paso 1 de 3" con Correo y Documento.
2. Escribir `ana@ejemplo.com`, Cédula `001-1234567-8` → "Continuar". **Esperado**: "Paso 2 de 3".
3. Usuario `Ana.Perez`, nombre `Ana Pérez`, una contraseña de 8 caracteres → "Volver".
   **Esperado**: el paso 1 conserva correo y cédula. "Continuar" otra vez: el paso 2 conserva
   usuario y nombre, pero no la contraseña (CA-08).
4. Escribir la contraseña → "Continuar". **Esperado**: "Paso 3 de 3".
5. Teléfono `809-555-1234` → "Enviar código". **Esperado**: la pantalla del código; confirmar con
   el del log. Se entra a "Agrega tu negocio".
6. Cerrar sesión y empezar otro registro con `ana@ejemplo.com`. **Esperado**: en el paso 1, "Ya
   existe una cuenta con ese correo." (CA-02).
7. Otro registro con correo y cédula nuevos y usuario `ana.perez`. **Esperado**: en el paso 2,
   "Ese nombre de usuario ya está en uso." (CA-05).
8. Usuario `1ana` o `an`. **Esperado**: el mensaje de formato del usuario (CA-06).
9. Crear una cuenta con usuario `luis.p` sin confirmar el código. Empezar otro registro con
   usuario `Luis.P`. **Esperado**: en el paso 2, "Ese nombre de usuario ya está en uso.".
10. Escribir a mano `/registro` con otra pestaña a mitad del paso 2, o recargar. **Esperado**: se
    empieza en el paso 1, vacío.

## 2. Ingreso con usuario o teléfono (CA-11 a CA-14)

1. Ingresar con `ANA.PEREZ` y la contraseña. **Esperado**: entra.
2. Cerrar sesión e ingresar con `809 555 1234`. **Esperado**: entra.
3. Con una contraseña equivocada: "Usuario, teléfono o contraseña incorrectos, o la cuenta está
   bloqueada.".
4. Crear una cuenta sin confirmar el código e ingresar con su usuario. **Esperado**: "Debes
   confirmar tu teléfono antes de ingresar." con la opción de un código nuevo.

## 3. Negocio sin lista de servicios (CA-15 a CA-18)

1. "Agrega tu negocio". **Esperado**: solo nombre, dirección y RNC.
2. Guardar "Salón Ana", "Calle 1". **Esperado**: entra a la agenda; Servicios muestra los 11
   servicios por defecto sin precio, y la página pública también.
3. Editar un servicio en Servicios. **Esperado**: funciona como siempre (CA-17).

## 4. Usuario visible (CA-19 a CA-21)

1. **Esperado**: la barra superior muestra `ana.perez`; "Mi perfil" muestra el usuario.
2. Ingresar como administrador (usuario `admin` o su teléfono). **Esperado**: la lista de
   gestores muestra `ana.perez`.

## 5. Pruebas automáticas

```bash
cd backend && ./mvnw test
```
