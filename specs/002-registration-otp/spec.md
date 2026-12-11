# Feature Specification: Verificación del correo con código al registrarse

**Feature Branch**: `002-registration-otp`

**Created**: 2026-12-06

**Status**: Draft

**Input**: User description: "Quisiera que el usuario para registrarse tenga que validar un código OTP de 6 dígitos, cuando se corra en pruebas vamos a omitir el envío de correos, pero se debe permitir almacenar dicho código en la base de datos para poder validarlo en una prueba"

**Contexto**: Amplía el registro de gestores de Capilo V0 (spec 001, RF-32, CA-35, CA-36). Hoy la
cuenta queda activa en cuanto se envía el formulario; con este cambio, la cuenta solo se activa
cuando la persona demuestra que el correo es suyo escribiendo un código de 6 dígitos que recibe
en ese correo.

## Clarifications

### Session 2026-12-06

- Q: ¿Cómo se guarda el código de 6 dígitos fuera del entorno de pruebas? → A: Igual en todos los entornos: el código se guarda legible; el riesgo se acota con el vencimiento de 15 minutos, el uso único y la anulación tras 5 fallos.
- Q: ¿Qué pasa si alguien se registra con un correo cuya cuenta sigue pendiente de confirmar? → A: Se reemplazan la contraseña y el nombre del negocio con los nuevos datos y se envía un código nuevo; el anterior deja de servir.
- Q: ¿Qué límites tiene el código (vencimiento, intentos, espera entre envíos)? → A: Vence a los 15 minutos, se anula tras 5 intentos fallidos y se puede pedir uno nuevo cada 60 segundos.

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Confirmar el correo con el código para activar la cuenta (Priority: P1)

Una persona llena el formulario de registro (correo, contraseña y nombre del negocio). En lugar de
entrar directo a su agenda, la app le dice que le envió un código de 6 dígitos a su correo y le
muestra una casilla para escribirlo. Al escribir el código correcto, la cuenta y el negocio quedan
activos y entra a su agenda como antes.

**Why this priority**: Es el objetivo del cambio: que nadie pueda crear una cuenta con un correo
ajeno o mal escrito, ya que ese correo es el único medio para recuperar la contraseña.

**Independent Test**: Registrarse con un correo propio, abrir el correo recibido, escribir el
código en la app y comprobar que se entra a la agenda del negocio recién creado.

**Acceptance Scenarios**:

1. **CA-01** — **Given** una persona sin cuenta, **When** envíe el formulario de registro válido,
   **Then** verá "Te enviamos un código de 6 dígitos a <correo>. Escríbelo para activar tu
   cuenta." y recibirá en ese correo un mensaje con el código.
2. **CA-02** — **Given** una persona que recibió el código, **When** lo escriba correctamente
   antes de que venza, **Then** su cuenta y su negocio quedarán activos y entrará a su agenda.
3. **CA-03** — **Given** una persona que recibió el código, **When** escriba un código
   equivocado, **Then** verá "El código no es correcto." y podrá intentarlo de nuevo.
4. **CA-04** — **Given** una cuenta que aún no confirmó su correo, **When** intente ingresar con
   su correo y contraseña, **Then** no entrará a la agenda; verá "Debes confirmar tu correo
   antes de ingresar." y la opción de recibir un código nuevo.
5. **CA-05** — **Given** una cuenta sin confirmar, **When** el administrador revise la lista de
   gestores o la página pública del negocio se busque por su dirección, **Then** ni el gestor
   aparecerá como activo ni la página pública del negocio estará disponible.

---

### User Story 2 - Pedir un código nuevo (Priority: P2)

Si el código no llega, venció o se agotaron los intentos, la persona pide otro desde la misma
pantalla (o al intentar ingresar) y recibe uno nuevo; el anterior deja de servir.

**Why this priority**: Sin esto, un correo demorado o un código vencido dejaría a la persona sin
forma de activar su cuenta.

**Independent Test**: En la pantalla del código, pulsar "Enviar un código nuevo", comprobar que
llega otro código y que el anterior ya no funciona.

