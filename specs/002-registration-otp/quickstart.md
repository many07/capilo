# Quickstart: validar la verificación del correo

Requisitos, variables y forma de levantar la app: iguales que en
[V0](../001-capilo-booking-v0/quickstart.md). En desarrollo el correo se simula: el código aparece
en el log como `[correo simulado] Código para <correo>: 123456`.

```bash
cd backend
./mvnw quarkus:dev   # app en http://localhost:8080
./mvnw test          # incluye las pruebas de US3 (CA-10, CA-11)
```

## Recorridos (escritorio y celular a 360 px)

1. **Registro y confirmación (CA-01, CA-02)**: en `/registro` crear **Ana / Salón Luna** → aparece
   la pantalla del código con el correo de Ana. Copiar el código del log y escribirlo → entra a la
   agenda de Salón Luna.
2. **Código equivocado (CA-03)**: registrar **Beto**, escribir `000000` (si no es el suyo) → "El
   código no es correcto."; el código correcto todavía funciona.
3. **Formato (caso límite)**: escribir `12 34-56` → se acepta como `123456`; escribir `123` → "El
   código debe tener 6 dígitos." sin gastar intento.
4. **Ingreso sin confirmar (CA-04)**: registrar **Carla** sin confirmar. En `/ingresar` con su
   contraseña correcta → "Debes confirmar tu correo antes de ingresar." y botón para recibir un
   código nuevo. Con contraseña incorrecta → el mensaje genérico de siempre.
5. **Pendiente invisible (CA-05)**: con Carla sin confirmar, abrir `/n/<slug de su negocio>` →
   no existe. Como admin, la lista no muestra a Carla ni a su negocio.
6. **Código nuevo y espera (CA-06, CA-07)**: en la pantalla de Carla pulsar "Enviar un código
   nuevo" → llega otro código en el log; el anterior ya no funciona. Pulsar de nuevo antes de 60 s
   → "Espera un momento antes de pedir otro código." y no aparece otro código en el log.
7. **Intentos (CA-09)**: equivocarse 5 veces → "Superaste los intentos permitidos. Pide un código
   nuevo."; el código correcto ya no sirve; con uno nuevo sí.
8. **Vencimiento (CA-08)**: esperar más de 15 minutos con un código sin usar → "El código venció.
   Pide uno nuevo."
9. **Re-registro**: registrar otra vez el correo de Carla con otro nombre de negocio → llega un
   código nuevo; al confirmarlo, el negocio tiene el nombre nuevo.
10. **Cuenta ya confirmada**: registrar otra vez el correo de Ana → "Ya existe una cuenta con ese
    correo."
11. **Cuentas existentes (RF-10)**: el administrador y cualquier gestor creado antes del cambio
    ingresan sin código.

## Pruebas automáticas (US3, SC-004)

`./mvnw test` ejecuta `RegistrationVerificationTest`: registra una cuenta, comprueba que el mailer
simulado no envió correos reales, lee el código de `email_verification_code`, lo confirma por
`/api/auth/verification/confirm` e ingresa; además cubre intentos, vencimiento, reenvío y cuentas
pendientes.
