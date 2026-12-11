<!--
Sync Impact Report
- Version: (template) → 1.0.0
- Principios definidos: I. Simplicidad ante todo; II. Idioma y mercado; III. Cero alcance fantasma;
  IV. Verificable por una persona no técnica; V. Datos del usuario con respeto;
  VI. Accesible en escritorio y móvil
- Secciones añadidas: Restricciones, Flujo de trabajo, Gobernanza
- Secciones eliminadas: ninguna
- TODOs pendientes: ninguno
-->

# Constitución de Capilo

Capilo es una página web para agendar citas en salones de belleza.

## Core Principles

### I. Simplicidad ante todo

Entre dos soluciones, se elige SIEMPRE la más simple. Esto es una versión 1: nada de
complejidad anticipada, abstracciones "por si acaso" ni dependencias que no hagan falta hoy.

### II. Idioma y mercado

- El código (variables, funciones, clases, archivos) se escribe en **inglés**.
- Todo lo que ve el usuario (textos, botones, mensajes, errores, correos) va en **español**.

### III. Cero alcance fantasma

Solo se implementa lo que está escrito en la spec. Si surge una idea nueva, se **propone**,
no se construye. Nada entra al código sin estar antes en la spec.

### IV. Verificable por una persona no técnica

Cada criterio de éxito DEBE poder comprobarse usando la app, sin leer código. Si un criterio
solo se puede verificar mirando el código, hay que reescribirlo.

### V. Datos del usuario con respeto

- Se pide solo la información imprescindible para agendar una cita.
- Nunca se escriben claves, contraseñas ni secretos en el código; van en configuración
  externa (por ejemplo, variables de entorno).

### VI. Accesible en escritorio y móvil

La app DEBE funcionar y ser cómoda de usar tanto en computadora como en celular. Cada
pantalla se comprueba en ambos tamaños antes de darla por terminada.

## Restricciones

- Ante la duda entre añadir algo o no, no se añade.
- Cualquier dependencia o pieza técnica nueva debe justificarse por una necesidad de la spec.

## Flujo de trabajo

1. Primero la spec; después el plan; después el código.
2. Antes de dar algo por terminado, se revisa contra estos seis principios.
3. Las ideas fuera de la spec se anotan como propuestas para una versión futura.

## Governance

- Esta constitución está por encima de cualquier otra práctica del proyecto.
- Cambiarla requiere escribir el cambio, explicar el motivo y subir la versión:
  MAJOR si se quita o redefine un principio, MINOR si se añade uno, PATCH si solo se aclara.
- Cada spec, plan y revisión debe confirmar que cumple con estos principios.

**Version**: 1.0.0 | **Ratified**: 2026-12-06 | **Last Amended**: 2026-12-06
