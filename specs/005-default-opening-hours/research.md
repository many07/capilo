# Research: Horario por defecto al agregar un negocio

Decisiones técnicas del plan [plan.md](plan.md). Cada una indica qué se eligió, por qué y qué se
descartó.

## §1 El horario por defecto son filas normales de `opening_hours`

**Decisión**:
- Nueva clase `DefaultOpeningHours`, junto a `DefaultServices`, con:
  - los días 1 a 7 (ISO: lunes = 1, domingo = 7, como guarda la pantalla Horarios);
  - la apertura `09:00` y el cierre `18:00`.
- `BusinessCreationResource.create` inserta las siete filas después de los servicios por defecto,
  dentro del mismo `@Transactional`. Si algo falla, no se guarda nada (RF-02).
- Las filas no llevan ninguna marca: Horarios las muestra, edita y elimina como cualquier otra
  (RF-03, CA-02, CA-07).
- Las horas son locales de República Dominicana: `opening_hours` guarda `LocalTime` y la
  disponibilidad ya las interpreta en `America/Santo_Domingo` (spec 001).

**Alternativas descartadas**:
- **Una bandera "usa horario por defecto" en el negocio**: crearía dos tipos de horario y la
  disponibilidad tendría que tratarlos distinto.
- **Crear el horario desde el frontend después de guardar**: serían dos pasos y podría quedar un
  negocio sin horario si el segundo falla (RF-02).

## §2 Recordatorio único después de guardar

**Decisión**:
- Nuevo `NewBusinessNoticeService` (frontend, `providedIn: 'root'`) con `mark(businessId)` y
  `take(businessId): boolean`. `take` devuelve `true` una sola vez y borra la marca.
- "Agrega tu negocio" llama a `mark(id)` antes de navegar a `/gestion/{id}/agenda`.
- La agenda llama a `take(businessId)` al abrirse:
  - si devuelve `true`, muestra el mensaje de CA-06 (tipo `info`) con el enlace
    "Ir a Horarios" a `/gestion/{id}/horarios`;
  - al cambiar de pestaña y volver, o al recargar, ya no aparece (CA-08).

**Alternativas descartadas**:
- **Parámetro en la URL (`?nuevo=1`)**: reaparece al recargar o al compartir el enlace.
- **`localStorage` o un campo en la base**: guarda estado para un aviso de una sola vez
  (Principio I).

## §3 Texto de "Agrega tu negocio"

La nota pasa a decir: "Tu negocio empezará con los servicios más comunes y abierto todos los días
de 9:00 a.m. a 6:00 p.m. Podrás cambiarlos en Servicios y en Horarios." (CA-05).
