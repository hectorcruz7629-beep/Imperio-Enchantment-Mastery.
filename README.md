# Imperio: Enchantment Mastery

Mod propio para **Minecraft Java 1.20.1 + Forge 47.4.0**, diseñado para añadir progresión RPG a armas, armaduras, arcos y herramientas sin exigir mods auxiliares como Waifing o KubeJS.

## Objetivo

- Dominio persistente e independiente por objeto.
- Árboles de espada, armadura, arco y herramienta, con ramas normales, exclusivas y especiales.
- Desbloqueos globales de servidor y decisiones individuales de cada jugador.
- Mesa/estación propia para consultar, desbloquear y aplicar habilidades.
- Integración genérica con equipo de otros mods mediante tags y perfiles de datos.
- Integraciones opcionales para sistemas especiales de combate o equipo.
- Contenido ampliable mediante datapacks y presentación modificable mediante resource packs.

## Qué hace cada capa

| Capa | Para qué sirve |
|---|---|
| Configuración Forge | Reglas globales del servidor: activar dominio, nivel máximo y multiplicador de XP. |
| Datapack | Añadir armas a categorías, definir árboles, nodos, costes y requisitos de jefes. |
| Resource pack | Cambiar iconos, texturas de interfaz y traducciones. |
| Adaptador opcional | Conectar mecánicas especiales de otros mods cuando sus APIs/eventos lo requieran. |

## Compatibilidad con equipo de otros mods

Un datapack podrá añadir el ID exacto de un arma a un tag de Imperio, por ejemplo `imperio_enchantment_mastery:weapons/swords`. Eso permite que el objeto use el sistema genérico de dominio sin añadir una dependencia obligatoria al mod del arma.

Las armas con combos, posturas, animaciones, ranuras o sistemas de daño propios pueden necesitar un adaptador opcional. Clasificar un objeto no garantiza por sí solo compatibilidad con todas sus mecánicas especiales.

Guía y ejemplos:
- [Compatibilidad](docs/COMPATIBILITY.md)
- [Datapacks y resource packs](docs/DATAPACKS_AND_RESOURCE_PACKS.md)
- [Ejemplo de datapack](examples/imperio-addon-datapack/)
- [Ejemplo de resource pack](examples/imperio-addon-resourcepack/)

## Estado real del proyecto

**Base de proyecto compilada en GitHub Actions.** Los sistemas de dominio, árboles, estación e integraciones todavía están en desarrollo. Los JSON de árboles de ejemplo documentan el formato previsto; aún no son cargados por el juego.

## Entorno de desarrollo

- Java: 17 (64 bits)
- Minecraft: 1.20.1
- Forge: 47.4.0
- Gradle: 8.8
- ForgeGradle: 6.x

En Windows, ejecuta `gradlew.bat build` para compilar y `gradlew.bat runClient` para abrir el cliente de desarrollo. El JAR se genera en `build/libs/`. GitHub Actions compila en cada push y pull request.

## Licencia

**All Rights Reserved.** El hecho de que el repositorio sea público no concede permiso de redistribución o modificación.
