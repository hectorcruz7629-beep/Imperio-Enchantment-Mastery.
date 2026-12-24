# Paso Fantasma — comportamiento

## Mecánica

Paso Fantasma (botas) ya no reduce parcialmente cada golpe. En una tirada exitosa **anula por completo el daño de ese golpe** mediante la cancelación del evento de daño en el servidor.

La probabilidad aumenta con el daño real que inflige el jugador mientras lleva Paso Fantasma:

- Rango I: 5% base, máximo 25%.
- Rango II: 10% base, máximo 40%.
- Rango III: 15% base, máximo 55%.
- Cada punto de daño infligido añade 0.5 puntos porcentuales.
- El ímpetu se limita a 80 puntos y pierde 2 puntos por segundo sin infligir daño.
- Cada intento, haya acertado o no, activa un enfriamiento de 30 ticks (1.5 segundos).

Una evasión exitosa consume el 65% del ímpetu acumulado y habilita durante 60 ticks la sinergia con Paso del Duelista / Contraataque Espectral. Los daños que ignoran la invulnerabilidad no pueden ser evadidos. La probabilidad nunca llega al 100%.

## Ejemplos de probabilidad

| Ímpetu | Rango I | Rango II | Rango III |
|---:|---:|---:|---:|
| 0 | 5% | 10% | 15% |
| 20 | 15% | 20% | 25% |
| 40 | 25% | 30% | 35% |
| 60 | 25% | 40% | 45% |
| 80 | 25% | 40% | 55% |

El ímpetu representa daño efectivo infligido y se conserva en los datos persistentes del jugador. No depende del daño recibido.

## Diferencia con Recarga Táctica

Recarga Táctica sigue siendo una esquiva activa/desplazamiento lateral disparada por el control configurado (Alt izquierdo). Es independiente de Paso Fantasma y no se transforma en una probabilidad pasiva.

## Lista de pruebas en Minecraft

1. Confirmar que sin Paso Fantasma los golpes no se anulan por esta mecánica.
2. Probar los rangos I, II y III con el ímpetu en cero y verificar sus probabilidades base.
3. Infligir daño a varios enemigos y comprobar que la probabilidad aumenta.
4. Dejar de combatir y comprobar que el ímpetu decae gradualmente.
5. Confirmar que una tirada exitosa cancela todo el golpe, no solo una fracción.
6. Confirmar que cada intento respeta el enfriamiento de 30 ticks.
7. Confirmar que una evasión activa la bonificación de Paso del Duelista / Contraataque Espectral.
8. Probar daños que ignoran la invulnerabilidad y comprobar que no se evaden.
9. Repetir en servidor multijugador y comprobar que el resultado se valida en el servidor.

La compilación de CI verifica que el código se construya; estos casos deben comprobarse dentro de Minecraft antes de considerar el efecto terminado.
