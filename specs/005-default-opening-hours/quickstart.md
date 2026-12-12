# Quickstart: validar la spec 005

Recorridos para comprobar la spec usando la app (Principio IV).

## Preparación

1. Arrancar la app como en la [spec 004](../004-friendly-signup-username/quickstart.md). Esta spec
   no tiene migración: los datos existentes se conservan.
2. Ingresar con una cuenta activa (por ejemplo `ana.perez`).

## 1. Horario por defecto (CA-01 a CA-04)

1. "Mis negocios" → "Agrega tu negocio". **Esperado**: la nota menciona los servicios y el horario
   de 9:00 a.m. a 6:00 p.m. (CA-05).
2. Guardar sin nombre. **Esperado**: error en el nombre; no se crea nada (CA-04).
3. Guardar "Salón Prueba", "Calle 2". **Esperado**: entra a la agenda.
4. Abrir Horarios. **Esperado**: lunes a domingo, cada uno con 9:00–18:00 (CA-01, CA-02).
5. Abrir la página pública del negocio, elegir un servicio de 60 minutos y un domingo futuro.
   **Esperado**: horas de 9:00 a 17:00, cada 15 minutos (CA-03).

## 2. Recordatorio (CA-05 a CA-08)

1. Justo después del paso 1.3: **Esperado**: la agenda muestra "Tu negocio abre todos los días de
   9:00 a.m. a 6:00 p.m. Cámbialo en Horarios si no es tu horario real." (CA-06).
2. Pulsar "Ir a Horarios". **Esperado**: Horarios de ese negocio. Borrar el domingo y cambiar el
   sábado a 9:00–13:00; se guardan como siempre (CA-07).
3. Volver a Agenda, y luego recargar la página. **Esperado**: el aviso ya no aparece (CA-08).
4. Revisar "Salón Ana" (creado antes de esta spec). **Esperado**: su horario no cambió.

## 3. Pruebas automáticas

```bash
cd backend && ./mvnw test
```
