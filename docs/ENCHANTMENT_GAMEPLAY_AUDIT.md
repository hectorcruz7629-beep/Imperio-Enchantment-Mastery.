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


## Segunda revisión estática: contrapartidas y escalados cuantificados

Se contrastaron directamente con los manejadores los siguientes efectos y se reflejan ahora en la interfaz:

- **Deudor de Acero:** +2.5% por rango y por golpe de una cadena de hasta 8 impactos; cada tercer impacto añade agotamiento de 0.12 por rango; la cadena se reinicia al cambiar de objetivo o superar 3 s.
- **Juramento del Carnicero:** +8% por rango contra el objetivo marcado durante 6 s; el primer impacto contra un objetivo nuevo sufre −10%.
- **Acero Quebradizo:** daño adicional basado en la armadura, limitado a +20%; −1 punto de durabilidad por segundo al golpear objetivos con armadura.
- **Cazador de Titanes:** contra criaturas con al menos 80 puntos de salud máxima, el bono crece de +5% en I hasta +45% en V.
- **Verdugo Solitario / Segador de Hordas:** el primero aporta +5% por rango cuando el objetivo no tiene otros enemigos a 8 bloques; el segundo suma +2.5% por rango y enemigo cercano, hasta 6 enemigos.
- **Luz del Penitente / Umbral Sombrío / Puñalada del Olvido:** +8% por rango contra no muertos, +5% por rango con luz local 4 o inferior y +12% por rango en un golpe por la espalda, respectivamente.
- **Rompecorazas / Sentencia:** Rompecorazas usa la armadura del objetivo y limita su bono a +24%; Sentencia añade +15% por rango contra no jefes con 15% de salud o menos.
- **Danza de Cuervos:** cadena de hasta 5 impactos al mismo objetivo con ventana de 2 s; el daño sube +2% por rango y etapa, y la velocidad de ataque escala hasta +60% en rango III.
- **Ojo Maldito:** a 24 bloques o más alcanza +18% de daño por rango; a corta distancia aplica una penalización que puede rondar −21% en rango III.
- **Ofrenda del Arquero:** +12% de daño por rango a cambio de 0.5 puntos de salud por rango, sin bajar de 1 punto de salud.
- **Primer Virote / Virote Final / Cazajefes:** +8% por rango contra objetivos casi intactos o por debajo de 35% de salud; Cazajefes acumula hasta 5 impactos contra objetivos de 80 o más puntos de salud máxima.
- **Fragmentación / Virote Explosivo / Cámara de Azufre:** sus radios, porcentajes de daño de área y duración de fuego se muestran por rango, sin afirmar que rompen bloques.

Estas cifras son lectura estática del código de esta revisión. El balance final sigue sujeto a pruebas en Minecraft, especialmente por armaduras, jefes y mods que alteran salud/armadura de entidades.


### Otras condiciones de combate verificadas

- **Eco del Verdugo:** cada tercer golpe al mismo objetivo dentro de 3 s añade daño mágico equivalente al 15% por rango (hasta 45%).
- **Hambre del Arma:** cada muerte aporta +0.75% de daño por rango, con tope de +35%; morir reinicia el contador.
- **Brasa Latente:** cada 5 impactos al mismo objetivo dentro de 4 s lo incendia durante 3–5 s según el rango.
- **Escarcha del Sepulcro / Veneno de Cripta:** se muestran sus duraciones y niveles reales de Lentitud/Veneno por rango.
- **Hemorragia Carmesí:** cada cuarto impacto acumulado inflige 1.5% de salud máxima por rango, limitado a 8% por activación.
