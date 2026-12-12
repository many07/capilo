<!--
Sync Impact Report
- Version: 1.0.0 → 1.1.0 (MINOR: se amplía la guía del Principio V)
- Principios modificados: V. Datos del usuario con respeto — distingue a los clientes finales
  (solo lo imprescindible para agendar) de los gestores (datos para identificar su cuenta o su
  negocio, cada uno con su propósito escrito en la spec)
- Secciones añadidas: ninguna
- Secciones eliminadas: ninguna
- Motivo: la spec 003 pide al gestor nombre, documento, dirección y RNC; el análisis señaló que el
  texto anterior ("solo lo imprescindible para agendar una cita") no contemplaba a los gestores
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

- A los clientes finales se les pide solo la información imprescindible para agendar una cita.
- A los gestores se les puede pedir información para identificar su cuenta o su negocio, siempre
  que la spec diga para qué sirve cada dato. Sin un propósito escrito, no se pide.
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

**Version**: 1.1.0 | **Ratified**: 2026-12-06 | **Last Amended**: 2026-12-11
