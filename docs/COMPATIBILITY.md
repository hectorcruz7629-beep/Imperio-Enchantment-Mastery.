# Política de compatibilidad

Objetivo: permitir que Imperio funcione en un modpack Forge 1.20.1 con muchos mods sin depender obligatoriamente de ellos ni reemplazar sus mecánicas.

## Prioridad del desarrollo

### Fase 1 — Vanilla completo

Antes de integrar encantamientos de terceros, Imperio completará y probará los 39 encantamientos nativos de Minecraft 1.20.1. La lista, IDs correctos, niveles máximos y comportamientos se documentan en [Vanilla Enchantment Support](VANILLA_ENCHANTMENT_SUPPORT.md).

El juego ejecutará los efectos originales. Imperio se encarga de desbloquear, presentar, validar y aplicar cada encantamiento al ItemStack correcto, respetando máximo nivel, incompatibilidades y reglas de aceptación del objeto.

El catálogo y la validación inicial están en el código; el motor de desbloqueos, la interfaz y las pruebas dentro de Minecraft siguen pendientes.

### Fase 2 — Equipo de otros mods mediante tags

Los tags clasifican equipo externo sin una dependencia Java del mod que lo añadió. Las categorías vanilla ya incluyen espadas, armas pesadas, tridentes, arcos, ballestas, armaduras, élitros, escudos, herramientas, tijeras y cañas de pescar.

**Límite:** clasificar un objeto no significa que todas sus acciones especiales ya generen XP. Los tridentes lanzados, el bloqueo con escudo y algunas habilidades de equipo necesitan eventos o pruebas específicas.

### Fase 3 — Descubrimiento e incorporación de encantamientos externos

El catálogo ya recorre los encantamientos registrados de todos los namespaces externos. Para cada árbol de equipo comprueba `Enchantment#canEnchant` y `ItemStack#canApplyAtEnchantingTable`; no inventa efectos ni reemplaza el comportamiento del mod que registró el encantamiento.

Los encantamientos conocidos se distribuyen en las ramas semánticas disponibles de cada familia. Los IDs que no se puedan clasificar con seguridad van a una rama general, y los metadatos detallados pueden corregirse mediante datapacks.

### Fase 4 — Adaptadores y reglas específicas

Las incompatibilidades nativas se consultan en ambos sentidos. Para conflictos documentados que no queden expuestos por la API estándar, Imperio mantiene una tabla explícita de pares de IDs. Los adaptadores específicos se limitan a integrar reglas de progresión, equipo o compatibilidad; no reimplementan los efectos ajenos.

## Niveles de compatibilidad

1. **Registro genérico:** descubrir el ID, nivel máximo, curse/treasure y metadatos disponibles.
2. **Aplicación genérica:** respetar los hooks de aceptación del objeto y las reglas de compatibilidad.
3. **Adaptador específico:** conectar mecánicas particulares cuando se necesite.

## Reglas

- Nunca asumir que todos los objetos llamados “sword” usan el mismo sistema de ataque.
- No sobrescribir atributos, NBT o datos de otros mods sin una estrategia explícita.
- No reimplementar el efecto de un encantamiento si el juego o el mod de origen ya lo ejecuta.
- Mantener el estado de dominio en los datos de Imperio, sin apropiarse del NBT de otro mod.
- Probar cada integración en cliente y servidor dedicado, con y sin el mod externo.
- Mantener las integraciones opcionales separadas para evitar referencias a clases ausentes.
- Los objetos apilables no reciben dominio individual hasta que exista una política segura de separación de instancias.

## Integraciones candidatas posteriores

| Mod / familia | Estrategia | Estado |
|---|---|---|
| Apotheosis | Adaptador para encantamientos, atributos y mesa | Fase posterior |
| Epic Fight | Adaptador de combate no vanilla | Fase posterior |
| Simply Swords | Tags genéricos y adaptador si sus habilidades lo requieren | Fase posterior |
| Weapons of Miracles | Validar habilidades y atributos propios | Fase posterior |
| Fantasy Weapons / Samurai Dynasty | Tags y perfiles de equipo | Fase posterior |
| Simply Bows | Tags y prueba de proyectiles especiales | Fase posterior |
| Curios / Relics / Artifacts | Adaptador de ranuras y objetos especiales | Fase posterior |
| Cataclysm, Mowzie's Mobs, BOMD y otros jefes | Seguimiento de encuentro y recompensas | Fase posterior |

