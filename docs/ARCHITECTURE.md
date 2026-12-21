# Arquitectura prevista

El mod se diseña como un único JAR con módulos internos. Las integraciones opcionales no deben ser dependencias obligatorias.

## Subsistemas

- Core: configuración, eventos comunes y servicios centrales.
- Progression: nodos, ramas normales/exclusivas/especiales, requisitos, costes y decisiones del jugador.
- Item mastery: dominio independiente almacenado en cada ItemStack elegible.
- Player progression: datos individuales del jugador, separados del dominio de cada objeto.
- World progression: desbloqueos compartidos del servidor, como jefes derrotados y reliquias obtenidas.
- Enchantments: catálogo de encantamientos registrados y reglas de compatibilidad.
- Workstation UI: bloque/menú/pantalla propios para consultar, desbloquear y aplicar habilidades.
- Networking: el servidor valida todos los costes y elecciones; el cliente solo presenta la interfaz.
- Compatibility: adaptadores separados para Apotheosis, Epic Fight, Curios, armas y mods de jefes.

## Reglas técnicas

1. El servidor es la autoridad para experiencia, costes, desbloqueos y cambios de objetos.
2. Los datos de dominio deben serializarse con el objeto y sobrevivir al guardado, descarte, intercambio y reinicio.
3. Los objetos elegibles se detectarán mediante categorías/etiquetas y reglas configurables, no con una lista rígida de IDs vanilla.
4. Un encantamiento de otro mod se puede detectar por su registro; no se debe asumir que podemos alterar la lógica interna de su efecto.
5. Las integraciones se activan solo cuando el mod externo está instalado.
6. Los jefes vinculados a estructuras requieren validar su encuentro original; no basta con contar cualquier entidad muerta del mismo tipo.
7. Las decisiones sobre progresión A/B/C y armaduras se mantienen configurables hasta que queden confirmadas.

## Próximos hitos

1. Implementar datos persistentes por ItemStack y pruebas de copia/serialización.
2. Implementar un árbol de prueba mínimo para espada.
3. Añadir el bloque, menú y pantalla de la estación de encantamientos.
4. Añadir integración inicial con el registro de encantamientos y Apotheosis.
5. Añadir adaptadores de combate (Epic Fight) y equipos.
6. Añadir seguimiento de jefes y desbloqueos globales.
