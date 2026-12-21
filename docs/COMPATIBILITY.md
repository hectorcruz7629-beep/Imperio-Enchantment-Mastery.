# Política de compatibilidad

Objetivo: permitir que Imperio funcione en un modpack Forge 1.20.1 con muchos mods sin depender obligatoriamente de ellos ni reemplazar sus mecánicas.

## Niveles de compatibilidad

### Nivel 1 — Clasificación genérica por tags

**Implementado en el código:** tags de equipo para espada, arma pesada, arco, ballesta, cuatro piezas de armadura y herramientas. Un datapack puede añadir el ID exacto del objeto a la categoría adecuada sin editar Java.

Los eventos comunes actuales dan XP a armas cuerpo a cuerpo, arcos/ballestas al disparar, herramientas al romper bloques y armaduras al recibir daño. Cada ItemStack guarda su propio nivel, XP e identidad UUID.

**Límite:** los objetos apilables (count mayor que 1) no reciben XP individual por ahora. La primera versión está orientada a equipo no apilable.

### Nivel 2 — Perfil de objeto (datapack)

Pendiente. Para armas no estándar, un perfil podrá declarar categoría, árbol, reglas de XP, restricciones de aplicación y grupo de compatibilidad. Los tags cubren la clasificación sencilla; los perfiles cubrirán casos más específicos.

### Nivel 3 — Adaptador específico (Java opcional)

Pendiente. Se necesita cuando otro mod controla su propio sistema de combate: combos, posturas, animaciones, daño, habilidades activas, ranuras especiales o eventos personalizados. El adaptador se separa del núcleo y solo se carga cuando la dependencia está presente.

## Reglas

- Nunca asumir que todos los objetos llamados “sword” usan el mismo sistema de ataque.
- No sobrescribir atributos, NBT o datos de otros mods sin una estrategia explícita.
- No aplicar un efecto de encantamiento externo si no conocemos sus hooks y reglas.
- Mantener el estado de dominio en los datos de Imperio, sin apropiarse del NBT de otro mod.
- Probar cada integración en cliente y servidor dedicado, con y sin el mod externo.
- Mantener las integraciones opcionales separadas para evitar referencias a clases ausentes.
- Si un objeto apilable requiere dominio independiente, necesitará una política de separación de instancias antes de habilitar XP.

## Integraciones candidatas

| Mod / familia | Estrategia | Estado |
|---|---|---|
| Apotheosis | Adaptador de reglas de encantamiento, atributos y mesa; verificar API de la versión instalada | Pendiente |
| Epic Fight | Adaptador para combate no vanilla; evitar duplicar sus ataques y animaciones | Pendiente |
| Simply Swords | Tags para equipo genérico; adaptador solo si una habilidad lo requiere | Pendiente |
| Weapons of Miracles | Probar habilidades y atributos propios; posible adaptador | Pendiente |
| Fantasy Weapons / Samurai Dynasty | Tags para equipo genérico; validar categorías inusuales | Pendiente |
| Simply Bows | Tags para arcos; probar el evento de liberación y proyectiles especiales | Pendiente |
| Curios / Relics / Artifacts | Adaptador si se progresa equipo en ranuras especiales | Pendiente |
| Cataclysm | Seguimiento de jefes, encuentro y recompensas | Pendiente |
| Mowzie's Mobs | Seguimiento de jefes y drops | Pendiente |
| Bosses of Mass Destruction | Seguimiento de jefes y drops | Pendiente |
| Born in Chaos / Bosses'Rise / Legendary Monsters | Validar entidades, drops y condiciones de encuentro | Pendiente |

**Importante:** “Pendiente” significa no implementado ni probado. Detectar el ID de un arma no garantiza compatibilidad con mecánicas especiales de su mod de origen.
