# Arquitectura de Imperio — Enchantment Mastery

Imperio es un único mod Forge para **Minecraft Java 1.20.1 / Forge 47.4.0**. El mod proporciona el motor, la mesa de maestría, las reglas y los tipos de efecto. Los datapacks aportan ramas, nodos, textos, conexiones, requisitos y parámetros de los efectos existentes.

## Principio de diseño

**El mod contiene el sistema; los datapacks contienen el contenido.**

- El mod registra y abre la mesa de maestría, carga/valida definiciones, sincroniza el árbol al cliente, conserva progreso y ejecuta efectos permitidos.
- Un datapack puede añadir un árbol, una categoría nueva, cualquier cantidad de nodos, ramificaciones y conexiones, costes, requisitos, encantamientos registrados y habilidades configuradas.
- Un resource pack puede cambiar texturas, iconos y traducciones sin modificar las reglas del servidor.
- Las integraciones opcionales amplían compatibilidad cuando un mod necesita una API o evento especial.

## Mesa de Maestría

La entrada normal es la **mesa de encantamientos vanilla**. Al hacer clic derecho, Imperio cancela la pantalla vanilla y abre un menú Forge desde el servidor.

1. El servidor valida que el bloque objetivo sea una mesa de encantamientos.
2. El servidor carga las definiciones vigentes de los datapacks.
3. El menú envía al cliente una instantánea GZIP limitada de los árboles válidos.
4. El cliente presenta los árboles y nodos; no decide costes ni progreso.
5. El menú verifica distancia y que la mesa siga existiendo.

No hay una tecla de depuración como método normal de apertura.

## Árboles de habilidades

Los árboles se cargan desde:

`data/<namespace>/imperio/skill_trees/<file>.json`

El ID del árbol debe coincidir con `<namespace>:<file>`. El campo `category` es una etiqueta libre, no un enum de Java. Cualquier datapack puede introducir, por ejemplo, `melee`, `soulslike`, `hexes`, `mobility` o una categoría propia.

Cada árbol define:
- `title` y `description`: claves de traducción.
- `nodes`: ID, tipo de nodo, posición, icono, título, descripción, coste, requisitos y efectos.
- `connections`: enlaces dirigidos entre IDs de nodos.

El cargador valida IDs, campos requeridos, costes no negativos, tipos permitidos, referencias de conexiones, grupos de elección, existencia de encantamientos y sus niveles máximos. Los árboles inválidos se omiten individualmente con un mensaje accionable.

## Encantamientos y habilidades

### Encantamientos existentes

Un nodo puede usar `unlock_enchantment` con un ID ya registrado en Forge. Esto incluye Minecraft vanilla y encantamientos de otros mods instalados. Imperio valida el objeto, el nivel máximo y las incompatibilidades antes de aplicar el encantamiento mediante las APIs nativas de Minecraft.

### Habilidades propias de Imperio

Una habilidad personalizada se representa como un nodo/efecto de Imperio y su progreso se guarda en el objeto. Los datapacks pueden configurar cualquier tipo de efecto que el motor de Imperio ya soporte.

**Límite técnico importante:** un datapack no puede añadir por sí mismo una clase Java ni registrar una instancia nueva en el registro de encantamientos de Minecraft 1.20.1. Puede crear ramas y habilidades declarativas usando efectos implementados por Imperio. Para una mecánica completamente nueva, primero se implementa un manejador genérico/seguro en el mod; después se expone como tipo de efecto parametrizable para datapacks.

Por ello, los encantamientos personalizados del modpack se incorporarán como contenido del datapack personal, no como 210 registros obligatorios en el JAR base.

## Orden de implementación

1. **Core y equipo:** configuración, tags de objetos, XP y datos persistentes por ItemStack.
2. **Árboles:** cargador/validador de datapacks, nodos, conexiones, grupos exclusivos y especiales.
3. **Mesa:** reemplazo del menú vanilla, menú sincronizado y pantalla que dibuja definiciones dinámicas.
4. **Progreso:** desbloqueos de servidor, requisitos, costes, exclusividad y persistencia de decisiones.
5. **Efectos:** motor de efectos genéricos permitido y hooks para habilidades.
6. **Encantamientos registrados:** compatibilidad vanilla y con registros de otros mods.
7. **Contenido personal:** datapack IMPERIO para los árboles y habilidades del modpack.

## Extensión mediante datapacks y resource packs

### Datapacks

Pueden añadir archivos de árboles, nuevas etiquetas de categoría, nodos, ubicaciones, conexiones, costes, requisitos, elecciones y efectos existentes. También pueden ampliar tags de objetos para incluir armas y equipo de otros mods.

### Resource packs

Pueden reemplazar recursos de GUI, iconos y traducciones. Los resource packs no cambian la autoridad del servidor, los costes ni el progreso.

## Reglas de seguridad

- El servidor es la autoridad para XP, desbloqueos, costes, materiales, compatibilidad y cambios de objetos.
- El cliente solo presenta la definición sincronizada y envía solicitudes.
- Los efectos se ejecutan desde una lista permitida y validada; no se aceptan nombres de clases ni código arbitrario desde JSON.
- Las integraciones opcionales solo se cargan cuando el mod externo está presente.
- No se cargan clases de cliente desde código común ni clases opcionales de mods ausentes.
- El progreso por objeto debe sobrevivir a guardar, soltar, reparar, comerciar e intercambiar el objeto.

## Estado de esta fase

La interacción de mesa, el menú sincronizado, el cargador de categorías libres y la pantalla basada en árboles de datapack están en implementación. El siguiente hito es conectar el progreso real, costes y ejecución de efectos de nodos.
