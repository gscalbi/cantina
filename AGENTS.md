# Cantina CFBC · guía para agentes

App KMP para pedir comida a la cantina del Conesa Foot Ball Club. Dos roles en la misma app: cliente y cantina.

## Antes de tocar algo

1. [`docs/convenciones.md`](docs/convenciones.md): cómo se programa. Es obligatorio y manda sobre cualquier otra guía o skill.
2. [`docs/investigacion.md`](docs/investigacion.md): el lugar, los pagos y las decisiones tomadas.
3. [`design/BRIEF.md`](design/BRIEF.md): qué resuelve cada pantalla.

## Reglas

- No inventes decisiones de producto, datos del club, menú, precios ni horarios. Si falta algo, preguntá.
- El diseño elegido manda. Un estado que no está diseñado se consulta.
- El repo es **público**: nada de claves, tokens, datos personales ni `local.properties`.
- Ningún cambio directo a `main`: rama, PR y revisión.
- No copies código de los repos de Philipp Lackner: no tienen licencia abierta. Seguí las reglas.

## Para reviewers

- Revisá contra `docs/convenciones.md` y citá el código: `MVI-4 · archivo:línea · problema · arreglo`.
- **Bloquean:** bugs que se pueden demostrar, todo `PAY-*`, `ERR-4`, dependencias entre capas o features (`MOD-1` a `MOD-4`) y
  código que solo funciona en una de las dos plataformas (`MOD-5`).
- **Se corrigen antes de integrar:** el resto de las reglas, si el cambio las rompe.
- **No se comentan:** gustos, formato que ya controla ktlint o detekt, ni código anterior que el cambio no toca.
- También es un hallazgo el código que sobra (`SIM-*`), si mostrás la alternativa más simple.
- Si una regla molesta en un caso real, proponé cambiarla en su propio PR. No la ignores.
