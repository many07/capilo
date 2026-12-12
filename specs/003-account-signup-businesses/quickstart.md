# Quickstart: validar la cuenta con teléfono y los negocios

Recorridos para comprobar la spec 003 usando la app, sin leer código (Principio IV). Los mensajes
exactos están en [contracts/rest-api.md](contracts/rest-api.md).

## Preparación

1. Base de desarrollo permanente encendida: `docker compose -f backend/compose.db.yml up -d`.
   - Al arrancar por primera vez con este cambio, la migración V3 **vacía la base** (aclaración
     del 2026-12-11).
2. Arrancar la app con el administrador inicial. Ahora el administrador también necesita teléfono:
   ```bash
   cd backend
   CAPILO_ADMIN_PHONE=8090000000 CAPILO_ADMIN_EMAIL=admin@capilo.local CAPILO_ADMIN_PASSWORD=admin12345 ./mvnw quarkus:dev
   ```
3. En desarrollo no se envían WhatsApp, SMS ni correos. Cada código aparece en la consola o el log
   del backend:
   - `[mensaje simulado] Código para 8095551234: 123456` (teléfono)
   - `[correo simulado] Código para ana@ejemplo.com: 123456` (correo)
4. Abrir http://localhost:8080 en escritorio y repetir cada recorrido en el celular (o con un ancho
   de 390 px).

## 1. Crear cuenta y confirmar el teléfono (CA-01 a CA-07)

1. En "Ingresar", pulsar "Crear cuenta" y escribir:
   - nombre completo `Ana Pérez`;
   - teléfono `809-555-1234`;
   - correo `ana@ejemplo.com`;
   - Cédula `001-1234567-8`;
   - una contraseña de 8 caracteres.
2. **Esperado**: no se pide nombre de negocio. Aparece "Te enviamos un código de 6 dígitos por
   WhatsApp al 809-555-1234…" y el código está en el log.
3. Escribir un código equivocado: **"El código no es correcto."**
4. Pulsar "Enviar un código nuevo por SMS" enseguida: **"Espera un momento antes de pedir otro
   código."** Después de 60 s se envía uno nuevo (canal SMS en el log) y el anterior ya no sirve.
5. Escribir el código correcto: **se entra a la app, en "Agrega tu negocio"** (CA-02, CA-08).
6. Con otra persona, registrarse con un teléfono extranjero (`+34 600 000 000`): **"Escribe un
   teléfono dominicano de 10 dígitos (809, 829 u 849)."**
7. Registrarse de nuevo con `ana@ejemplo.com` o la misma cédula y otro teléfono, y confirmar ese
   teléfono: **"Ya existe una cuenta con ese correo."** (o con ese documento).
8. Intentar registrarse con el nombre vacío o de una sola letra: **"Escribe tu nombre completo."**
9. Crear una cuenta sin confirmar el teléfono e intentar ingresar: **"Debes confirmar tu teléfono
   antes de ingresar."** con la opción de un código nuevo.

## 2. Agregar el primer negocio (CA-08 a CA-13)

1. En "Agrega tu negocio", comprobar la lista: los 11 servicios de CA-09 con sus duraciones y sin
   precio.
2. Escribir el nombre "Salón Ana" y la dirección "Calle 1, Santo Domingo", y dejar el RNC vacío.
3. Guardar sin tocar los servicios. **Esperado**: entra a la agenda de "Salón Ana", y en Servicios
   están los 11. En la página pública (`/n/salon-ana`) aparecen con "Precio a consultar".
4. Probar errores: sin dirección, RNC `123`, o un servicio con duración 0. En cada caso **no se
   crea** el negocio y se indica qué corregir.

## 3. Segundo negocio y "Mis negocios" (CA-10, CA-14 a CA-16)

1. Barra superior → "Mis negocios" → "Agregar negocio".
2. Escribir el nombre "Barbería Ana", una dirección y el RNC `1-01-12345-6`.
   - Quitar "Peinado de novia" y "Ondas con tenaza".
   - Cambiar "Planchado" a 30 min con precio 500.
   - Agregar "Corte de caballero", 30 min.
3. Guardar. **Esperado**: Barbería Ana tiene 10 servicios con esos cambios.
4. En "Mis negocios" aparecen los dos. Al entrar a cada uno, sus servicios y agendas no se
   mezclan.

## 4. Perfil y validar el correo (CA-17 a CA-20)

1. Barra superior → "Mi perfil". **Esperado**: el nombre "Ana Pérez", teléfono, Cédula `00112345678`, y el correo con
   "Pendiente de validar".
   - Los negocios del recorrido 2 y 3 se crearon sin validar el correo (CA-20).
2. Pulsar "Validar correo", tomar el código del log (`[correo simulado]`) y escribirlo.
   **Esperado**: el correo cambia a "Validado".

## 5. Recuperar la contraseña por teléfono (CA-23)

1. Cerrar sesión → "¿Olvidaste tu contraseña?" → escribir `809 555 1234`.
2. **Esperado**: "Si hay una cuenta con ese teléfono, te enviamos un código." y el código en el
   log.
   - Con un teléfono sin cuenta aparece el mismo mensaje y no sale ningún código.
3. Escribir el código y una contraseña nueva, e ingresar con ella. **Esperado**: entra; la
   contraseña anterior ya no sirve.

## 6. Administrador

1. Ingresar con el teléfono `8090000000` y la contraseña `admin12345`. **Esperado**: entra a la
   administración.
2. **Esperado**: la lista de gestores muestra a "Ana Pérez" con su teléfono y correo, y no muestra la
   cuenta que quedó sin confirmar.

## 7. Pruebas automáticas (CA-21, CA-22, SC-006)

```bash
cd backend && ./mvnw test
```

**Esperado**: todas pasan sin enviar WhatsApp, SMS ni correos (el envío está simulado en `%test`).
Las pruebas leen los códigos de `verification_code`.

## Producción (cuando esté la cuenta de Twilio)

Definir las variables de [research §1](research.md#1-envío-de-códigos-al-teléfono-twilio-whatsapp-primero-y-sms-de-respaldo):
- `CAPILO_TWILIO_ACCOUNT_SID`
- `CAPILO_TWILIO_AUTH_TOKEN`
- `CAPILO_TWILIO_WHATSAPP_FROM`
- `CAPILO_TWILIO_WHATSAPP_TEMPLATE_SID`
- `CAPILO_TWILIO_SMS_FROM`

Luego registrarse con un teléfono real y comprobar:
1. El código llega por WhatsApp.
2. Al pedir un código nuevo, llega por SMS.
