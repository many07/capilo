# Implementation Plan: Reservar sin elegir un servicio

**Branch**: `008-optional-booking-service` | **Date**: 2026-12-23 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `specs/008-optional-booking-service/spec.md`

## Summary

**Datos**: la migración `V7__booking_optional_service.sql` quita el `NOT NULL` de
`booking.service_id`. Una cita sin servicio tiene `service_id = NULL` y `ends_at` = inicio + 60
minutos (research §1).

**Backend**:
- `AvailabilityService` gana la constante `NO_SERVICE_MINUTES = 60` y el método
  `durationMinutes(service)`. `availableStarts` y `checkSlot` aceptan `service == null` sin cambiar
  de firma, así que la solicitud pública, la reserva manual y la aprobación usan la misma regla
  (research §2, §3).
- Los cuatro endpoints que exigían `serviceId` lo vuelven opcional y lo siguen validando cuando
  viene (research §5).
- Las consultas de la agenda y de la aprobación pasan a `left join fetch b.service`, y las vistas
  devuelven `serviceName = null` (research §4).

**Frontend**:
- En la página pública, el servicio se marca como opcional y se puede quitar, y la fecha y las horas
  se muestran siempre (research §6).
- La reserva manual ofrece "Sin servicio (1 hora)".
- La agenda, el seguimiento y la confirmación muestran "Sin servicio indicado" (research §7).

## Technical Context

**Language/Version**: Java 21 (backend), TypeScript con Angular 21 (frontend). Sin cambios.

**Primary Dependencies**: Quarkus 3.40 LTS, Angular 21. **Ninguna nueva.**

**Storage**: PostgreSQL. La migración V7 solo relaja una restricción; no mueve ni cambia datos.

**Testing**: `@QuarkusTest` y REST Assured. Prueba nueva `booking/OptionalServiceTest`;
`schedule/AvailabilityServiceTest` suma un caso sin servicio (research §8).

**Target Platform**: Servidor JVM; navegadores de escritorio y celular.

**Project Type**: Aplicación web (backend y frontend en el mismo origen, vía Quinoa).

**Performance Goals**: sin cambios. El cálculo de horas es el mismo, con otra duración.

**Constraints**:
- Duración sin servicio fija de 60 minutos, igual para todos los negocios y sin pantalla para
  cambiarla (spec, Clarifications).
- Compatibilidad: quien manda `serviceId` recibe exactamente lo mismo que hoy (CA-06, CA-08).
- Las citas existentes no cambian.

**Scale/Scope**:
- 1 migración.
- Backend: cambios pequeños en `AvailabilityService`, `Booking`, `BookingService`,
  `BookingResource`, `PublicResource` y `ManagerAvailabilityResource`.
- 1 prueba nueva y 1 ampliada.
- Frontend: cambios en 4 pantallas (`business`, `request-status`, `manual-booking`, `agenda`) y en
  2 tipos.

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principio | Cómo se cumple | Estado |
|-----------|----------------|--------|
| I. Simplicidad | Una columna que acepta nulos y una constante. Sin servicio oculto, sin configuración por negocio, sin firmas nuevas en `AvailabilityService` | ✅ |
| II. Inglés en código, español al usuario | `NO_SERVICE_MINUTES`, `durationMinutes`, `OptionalServiceTest`; textos "Sin servicio indicado", "Quitar servicio", "Sin servicio (1 hora)" | ✅ |
| III. Cero alcance fantasma | Solo el servicio opcional en la solicitud y en la reserva manual. No se asigna servicio al aprobar, no hay varios servicios por cita ni texto libre | ✅ |
| IV. Verificable por no técnicos | El [quickstart](quickstart.md) recorre CA-01 a CA-13 en la app | ✅ |
| V. Datos con respeto, sin secretos | No se pide ningún dato nuevo; el cliente puede dar menos información que antes | ✅ |
| VI. Escritorio y móvil | Se reutilizan los componentes actuales; los textos nuevos se comprueban en 390 px | ✅ |

**Post-diseño**: sin violaciones; Complexity Tracking queda vacío.

## Project Structure

### Documentation (this feature)

```text
specs/008-optional-booking-service/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   └── rest-api.md
├── checklists/
│   └── requirements.md
└── tasks.md             # /speckit-tasks
```

### Source Code (repository root)

```text
backend/src/main/resources/db/migration/
└── V7__booking_optional_service.sql              # nuevo: booking.service_id acepta NULL

backend/src/main/java/com/capilo/
├── schedule/
│   ├── AvailabilityService.java                  # + NO_SERVICE_MINUTES, durationMinutes(); acepta service null
│   └── ManagerAvailabilityResource.java          # serviceId opcional
├── booking/
│   ├── Booking.java                              # service opcional
│   ├── BookingService.java                       # createManual sin servicio; left join fetch
│   └── BookingResource.java                      # left join fetch; serviceName null; cuerpo vacío → startsAt
└── publicsite/
    └── PublicResource.java                       # serviceId opcional; serviceName null

backend/src/test/java/com/capilo/
├── booking/OptionalServiceTest.java              # nuevo: CA-02 a CA-05, CA-10 a CA-13
└── schedule/AvailabilityServiceTest.java         # + caso de 60 min sin servicio

frontend/src/app/
├── core/models.ts                                # serviceName: string | null
├── public/
│   ├── public-api.service.ts                     # serviceId opcional; serviceName null
│   ├── business.page.ts                          # servicio opcional y quitable; horas siempre visibles
│   └── request-status.page.ts                    # "Sin servicio indicado"
└── manager/
    ├── manager-api.service.ts                    # serviceId opcional
    ├── manual-booking.page.ts                    # opción "Sin servicio (1 hora)"
    └── agenda.page.ts                            # "Sin servicio indicado" (3 lugares)
```

**Structure Decision**: Los cambios se quedan en los paquetes que ya tienen cada regla: `schedule`
para la duración y los horarios, `booking` y `publicsite` para crear y mostrar citas. En el
frontend no hay pantallas nuevas.

## Complexity Tracking

Sin violaciones que justificar.