**Importante:** “Fase posterior” significa no implementado ni probado.


## Clasificación de equipo de otros mods

La resolución del árbol sigue este orden:

1. **Perfil de datapack por ID o tag:** regla explícita y prioritaria; permite asignar cualquier objeto a cualquier árbol cargado.
2. **Tags de Imperio y tags comunes de Forge:** incluyen `forge:tools/swords`, `forge:tools/axes`, `forge:tools/pickaxes`, `forge:tools/shovels`, `forge:tools/hoes` y `forge:tools/shears`.
3. **Clases vanilla:** último recurso para objetos que heredan las clases de Minecraft.

Una espada externa que pertenezca a `forge:tools/swords` o a `imperio_enchantment_mastery:weapons/swords` recibe el árbol `sword`. Los perfiles por ID/tag permiten resolver armas que no publican tags estándar o requieren una familia distinta. Los perfiles tienen prioridad sobre la detección general para permitir excepciones.

Ejemplo de perfil:

```json
{
  "id": "my_addon:greatsword_profile",
  "tree": "imperio_enchantment_mastery:sword",
  "item_tags": ["my_addon:greatswords"],
  "priority": 100
}
```

La clasificación no anula las reglas de compatibilidad: la aplicación del encantamiento sigue validando la categoría del encantamiento y el hook de la mesa del propio objeto. Mods con armas especiales o sistemas de combate propios todavía pueden necesitar un adaptador opcional.


## Integraciones activas: encantamientos externos

### Descubrimiento y clasificación

- Se examinan los encantamientos registrados por Forge en cada recarga de recursos.
- La compatibilidad de equipo se comprueba por objeto real; la rama principal se determina por familia y función estimada a partir del ID registrado.
- El mismo encantamiento puede tener nodos separados en distintos árboles únicamente cuando el mod realmente permite aplicarlo a objetos de esas familias.
- `Random Enchants 2`: `instant_death` queda excluido explícitamente y no se incorpora al árbol.
- Los efectos de los encantamientos externos permanecen bajo control del mod de origen.

### Reglas de compatibilidad

Se conservan las incompatibilidades declaradas por cada encantamiento. Además, la tabla de respaldo registra los conflictos verificados de Mo' Enchants y el conflicto entre Curse of Zeus y Electrified de Extra Enchantments and Curses. Antes de añadir otro par fijo debe comprobarse el ID exacto de la versión soportada.

### Apotheosis

Imperio no reemplaza ni adapta los módulos de Apotheosis. Consulta su máximo efectivo mediante el puente opcional de niveles y conserva la compatibilidad nativa. Cuando Apotheosis eleva el límite de un encantamiento por encima de su máximo original, cada rango adicional recibe costes exponenciales de materiales y experiencia; los rangos normales mantienen sus costes existentes.

### Extra Enchantments and Curses y Enigmatic Legacy

Los encantamientos y maldiciones de Extra Enchantments and Curses pasan por la detección genérica y se colocan según su equipo y función. La integración de Enigmatic Legacy incluye una ruta separada para accesorios Curios: solo se incorporan ahí maldiciones que el propio encantamiento permita aplicar al objeto Curios. Esto conserva la compatibilidad especial de Curse of Eternal Binding en lugar de convertir los accesorios en armaduras o armas convencionales.

La detección de Curios utiliza tags, sin referencias obligatorias a clases de Curios, de modo que Imperio puede cargar aunque Curios no esté instalado.

**Alcance de verificación:** la compilación automatizada valida el código y los recursos del proyecto; el comportamiento final de cada encantamiento debe probarse en una instancia Forge 1.20.1 con las versiones exactas de los mods. No se considera validado en juego solo por aparecer en el registro.


## Propuestas aún no aprobadas

Las convergencias híbridas y las exclusividades entre ramas que aparecen como propuestas en el catálogo no se consideran reglas activas:

- Los nodos `convergence_*` se retiran de los árboles cargados; sus IDs de registro se conservan reservados para no reutilizar ni romper nombres de datos existentes.
- Los nodos personalizados de las parejas propuestas permanecen como nodos normales, sin `choice_group`; por ahora no bloquean el desarrollo conjunto de esas ramas.
- La tabla de exclusividades personalizadas permanece vacía hasta que el usuario apruebe reglas concretas.
- Las incompatibilidades vanilla y las incompatibilidades declaradas por los mods se siguen aplicando. Esta espera no permite combinar encantamientos que el propio juego o el mod de origen marque como incompatibles.
