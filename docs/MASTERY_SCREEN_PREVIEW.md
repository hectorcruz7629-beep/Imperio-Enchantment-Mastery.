# Imperio — Mesa de Maestría y árboles de datapack

## Abrir la interfaz

En Minecraft Java 1.20.1 con Forge 47.4.0, haz clic derecho sobre la **mesa de encantamientos vanilla**. Imperio cancela la pantalla vanilla y abre su menú sincronizado por el servidor. Se cierra con ESC o con el botón Cerrar.

La tecla K ya no es un punto de entrada. El menú valida que el jugador permanezca cerca de la mesa y que el bloque siga existiendo.

## Árboles y categorías

Los árboles del mod y de los datapacks se cargan desde:

`data/<namespace>/imperio/skill_trees/<tree_id>.json`

Cada archivo define:
- `id`: ID del árbol; debe coincidir con el namespace y nombre del archivo.
- `category`: etiqueta libre para agrupar/clasificar la rama. No es un enum Java; un datapack puede inventar categorías.
- `title` y `description`: claves de traducción para el nombre y la descripción de la rama.
- `nodes`: nodos, posiciones, iconos, descripciones, niveles/costes, requisitos y efectos.
- `connections`: enlaces dirigidos entre nodos.

El menú no contiene una lista fija de categorías: muestra los árboles que el servidor carga en los datapacks habilitados. Añadir un archivo de árbol nuevo añade una rama sin recompilar Imperio.

## Menú y sincronización

El servidor valida los árboles al recargar datapacks. Al abrir la mesa, genera una instantánea GZIP de los árboles válidos y la envía en los datos de apertura del menú. El tamaño comprimido se limita para respetar el máximo de datos que Forge permite en el paquete de apertura de GUI.

El menú del servidor comprueba la distancia y que el bloque siga siendo una mesa de encantamientos. La pantalla del cliente solo presenta los datos recibidos; el cliente no decide desbloqueos ni costes.

## Compatibilidad de encantamientos

Un nodo puede usar `unlock_enchantment` para referirse a cualquier encantamiento ya registrado en Forge, incluidos los de Minecraft y los de otros mods presentes. El cargador comprueba que el ID exista y que el nivel solicitado no exceda el máximo del registro.

Los datapacks también pueden describir habilidades mediante los tipos de efecto que Imperio admita. Un datapack puede combinar esos efectos existentes y configurar sus parámetros; no puede crear por sí solo código Java nuevo ni inventar un comportamiento que el mod no tenga implementado. Cuando se necesite una mecánica completamente nueva, se añade primero un manejador genérico o adaptador al mod y luego se configura desde el datapack.

**Importante para IMPERIO:** los encantamientos personalizados propuestos para tu modpack deben ir en tu datapack como nodos/efectos de habilidad. El mod base debe aportar los tipos de efecto y el motor genérico, no registrar como contenido obligatorio cada encantamiento específico de tu paquete.

## Alcance actual

Ya está implementado:
- Interacción con la mesa vanilla y sustitución de la pantalla vanilla.
- Menú Forge con posición del bloque y datos del servidor.
- Árboles cargados dinámicamente desde datapacks.
- Categorías libres, nodos, conexiones y panel de detalles.
- Siete ramas iniciales de muestra en el mod base.

Todavía falta:
- Guardar y sincronizar los nodos desbloqueados por jugador/objeto.
- Validar en servidor los requisitos y costes al desbloquear.
- Descontar materiales y aplicar encantamientos/efectos.
- Motor de efectos completo y compatibilidad de habilidades externas.

La pantalla actual no simula ni descuenta recursos; esos cambios solo se habilitarán cuando el motor de desbloqueos esté conectado.
