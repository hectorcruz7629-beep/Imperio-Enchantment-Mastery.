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

### Fase 3 — Adaptadores para encantamientos de otros mods

Una vez finalizada la fase vanilla, el catálogo podrá descubrir encantamientos de cualquier namespace. Un encantamiento externo con registro normal y reglas compatibles podrá usar la ruta genérica. Si el mod implementa un efecto propio, restricciones especiales o eventos particulares, se añadirá un adaptador opcional.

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
