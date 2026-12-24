# Auditoría de efectos de Imperio — 24 de diciembre de 2026

## Alcance de la revisión

Revisión estática de los 13 árboles de equipo integrados y sus manejadores Forge. Se localizaron 295 nodos de catálogo en los árboles. La búsqueda de referencias de efecto encontró 293 identificadores en los manejadores de juego; los dos restantes, Recarga Táctica y Segundo Salto, son acciones de entrada/teclas y se procesan en su ruta de paquetes, no como efectos de impacto.

La presencia de una referencia en código no garantiza que el comportamiento coincida con su descripción. La revisión manual detectó discrepancias concretas que se corrigen en esta versión.

## Correcciones implementadas

### Arco

- **Lluvia de Juicio:** ahora genera un proyectil adicional real, no daño mágico de área. Solo cuenta disparos completamente cargados. Rango I: cada 5 disparos; II: cada 4; III: cada 3. El disparo activado crea exactamente una flecha adicional con una ligera dispersión. El contador queda guardado en el arco.
- **Ojo de Halcón:** aplica Resplandor y una marca ligada al arquero durante 7 segundos en rango I y 9 segundos en rango II. Los siguientes disparos del mismo arquero contra el objetivo marcado reciben +6% de daño por rango.
- **Señuelo:** crea un campo en el punto de impacto: radio de 9 bloques durante 6 segundos en rango I y 11 bloques durante 8 segundos en rango II. Los hostiles se desplazan al área y, si hay hostiles de otro tipo cerca, se fijan como objetivos entre sí. El efecto ya no ordena a la criatura atacada que persiga al arquero.
- **Rompeposturas Lejano:** el daño adicional aumenta linealmente con la distancia hasta 40 bloques, a razón de 8% por rango (máximo 24% en rango III). Mantiene la ralentización y debilidad breve.

### Espadas y hachas

- **Quiebraposturas:** la secuencia contra el mismo enemigo necesita 4 golpes en rango I, 3 en II y 2 en III/IV. Los golpes deben producirse dentro de una ventana de 3 segundos. Al completarla aplica ralentización, de mayor duración en rangos altos y reducida contra jefes.

### Interfaz y exclusividades

- Los requisitos de nodos que faltan aparecen como enlaces seleccionables; al pulsar el nombre, la cámara se desplaza hacia ese nodo.
- Cuando una elección exclusiva o incompatibilidad bloquea un nodo, la pantalla muestra el nombre del encantamiento que causa el bloqueo. Si ese encantamiento existe en el árbol actual, su nombre también permite saltar a su nodo.
- En el arco, Infinidad y Reparación pertenecen al mismo grupo exclusivo y son incompatibles. Infinidad requiere además Irrompibilidad y Maldición de Desaparición. El bloqueo ahora debe identificar Reparación en vez de decir únicamente «otra rama».

## Pruebas pendientes dentro de Minecraft

1. Lluvia de Juicio: rango I, disparar cinco flechas completamente cargadas; comprobar que solo el quinto disparo crea exactamente una flecha extra. Repetir con rangos II y III (cuatro y tres disparos).
2. Ojo de Halcón: marcar un enemigo y dispararle de nuevo con el mismo arco antes de que expire la marca; comparar el daño de los disparos posteriores.
3. Señuelo: disparar cerca de varios hostiles de tipos distintos y observar si se acercan al punto y se atacan entre sí; comprobar que no persiguen al arquero por efecto del encantamiento.
4. Rompeposturas Lejano: comparar impactos al mismo objetivo desde distancias cortas y desde 20 y 40 bloques.
5. Quiebraposturas: comprobar la secuencia de golpes por rango y contra un jefe.
6. Infinidad: poner Reparación en el arco, seleccionar Infinidad y comprobar que se indica Reparación como conflicto y que el enlace lleva a su nodo.

La compilación de Forge no sustituye estas pruebas de combate. Los valores son una primera configuración de balance y podrán ajustarse con los resultados dentro del juego.
