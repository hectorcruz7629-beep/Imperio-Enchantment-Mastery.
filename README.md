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
| Configuración Forge | Activar dominio, nivel máximo, multiplicador global y XP por actividad. |
| Datapack | Añadir objetos a categorías y definir árboles, nodos, costes y requisitos. |
| Resource pack | Cambiar iconos, texturas de interfaz y traducciones. |
| Adaptador opcional | Conectar mecánicas especiales de otros mods cuando sus APIs/eventos lo requieran. |

## Estado real

La base Forge compila en GitHub Actions. El código actual incluye configuración Forge, clasificación de equipo por tags, datos persistentes por ItemStack con UUID, fuentes iniciales de XP (combate, disparos, minería y armadura) y carga/validación de árboles desde datapacks.

Todavía faltan la ejecución de efectos y desbloqueos, la interfaz de la mesa, el renderizado de iconos, los perfiles de objetos, las integraciones específicas con mods y la progresión de jefes. Las definiciones JSON cargan y validan datos, pero no aplican aún sus efectos.

## Documentación y ejemplos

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
