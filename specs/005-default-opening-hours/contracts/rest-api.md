# REST API Contract: Horario por defecto (cambios sobre la spec 004)

Base `/api`. Lo que no aparece aquí sigue como en el
[contrato de la spec 004](../../004-friendly-signup-username/contracts/rest-api.md).

## Negocios

| Método y ruta | Cuerpo | Respuesta | RF / CA |
|---------------|--------|-----------|---------|
| `POST /businesses` | Sin cambios: `{ name, address, rnc? }` | Sin cambios: `201 { id, name, slug }`. **Cambia el efecto**: además de los 11 servicios, crea 7 rangos de atención (lunes a domingo, 09:00–18:00). Con datos inválidos no crea nada | RF-01, RF-02 · CA-01, CA-04 |
| `GET /businesses/{id}/opening-hours` | — | Sin cambios de forma; un negocio nuevo devuelve los 7 rangos | CA-02 |
| `GET /public/businesses/{slug}/availability?serviceId=…` | — | Sin cambios de forma; un negocio nuevo ofrece horas de 9:00 a 18:00 todos los días | CA-03 |

## Frontend

| Ruta | Cambio |
|------|--------|
| `/negocios/nuevo` | La nota dice que el negocio empezará con los servicios más comunes y abierto todos los días de 9:00 a.m. a 6:00 p.m. (research §3) |
| `/gestion/{id}/agenda` | Justo después de crear el negocio, y solo esa vez: "Tu negocio abre todos los días de 9:00 a.m. a 6:00 p.m. Cámbialo en Horarios si no es tu horario real." con el enlace "Ir a Horarios" |
