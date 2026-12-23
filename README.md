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

## Qué hace cada capa

| Capa | Para qué sirve |
|---|---|
| Configuración Forge | Activar dominio, nivel máximo, multiplicador global y XP por actividad. |
| Datapack | Añadir objetos a categorías y definir árboles, nodos, costes y requisitos. |
| Resource pack | Cambiar iconos, texturas de interfaz y traducciones. |
| Adaptador opcional | Conectar mecánicas especiales de otros mods cuando sus APIs/eventos lo requieran. |

## Estado real

La base Forge compila en GitHub Actions. Además de configuración, clasificación por tags y dominio persistente por ItemStack, ya existe una interfaz de árbol con selección de nodos, sincronización servidor-cliente y desbloqueo validado en servidor. Las elecciones excluyentes se guardan en el propio objeto, por lo que cada arma conserva su ruta.

El primer árbol de espada contiene cuatro ramas paralelas (Filo, Duelista, Llamas y Cazador), una convergencia que exige completar las cuatro y una bifurcación legendaria con dos opciones mutuamente excluyentes. Se añadieron dos encantamientos originales: Eco del Vacío (potencia cada tercer golpe consecutivo al mismo objetivo) y Marca del Verdugo (más daño contra objetivos con poca salud). La compilación de Forge y la validación de contenido pasan en GitHub Actions; todavía falta probar estas nuevas mecánicas dentro de un cliente y servidor reales de Minecraft.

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
