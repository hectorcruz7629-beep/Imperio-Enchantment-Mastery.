# Imperio: Enchantment Mastery

Mod propio para **Minecraft Java 1.20.1 + Forge 47.4.0**, diseñado para añadir progresión RPG a armas, armaduras, arcos y herramientas sin exigir mods auxiliares como Waifing o KubeJS.

## Orden de desarrollo

Primero completaremos **los 39 encantamientos vanilla de Minecraft 1.20.1**, conservando su comportamiento nativo. Después añadiremos adaptadores para encantamientos de otros mods.

- El catálogo lee el registro de encantamientos de Forge.
- La aplicación valida los niveles máximos, aceptación del objeto e incompatibilidades.
- Minecraft conserva la ejecución real de los efectos vanilla; Imperio administra desbloqueos, costes y progresión.
- Las habilidades especiales propias de Imperio tendrán un motor de efectos separado.

Consulta [la matriz de encantamientos vanilla](docs/VANILLA_ENCHANTMENT_SUPPORT.md).

## Objetivo

- Dominio persistente e independiente por objeto.
- Árboles de espada, armadura, arco y herramienta, con ramas normales, exclusivas y especiales.
- Desbloqueos globales de servidor y decisiones individuales de cada jugador.
- Mesa/estación propia para consultar, desbloquear y aplicar habilidades.
- Integración genérica con equipo de otros mods mediante tags y perfiles de datos.
- Integraciones opcionales para sistemas especiales de combate o equipo.
- Contenido ampliable mediante datapacks y presentación modificable mediante resource packs.

## Interfaz de maestría

La primera pantalla de **IMPERIO — MAESTRÍA** ya está implementada como prototipo visual interactivo. En un mundo de desarrollo, pulsa **K** para abrirla.

- Siete categorías visuales: armas cuerpo a cuerpo, armaduras, arcos, ballestas, tridente, élitros y herramientas.
- Árbol con conexiones legibles, nodos separados y cinco etapas estructurales por categoría.
- Estados ilustrativos diferenciados: completado, disponible y bloqueado.
- Panel lateral de detalles y cierre con ESC o el botón Cerrar.
- Fondo de piedra oscuro con cuadrícula discreta; no se dibujan partículas encima de textos ni controles.

**Esta pantalla es todavía una vista previa:** los estados y costes son ilustrativos. No consume materiales ni desbloquea habilidades. El motor de desbloqueos, la persistencia de decisiones y la estación de encantamiento se conectarán en una fase posterior. Consulta [la guía de la pantalla](docs/MASTERY_SCREEN_PREVIEW.md).

## Catálogo de encantamientos personalizados

La primera propuesta de contenido registra **210 encantamientos personalizados** en siete familias, con nombres, descripciones y niveles máximos en español e inglés. Cinco nombres especiales permanecen reservados hasta definir su familia, nivel y comportamiento. Consulta [el catálogo y el estado de efectos](docs/CUSTOM_ENCHANTMENTS.md).

Los primeros manejadores de efectos ya cubren daño condicional, robo de vida, estados alterados y defensa. Los efectos que requieren estamina, esquiva, vuelo avanzado, proyectiles especiales o minería/recolección en área se implementarán al conectar esos subsistemas; no se presentan como terminados.

## Qué hace cada capa

| Capa | Para qué sirve |
|---|---|
| Configuración Forge | Activar dominio, nivel máximo, multiplicador global y XP por actividad. |
| Datapack | Añadir objetos a categorías y definir árboles, nodos, costes y requisitos. |
| Resource pack | Cambiar iconos, texturas de interfaz y traducciones. |
| Adaptador opcional | Conectar mecánicas especiales de otros mods cuando sus APIs/eventos lo requieran. |

## Estado real

La base Forge compila en GitHub Actions. El código incluye configuración, clasificación de equipo por tags, datos persistentes por ItemStack con UUID, fuentes iniciales de XP, carga/validación de árboles desde datapacks y una primera capa de catálogo/aplicación de encantamientos vanilla.

La pantalla de maestría ya tiene navegación por categorías, selección de nodos y presentación de estados de ejemplo. Todavía faltan la ejecución real de desbloqueos y efectos de nodos, la estación/bloque de encantamiento, el renderizado de iconos personalizados, la progresión completa de todas las familias de objetos, los perfiles de equipo, las integraciones específicas con mods y la progresión de jefes. La capa de catálogo debe pasar su compilación y pruebas dentro del juego antes de considerarse terminada.

## Documentación y ejemplos

- [Encantamientos vanilla 1.20.1](docs/VANILLA_ENCHANTMENT_SUPPORT.md)
- [Interfaz de maestría](docs/MASTERY_SCREEN_PREVIEW.md)
- [Compatibilidad](docs/COMPATIBILITY.md)
- [Datapacks y resource packs](docs/DATAPACKS_AND_RESOURCE_PACKS.md)
- [Ejemplo de datapack](examples/imperio-addon-datapack/)
- [Ejemplo de resource pack](examples/imperio-addon-resourcepack/)

## Entorno

- Java: 17 (64 bits)
- Minecraft: 1.20.1
- Forge: 47.4.0
- Gradle: 8.8
- ForgeGradle: 6.x

En Windows, ejecuta `gradlew.bat build` para compilar y `gradlew.bat runClient` para abrir el cliente de desarrollo. El JAR se genera en `build/libs/`.

## Licencia

**All Rights Reserved.** El hecho de que el repositorio sea público no concede permiso de redistribución o modificación.
