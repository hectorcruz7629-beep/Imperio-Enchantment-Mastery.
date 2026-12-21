# Arquitectura

Imperio será un único mod Forge con módulos internos. Las integraciones opcionales no serán dependencias obligatorias.

## Separación de responsabilidades

1. **Core:** inicialización, configuración, carga de datos y eventos comunes.
2. **Equipment classification:** tags y perfiles para clasificar equipo vanilla y moddeado.
3. **Item mastery:** XP, nivel, dominio, especialización y nodos guardados por ItemStack.
4. **Player progression:** decisiones individuales y desbloqueos personales.
5. **World progression:** desbloqueos compartidos por mundo/servidor, como jefes derrotados y reliquias.
6. **Skill trees:** definición de árboles, nodos, enlaces, costes, requisitos y efectos permitidos.
7. **Enchantments:** catálogo de encantamientos registrados y reglas de aplicación por categoría.
8. **Workstation UI:** bloque/menú/pantalla propios.
9. **Networking:** validación en servidor; el cliente solo solicita acciones y presenta datos.
10. **Compatibility adapters:** integraciones aisladas para mods con mecánicas especiales.

## Tres niveles de extensión

### Configuración

Forge genera `config/imperio-common.toml`. Sirve para reglas globales: activar dominio de objetos, nivel máximo, multiplicador de experiencia y habilitar árboles de datapacks o equipo registrado mediante tags.

### Datapacks

Los datapacks pueden ampliar tags de objetos y, cuando el cargador de contenido esté implementado, aportar árboles, nodos, costes, requisitos, enlaces, reglas de encantamiento y desbloqueos de jefes. Los datos se validarán al recargar; errores deben indicar el archivo y el campo incorrecto.

### Resource packs

Los resource packs proporcionan texturas de GUI, iconos de habilidad y traducciones. No pueden cambiar costes, desbloquear habilidades ni modificar progreso del servidor.

## Reglas de seguridad y estabilidad

- El servidor es la autoridad para XP, costes, desbloqueos y cambios de objetos.
- Los datos por objeto viajan con el ItemStack y deben sobrevivir a guardar, soltar, intercambiar, reparar y reiniciar.
- La clasificación usa tags y perfiles de datos, nunca una lista cerrada únicamente con armas vanilla.
- Los efectos se ejecutan desde una lista permitida y validada; no se aceptan clases Java arbitrarias desde datapacks.
- Las integraciones se cargan solo cuando el mod externo está presente.
- No se deben cargar clases cliente desde código común ni acceder a clases opcionales de mods no instalados.
- Los requisitos de jefes ligados a estructuras validan el encuentro original y no solo la muerte de una entidad del mismo tipo.

## Próximos hitos

1. Reglas reales de tags y perfiles de equipo.
2. Serialización persistente de dominio por ItemStack y pruebas de copia.
3. Árbol mínimo funcional de espada cargado desde datapack.
4. Mesa, menú y GUI con iconos reemplazables.
5. Adaptadores para Apotheosis, Epic Fight y armas de otros mods.
6. Desbloqueos de jefes y ramas ocultas.
