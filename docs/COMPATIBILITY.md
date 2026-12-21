# Política de compatibilidad

El objetivo es funcionar en Forge 1.20.1 sin exigir que los mods opcionales estén instalados.

## Estrategia

- Enumerar objetos y encantamientos mediante los registros de Forge.
- Usar etiquetas, atributos y reglas configurables para clasificar espadas, arcos, armaduras y herramientas.
- No reemplazar ni sobrescribir las clases/efectos de otros mods.
- Comprobar ModList antes de cargar cualquier adaptador opcional.
- Mantener las integraciones específicas en paquetes separados.
- Probar cliente y servidor dedicado; no cargar clases cliente desde código común.

## Integraciones candidatas

| Mod | Estrategia inicial | Estado |
|---|---|---|
| Apotheosis | Adaptador para encantamientos, atributos y mesa; verificar API de la versión exacta | Pendiente |
| Epic Fight | Adaptador de eventos/categorías de combate; evitar duplicar su lógica | Pendiente |
| Simply Swords | Clasificación por registro/etiquetas y pruebas de armas especiales | Pendiente |
| Weapons of Miracles | Pruebas específicas para habilidades y armas personalizadas | Pendiente |
| Curios | Integración opcional para objetos equipados en ranuras Curios | Pendiente |
| Cataclysm | Seguimiento de entidades/jefes y validación de encuentros | Pendiente |
| Mowzie's Mobs | Seguimiento de jefes y recompensas temáticas | Pendiente |
| Bosses of Mass Destruction | Seguimiento de jefes y recompensas temáticas | Pendiente |
| Born in Chaos | Identificación de jefes y drops; validar versión | Pendiente |
| Bosses'Rise | Identificación de jefes y drops; validar versión | Pendiente |
| Legendary Monsters | Identificación de jefes y drops; validar versión | Pendiente |

Pendiente significa que la integración aún no está implementada ni probada. La detección de un registro no garantiza compatibilidad completa con el comportamiento de un mod.
