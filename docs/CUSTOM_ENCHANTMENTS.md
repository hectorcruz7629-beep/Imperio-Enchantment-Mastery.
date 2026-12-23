# Catálogo de encantamientos personalizados IMPERIO

## Primera entrega de contenido

El catálogo de diseño contiene **210 propuestas registradas**, distribuidas en siete familias con 30 entradas cada una:

- Armas cuerpo a cuerpo
- Armaduras
- Arcos
- Ballestas
- Tridente
- Élitros
- Herramientas

Cada propuesta conserva el nivel máximo, el nombre, la descripción y un identificador de mecánica. Las entradas marcadas con † por el autor se han guardado con `tradeoff: true`; no se convierten automáticamente en maldiciones vanilla.

Cinco nombres especiales están reservados sin registrar: Rastreador Eco del Vacío, Ascensión a Cero, Marca de Verdugo, Castigo y Vibración de Átropos. Falta decidir sus familias, niveles máximos y descripciones/efectos completos; no se inventaron esos datos.

## Registro nativo

Las 210 entradas de las siete familias se registran como encantamientos Forge bajo el namespace `imperio_enchantment_mastery:`. Usan categorías personalizadas basadas en los tags públicos de objetos de Imperio, por lo que otros mods pueden añadir sus armas, armaduras y herramientas mediante datapacks.

Los encantamientos personalizados son **solo de progresión Imperio** en esta etapa: no aparecen como opciones de la mesa vanilla ni de intercambios de aldeanos. La futura estación de Imperio será la autoridad para desbloquearlos y aplicarlos.

## Efectos implementados en esta primera tanda

Los manejadores actuales cubren una selección inicial de efectos que pueden resolverse con eventos generales de Minecraft 1.20.1:

- Robo de vida y curación por impactos.
- Bonificaciones de daño por poca vida, objetivos resistentes, enemigos aislados o grupos.
- Daño adicional contra no muertos, objetivos marcados, enemigos en oscuridad y golpes por la espalda.
- Bonificaciones básicas contra jefes y objetivos con la vida completa o reducida.
- Costes de vida para algunas variantes ofensivas de alto riesgo.
- Veneno, ralentización y fuego aplicados al objetivo.
- Reducción de daño por protección, magia, explosiones, quietud, grupos y jefes.
- Salvación de un golpe letal con enfriamiento.
- Experiencia adicional y recuperación de hambre al matar.

**No todos los 210 efectos están ejecutados todavía.** Los encantamientos que requieren estamina, esquiva, vuelo avanzado, proyectiles especiales, estructuras, recolección en área, minería de vetas o APIs de mods permanecen registrados y descritos, pero necesitan su subsistema específico. No se sustituirán por efectos de apariencia parecida.

## Integración y extensión

- Los objetos compatibles se definen mediante tags de Minecraft.
- Resource packs pueden traducir o cambiar la presentación de los encantamientos.
- Datapacks pueden ampliar los tags de objetos compatibles.
- El catálogo de referencia está en `data/imperio_enchantment_mastery/imperio/enchantment_catalog.json`.
- Los efectos se implementan en código seguro y validado; el JSON no puede invocar clases Java arbitrarias.

## Comprobaciones

El validador de contenido verifica:
- IDs únicos y nombres/descripciones.
- Los siete grupos y su recuento esperado.
- Niveles máximos válidos.
- La presencia de traducciones en español e inglés.
- Los cinco nombres reservados sin definición.

La compilación de GitHub Actions comprueba el registro Forge y los manejadores de eventos. La prueba en un modpack real es una fase independiente.
