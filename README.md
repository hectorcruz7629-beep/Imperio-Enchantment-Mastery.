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

La interfaz se abre **al hacer clic derecho sobre la mesa de encantamientos vanilla**. Imperio sustituye su pantalla vanilla por el menú de Maestría. Ya no necesita una tecla de depuración.

- Siete árboles iniciales cargados como datapack interno: cuerpo a cuerpo, armadura, arco, ballesta, tridente, élitros y herramientas.
- La interfaz lee categorías, ramas, nodos, posiciones, conexiones, iconos, descripciones, costes, requisitos y efectos desde JSON.
- Las categorías no están limitadas a una lista Java: un datapack puede añadir categorías y árboles nuevos.
- El servidor carga y valida los árboles, y envía una instantánea comprimida al menú del cliente.
- Fondo de piedra oscuro, nodos separados y panel lateral de detalles.

**Alcance de esta fase:** la mesa ya abre el menú y muestra los árboles de datapack. La compra/desbloqueo autoritativo de nodos, el descuento de materiales y la aplicación de efectos todavía se desarrollan como siguiente capa funcional. La pantalla no presenta esos controles como terminados.

Consulta [la guía de la mesa y los árboles de datapack](docs/MASTERY_SCREEN_PREVIEW.md).

## Qué hace cada capa

| Capa | Para qué sirve |
|---|---|
| Configuración Forge | Activar dominio, nivel máximo, multiplicador global y XP por actividad. |
| Datapack | Añadir objetos a categorías y definir árboles, nodos, costes y requisitos. |
| Resource pack | Cambiar iconos, texturas de interfaz y traducciones. |
| Adaptador opcional | Conectar mecánicas especiales de otros mods cuando sus APIs/eventos lo requieran. |

## Estado real

La base Forge incluye configuración, clasificación de equipo por tags, dominio/XP persistente por ItemStack, XP inicial por actividades, carga y validación de árboles desde datapacks, catálogo de encantamientos vanilla y el menú de Maestría conectado a la mesa de encantamientos.

El menú se abre desde la mesa vanilla, y su contenido se deriva de las definiciones cargadas por el servidor. Se añadieron siete árboles iniciales dentro de los recursos del mod. El progreso personal, los costes/materiales y la ejecución de efectos de nodos aún no están conectados al menú; tampoco están completos el seguimiento de jefes y los adaptadores específicos de otros mods.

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
