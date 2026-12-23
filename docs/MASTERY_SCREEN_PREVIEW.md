# Imperio — Maestría: prototipo de interfaz

## Abrir la pantalla

En un cliente de desarrollo de Minecraft 1.20.1 con Forge 47.4.0, entra en un mundo y pulsa **K**. También se puede cerrar con **ESC** o con el botón **Cerrar**.

La pantalla se registra únicamente en el cliente. El código de entrada de teclado y la pantalla viven en el paquete `client`, por lo que no se cargan en un servidor dedicado.

## Objetivo visual

- Fondo de piedra oscura y cuadrícula de bloques de bajo contraste.
- Ninguna partícula decorativa se dibuja sobre la interfaz.
- Selector superior con siete categorías de equipo.
- Árbol central con nodos cuadrados, enlaces visibles y espacio suficiente para las etiquetas.
- Colores distintos para nodos completados, disponibles y bloqueados.
- Panel lateral para nombre, descripción, etapa y requisitos del nodo.
- Pie de pantalla con instrucciones y cierre.

## Categorías del prototipo

1. Armas cuerpo a cuerpo
2. Armaduras
3. Arcos
4. Ballestas
5. Tridente
6. Élitros
7. Herramientas

Cada categoría tiene títulos estructurales y rutas de muestra propias. Estos rótulos organizan la navegación; **no son encantamientos nuevos ni efectos de juego**.

## Alcance actual

Esta entrega implementa interacción visual: cambiar categoría, seleccionar nodos y consultar sus detalles. Los estados «completado», «disponible» y «bloqueado» son ilustrativos.

No se descuentan objetos, experiencia ni materiales; no se escribe progreso al ItemStack ni al jugador, y no se aplican efectos. El botón de desbloqueo real no se presenta como funcional porque el motor de desbloqueos de servidor todavía no existe.

## Próxima fase

Conectar la definición visual a los árboles de datapacks y al motor de progresión validado por servidor. Después se añadirán las rutas reales de encantamientos vanilla, los encantamientos personalizados y las evoluciones de maldición a bendición.
