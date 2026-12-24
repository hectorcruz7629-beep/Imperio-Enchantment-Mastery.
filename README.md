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

- Progresión individual por objeto, controlada principalmente por materiales de exploración.
- Un nodo por encantamiento; el mismo nodo se mejora para aumentar su rango permitido.
- La mesa de encantamientos abre directamente la interfaz de Imperio, sin tecla de acceso rápido.
- Los libros encantados reales se aplican en el yunque y requieren tanto el rango desbloqueado como materiales adicionales.
- Interfaz gráfica compatible con el paquete externo Imperio UI Resource Pack v3, con marcos cuadrados y conectores de ramas.
- Desbloqueos y decisiones de ruta individuales por objeto.
- Integración genérica con equipo de otros mods mediante tags y perfiles de datos.
- Integraciones opcionales para sistemas especiales de combate o equipo.
- Contenido ampliable mediante datapacks y presentación modificable mediante resource packs.

## Qué hace cada capa

| Capa | Para qué sirve |
|---|---|
| Configuración Forge | Activar datos de dominio e XP de actividad opcionales; no son requisito para mejorar nodos. |
| Datapack | Asociar objetos/tags a cualquier árbol y definir ramas, nodos, costes, requisitos y progresión. |
| Resource pack | Cambiar iconos, texturas de interfaz y traducciones. |
| Adaptador opcional | Conectar mecánicas especiales de otros mods cuando sus APIs/eventos lo requieran. |

## Estado de implementación

La rama de restauración conserva el sistema de progresión material por objeto, los árboles ramificados, nodos únicos por encantamiento, costes para desbloqueos y mejoras de rango, y la comprobación de materiales al aplicar libros en el yunque. La interfaz de la mesa se rediseñó como un mapa pixel-art de piedra y cobre con flechas de progresión, nodos por rareza y marcos de elecciones excluyentes. Las herramientas están separadas en árboles de hacha, pico, pala, azada, tijeras y caña de pescar; ya no comparten sus encantamientos específicos. Los perfiles de objetos por datapack permiten crear familias personalizadas para equipo de otros mods.

Los libros siguen siendo libros encantados vanilla: el árbol no aplica el encantamiento automáticamente. Los intercambios vanilla de libros encantados del bibliotecario se reservan al nivel maestro. Apotheosis es opcional y puede ampliar el límite efectivo de los rangos.

La compilación de la rama de restauración y la validación de contenido pasan en GitHub Actions. Las pruebas dentro de un cliente/servidor real y el encuadre definitivo con Imperio UI Resource Pack v3 siguen pendientes; una compilación correcta no sustituye la prueba dentro del juego.
 
## Documentación y ejemplos

- [Encantamientos vanilla 1.20.1](docs/VANILLA_ENCHANTMENT_SUPPORT.md)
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
