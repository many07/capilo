# Quickstart: validar la spec 008

Recorridos para comprobar la spec usando la app (Principio IV). Endpoints:
[contracts/rest-api.md](contracts/rest-api.md). Datos: [data-model.md](data-model.md).

## Preparación

1. Arrancar la app como en el [README](../../README.md). La migración V7 solo vuelve opcional el
   servicio de las citas: las citas existentes conservan el suyo.
2. Ingresar como gestor y abrir la gestión de un negocio, por ejemplo "Salón Ana". En **Horarios**,
   dejar el lunes abierto de 9:00 a 18:00. En **Cupo**, dejar 1. En **Bloqueos**, crear uno el
   próximo lunes de 13:00 a 14:00.
3. Copiar el enlace de la página pública (`/n/{slug}`) y abrirlo en una ventana privada.

## 1. Pedir una cita sin servicio (CA-01 a CA-05)

1. En la página pública. **Esperado**: el primer paso dice "Elige un servicio (opcional)" y la nota
   "Si no eliges uno, reservamos 1 hora.". La fecha y las horas se ven sin elegir servicio (CA-01).
2. Elegir el próximo lunes sin tocar los servicios. **Esperado**: horas de 9:00 a 12:00 y de 14:00 a
   17:00, cada 15 minutos; ninguna entre 12:15 y 13:45 ni después de 17:00 (CA-04).
3. Elegir las 10:00, nombre "Ana Pérez", teléfono `809-555-1234` → enviar. **Esperado**: "Recibimos
   tu solicitud…", con "Sin servicio indicado", la fecha, 10:00 y el enlace de seguimiento (CA-02).
4. Abrir el enlace de seguimiento. **Esperado**: el negocio, "Sin servicio indicado", el lunes de
   10:00 a 11:00 y "Pendiente" (CA-03).
5. En otra ventana privada, elegir el mismo lunes a las 10:00 sin servicio y dejarla sin enviar.
   Aprobar la solicitud del paso 3 en la agenda (paso 3.2) y entonces enviar esta. **Esperado**: "Ese
   horario ya no está disponible. Elige otro."; el nombre y el teléfono siguen escritos (CA-05).

## 2. Con servicio, igual que antes (CA-06 a CA-08)

1. Elegir un servicio de 90 minutos y el próximo lunes. **Esperado**: la última hora antes del bloqueo
   es 11:30 y la última del día 16:30, como antes de esta spec (CA-06).
2. Elegir las 11:30 y luego tocar **Quitar servicio**. **Esperado**: las horas pasan a las de 1 hora
   (la última antes del bloqueo es 12:00) y hay que elegir la hora de nuevo (CA-07).
3. Volver a elegir el servicio, una hora, y enviar. **Esperado**: la confirmación y el seguimiento
   muestran el nombre del servicio (CA-08).

## 3. El gestor ve y decide (CA-09 a CA-11)

1. Abrir **Agenda**. **Esperado**: la solicitud del paso 1.3 muestra "Sin servicio indicado", el
   cliente, el lunes de 10:00 a 11:00 (CA-09).
2. Pulsar **Aprobar**. **Esperado**: queda Confirmada (CA-10).
3. En la página pública, sin servicio, elegir el mismo lunes. **Esperado**: no aparecen 10:00,
   10:15, 10:30 ni 10:45 (CA-11).

## 4. Reserva manual sin servicio (CA-12, CA-13)

1. Abrir **Reserva manual**. **Esperado**: el selector empieza en "Sin servicio (1 hora)" y las horas
   disponibles se ven al elegir la fecha.
2. Cliente "Luis Gómez", teléfono `8295550000`, el próximo lunes a las 15:00, sin servicio → guardar.
   **Esperado**: queda Confirmada y la agenda la muestra con "Sin servicio indicado", de 15:00 a
   16:00 (CA-12).
3. Repetir con las 17:15. **Esperado**: "El horario está fuera del horario de atención." y los datos
   se conservan (CA-13).

## 5. Celular

Repetir los recorridos 1.1 a 1.3, 3.1 y 4.1 en modo celular (390 px). **Esperado**: los textos
nuevos se leen completos y los botones se pueden tocar (Principio VI).

## 6. Pruebas automáticas

```bash
cd backend && ./mvnw test
```

**Esperado**: todo en verde, incluidas:
- `booking/OptionalServiceTest`: CA-02 a CA-05 y CA-10 a CA-13 por API, y un `serviceId` inválido
  que sigue dando el error de siempre;
- `schedule/AvailabilityServiceTest`: el caso nuevo de 60 minutos sin servicio;
- las pruebas existentes, sin cambios.
