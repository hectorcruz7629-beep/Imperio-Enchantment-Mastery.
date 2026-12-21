# Arquitectura

Imperio será un único mod Forge con módulos internos. Las integraciones opcionales no serán dependencias obligatorias.

## Orden de desarrollo: vanilla primero

La primera versión completa se centrará exclusivamente en **Minecraft Java 1.20.1 vanilla**. El objetivo es que los 39 encantamientos vanilla funcionen con su comportamiento original antes de incorporar encantamientos externos.

1. **Catálogo vanilla:** descubrir los encantamientos `minecraft:` desde Forge Registry, sin duplicar las instancias nativas.
2. **Reglas nativas:** consultar nivel máximo, maldición, condición de tesoro, compatibilidad y aceptación por objeto.
3. **Aplicación nativa:** añadir o mejorar encantamientos en el ItemStack usando `EnchantmentHelper`; Minecraft conserva sus efectos originales.
4. **Progresión:** cada objeto tiene sus propios desbloqueos, mientras el jugador toma decisiones sobre ramas y especializaciones.
5. **Efectos propios de Imperio:** ejecutar habilidades que no son encantamientos vanilla (por ejemplo, robo de vida, evasión, contraataque o daño elemental) mediante un motor de efectos separado y validado.
6. **Interfaz:** mostrar nombre, descripción, nivel, coste, requisitos, incompatibilidades, categoría y efecto antes de confirmar una elección.
7. **Datos externos:** datapacks para árboles y reglas; resource packs para iconos, GUI y traducciones.

El comportamiento de un encantamiento vanilla no se reprogramará dentro de Imperio. Por ejemplo, Sharpness, Mending, Silk Touch, Riptide y Channeling seguirán ejecutándose mediante el código nativo de Minecraft una vez aplicados.

## Separación de responsabilidades

1. **Core:** inicialización, configuración, carga de datos y eventos comunes.
2. **Equipment classification:** tags y perfiles para clasificar equipo vanilla y moddeado.
3. **Item mastery:** XP, nivel, dominio, especialización y nodos guardados por ItemStack.
4. **Player progression:** decisiones individuales y desbloqueos personales.
5. **World progression:** desbloqueos compartidos por mundo/servidor, como jefes derrotados y reliquias.
6. **Skill trees:** definición de árboles, nodos, enlaces, costes, requisitos y efectos permitidos.
7. **Vanilla enchantment layer:** catálogo, restricciones, compatibilidad y aplicación de encantamientos nativos.
8. **Custom skill effects:** habilidades especiales de Imperio, separadas de los encantamientos de Minecraft.
9. **Workstation UI:** bloque/menú/pantalla propios.
10. **Networking:** validación en servidor; el cliente solo solicita acciones y presenta datos.
11. **Compatibility adapters:** integraciones aisladas para mods con mecánicas especiales.

## Extensión mediante configuración, datapacks y resource packs

### Configuración

Forge genera `config/imperio-common.toml`. Sirve para reglas globales: activar dominio de objetos, nivel máximo, multiplicador de experiencia, XP por actividad y habilitar árboles de datapacks o equipo registrado mediante tags.

### Datapacks

Los datapacks pueden ampliar tags de objetos y aportar árboles, nodos, costes, requisitos, enlaces, reglas de progresión y desbloqueos de jefes. El cargador valida los IDs de encantamientos contra el registro instalado y comprueba que el nivel pedido no supere el máximo permitido por ese encantamiento.

### Resource packs

Los resource packs proporcionan texturas de GUI, iconos de habilidad y traducciones. No pueden cambiar costes, desbloquear habilidades ni modificar el progreso del servidor.

## Fase posterior: encantamientos de otros mods

Una vez completada y probada la capa vanilla, el catálogo podrá descubrir entradas de otros namespaces. Los metadatos genéricos se leerán del registro; se añadirá un adaptador específico solo cuando el mod externo tenga reglas, eventos o efectos que no puedan resolverse con los hooks comunes.

## Reglas de seguridad y estabilidad

- El servidor es la autoridad para XP, costes, desbloqueos y cambios de objetos.
- Los datos por objeto viajan con el ItemStack y deben sobrevivir a guardar, soltar, intercambiar, reparar y reiniciar.
- La clasificación usa tags y perfiles de datos, nunca una lista cerrada únicamente con armas vanilla.
- Los efectos se ejecutan desde una lista permitida y validada; no se aceptan clases Java arbitrarias desde datapacks.
- Las integraciones se cargan solo cuando el mod externo está presente.
- No se deben cargar clases cliente desde código común ni acceder a clases opcionales de mods no instalados.
- Los requisitos de jefes ligados a estructuras validan el encuentro original y no solo la muerte de una entidad del mismo tipo.

## Próximos hitos

1. Completar y probar la aplicación de los 39 encantamientos vanilla.
2. Implementar el motor de desbloqueos, ramas normales, exclusivas y especiales.
3. Añadir las cuatro ramas principales y sus efectos propios.
4. Construir la estación de encantamientos y la interfaz explicativa.
5. Completar eventos de progresión para todas las familias de equipo vanilla (incluidos tridentes, ballestas, cañas, élitros y escudos).
6. Añadir seguimiento de jefes, materiales y ramas ocultas.
7. Abrir la capa de adaptadores para encantamientos y equipo de otros mods.