**Acceptance Scenarios**:

1. **CA-06** — **Given** una persona en la pantalla del código, **When** pulse "Enviar un código
   nuevo", **Then** recibirá un código distinto y el anterior dejará de funcionar.
2. **CA-07** — **Given** una persona acaba de pedir un código, **When** vuelva a pedir otro antes
   de 60 segundos, **Then** verá "Espera un momento antes de pedir otro código." y no se enviará
   otro correo.
3. **CA-08** — **Given** un código que se envió hace más de 15 minutos, **When** la persona lo
   escriba, **Then** verá "El código venció. Pide uno nuevo." y la cuenta seguirá sin activar.
4. **CA-09** — **Given** una persona que se equivocó 5 veces con el mismo código, **When** lo
   intente una sexta vez (aun con el código correcto), **Then** verá "Superaste los intentos
   permitidos. Pide un código nuevo." y tendrá que pedir otro.

---

### User Story 3 - Validar el registro en pruebas automáticas sin enviar correos (Priority: P3)

Cuando la app corre en el entorno de pruebas, no se envía ningún correo; el código generado queda
guardado de forma que una prueba automática pueda leerlo y usarlo para completar la confirmación,
recorriendo el mismo camino que una persona.

**Why this priority**: Permite comprobar automáticamente el registro completo sin depender de un
buzón de correo real. No cambia lo que vive el usuario final.

**Independent Test**: Ejecutar las pruebas automáticas del registro: una prueba se registra, lee
el código guardado, lo confirma y comprueba que la cuenta queda activa, sin que salga ningún
correo.

**Acceptance Scenarios**:

1. **CA-10** — **Given** la app corriendo en el entorno de pruebas, **When** alguien se registre,
   **Then** no se enviará ningún correo y el código quedará guardado junto a la cuenta pendiente.
2. **CA-11** — **Given** una prueba automática que leyó el código guardado, **When** lo confirme
   por el camino normal, **Then** la cuenta quedará activa igual que en el uso real.

---

### Edge Cases

- **Registrarse de nuevo con un correo que no se confirmó**: se acepta; se actualizan la
  contraseña y el nombre del negocio indicados y se envía un código nuevo (el anterior deja de
  servir). Así quien escribió mal o perdió el código no queda bloqueado.
- **Registrarse con un correo de una cuenta ya confirmada**: se mantiene el comportamiento actual
  (CA-36 de la spec 001): "Ya existe una cuenta con ese correo."
- **Código con espacios, guiones o menos/más de 6 dígitos**: se ignoran espacios y guiones; si no
  quedan exactamente 6 dígitos, se muestra "El código debe tener 6 dígitos." sin contar como
  intento fallido.
- **Código ya usado**: tras activar la cuenta, el código deja de servir; escribirlo otra vez no
  tiene efecto.
- **Pedir restablecer contraseña con una cuenta sin confirmar**: no se envía enlace (mismo
  mensaje genérico que hoy, CA-43 de la spec 001); la persona debe confirmar su correo primero.
- **Cuentas existentes**: los gestores y el administrador que ya existían antes de este cambio se
  consideran confirmados y siguen entrando como siempre.
- **El administrador da acceso a un negocio a una cuenta sin confirmar**: no se permite; la cuenta
  sin confirmar no aparece entre los gestores disponibles.
- **Cuentas que nunca se confirman**: quedan pendientes sin efecto alguno; no hay borrado
  automático en esta versión.

## Requirements *(mandatory)*

### Functional Requirements

- **RF-01**: Al registrarse, el sistema MUST crear la cuenta y el negocio en estado "pendiente de
  confirmar" y enviar al correo indicado un código de exactamente 6 dígitos numéricos, generado
  al azar.
- **RF-02**: El sistema MUST activar la cuenta y su negocio solo cuando se escriba el código
  correcto, vigente y no usado; desde ese momento el gestor entra a su agenda como en la spec 001.
