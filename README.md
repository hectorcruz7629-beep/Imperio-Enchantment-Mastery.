# Imperio: Enchantment Mastery

Mod Forge para Minecraft 1.20.1 enfocado en progresión RPG de encantamientos, dominio individual de equipo, especializaciones y desbloqueos de jefes.

> Estado: scaffold inicial. La clase principal y los metadatos están creados; los sistemas de juego aún no están implementados.

## Objetivo técnico

- Un único mod propio, sin requerir Waifing ni KubeJS.
- Árboles de espada, armadura, arco y herramienta.
- Ramas normales, exclusivas y especiales.
- Progresión individual por objeto, con datos persistentes.
- Desbloqueos globales de mundo/servidor y decisiones individuales de jugador.
- Estación de encantamiento con menú y pantalla propios.
- Integraciones opcionales con otros mods.

## Entorno

- Minecraft: 1.20.1
- Forge: 47.4.0
- Java: 17
- Gradle: 8.8
- ForgeGradle: 6.x

## Compilar en Windows

1. Instala un JDK 17 de 64 bits.
2. Abre el proyecto en IntelliJ IDEA como proyecto Gradle.
3. Ejecuta `./gradlew.bat --no-daemon build`.

El archivo JAR se genera en build/libs/. Para ejecutar el cliente de desarrollo usa `./gradlew.bat runClient`; para servidor, `./gradlew.bat runServer`.

Los lanzadores incluidos descargan Gradle 8.8 en la caché local si no está disponible. La primera configuración descarga dependencias de Minecraft y Forge. GitHub Actions compila automáticamente en cada push y pull request.

## Estructura

- src/main/java: código Java del mod.
- src/main/resources: metadatos y recursos.
- docs: arquitectura y política de compatibilidad.
- .github/workflows: compilación automática.

## Compatibilidad

Los adaptadores están previstos, pero todavía no están implementados ni probados. Consulta docs/COMPATIBILITY.md.

## Licencia

All Rights Reserved. El hecho de que el repositorio sea público no concede permisos de redistribución o modificación.