- **RF-03**: Una cuenta pendiente de confirmar MUST NOT poder ingresar, gestionar negocios,
  recibir acceso a negocios ni pedir restablecer su contraseña; su negocio MUST NOT tener página
  pública.
- **RF-04**: Cada código MUST vencer a los 15 minutos de enviado, servir una sola vez y quedar
  anulado tras 5 intentos fallidos.
- **RF-05**: El sistema MUST permitir pedir un código nuevo, como máximo uno cada 60 segundos;
  al enviarse un código nuevo, todos los anteriores de esa cuenta dejan de servir.
- **RF-06**: Si alguien se registra con un correo cuya cuenta sigue pendiente, el sistema MUST
  actualizar la contraseña y el nombre del negocio (y con él la dirección de su página pública)
  con los nuevos datos y enviar un código nuevo, en lugar de rechazar el registro.
- **RF-07**: Al intentar ingresar con una cuenta pendiente y la contraseña correcta, el sistema
  MUST indicar que falta confirmar el correo y ofrecer enviar un código nuevo. Con contraseña
  incorrecta, el mensaje es el mismo genérico de siempre.
- **RF-08**: El sistema MUST conservar cada código generado de forma legible, igual en todos los
  entornos, para poder validarlo. En el entorno de pruebas automáticas, el sistema MUST NOT enviar
  correos; la prueba lee el código conservado para completar la confirmación. En el entorno de desarrollo, el correo se simula y el código aparece en el registro
  de la aplicación, igual que hoy ocurre con el enlace de restablecer contraseña.
- **RF-09**: Todos los textos nuevos (pantalla del código, mensajes de error, correo) MUST estar
  en español, y la pantalla del código MUST usarse cómodamente en celular (teclado numérico) y en
  escritorio.
- **RF-10**: Las cuentas que existían antes de este cambio MUST quedar confirmadas.

### Key Entities *(include if feature involves data)*

- **Cuenta de gestor** (existente): se le añade su estado de confirmación del correo
  (pendiente / confirmada) y cuándo se confirmó.
- **Código de verificación**: pertenece a una cuenta; guarda el código de 6 dígitos, cuándo se
  envió, cuándo vence, cuántos intentos fallidos lleva y si ya se usó o se anuló.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: Una persona completa el registro, incluida la confirmación con el código, en menos
  de 3 minutos desde que envía el formulario (con el correo llegando en menos de 1 minuto).
- **SC-002**: En el 100 % de los intentos, una cuenta sin confirmar no puede ingresar ni tener
  página pública; se comprueba intentando ingresar y abriendo la página del negocio.
- **SC-003**: Un código vencido, ya usado, reemplazado por uno nuevo o con 5 fallos nunca activa
  una cuenta (CA-06, CA-08, CA-09).
- **SC-004**: Las pruebas automáticas completan el registro con confirmación de principio a fin
  sin enviar ningún correo (CA-10, CA-11).
- **SC-005**: Los criterios CA-01 a CA-09 se cumplen al recorrerlos a mano en la app, en
  escritorio y en celular.

## Assumptions

- El código llega por el mismo servicio de correo que ya usa la app para restablecer contraseñas.
- Vencimiento de 15 minutos, 5 intentos y 60 segundos de espera entre envíos fueron confirmados
  en la aclaración del 2026-12-06.
- El código es temporal: guardarlo legible para poder validarlo (y leerlo en pruebas) no expone
  datos personales nuevos, y deja de servir al usarse, vencer, reemplazarse o acumular 5 fallos
  (Principio V). Se acepta que quien tenga acceso de lectura a los datos podría ver un código
  vigente durante esos 15 minutos.
- Solo el registro de gestores requiere código. El ingreso normal, el restablecimiento de
  contraseña y las solicitudes de reserva de los clientes no cambian.
- Cambiar el correo de una cuenta ya confirmada está fuera de alcance (la app no ofrece esa
  opción hoy).
- Fuera de alcance: verificación por SMS, borrado automático de cuentas nunca confirmadas,
  confirmación mediante enlace en lugar de código.
