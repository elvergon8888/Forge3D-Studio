# Forge3D Studio v2.1 «Plus»

Parche sobre Forge3D Studio v2.0.0: el bytecode original se conserva y se añaden las clases
`com.forge3d.studio.plus.*` en `classes7.dex`, con dos ganchos mínimos:

| Gancho | Ubicación | Función |
|---|---|---|
| `McpTools.<clinit>` | Después de registrar `ToolsIO` | `ToolsPlus.register()` registra las 19 herramientas nuevas |
| `FilamentHost.updateRig` | Antes de su único `return-void` | `EnvFx.afterRig(...)` aplica cielo, luces, postproceso y materiales |

Si no se llaman las herramientas nuevas, el visor mantiene el comportamiento anterior.

## Herramientas nuevas (19)

- **Ambiente:** `ambiente_cielo`, `ambiente_post`, `ambiente_estado`, `luz_crear`, `luz_editar`, `luz_eliminar`, `luz_listar`.
- **Materiales:** `material_pbr`, `material_pbr_quitar`, `material_pbr_listar`.
- **Terreno y vegetación:** `terreno_crear`, `terreno_esculpir`, `terreno_erosionar`, `terreno_altura`, `apoyar_en_terreno`, `vegetacion_dispersar`.
- **Cámara:** `camara_vista`, `camara_recorrido`.
- **Guía:** `plus_ayuda`.

Incluye cielo atmosférico procedural, IBL y sol con sombras; hasta 32 luces dinámicas; niebla,
bloom, profundidad de campo, viñeta, reflejos, SSAO/GTAO, etalonaje y antialiasing; materiales PBR
triplanares con 13 texturas procedurales o mapas propios; terreno fractal con erosión y edición;
vegetación instanciada/fusionada; vistas persistentes y recorridos de cámara con salida PNG.

## Contenido del repositorio

- `fuentes/`: las nueve clases Java del paquete `com.forge3d.studio.plus`.
- `herramientas/build.sh`: compilación completa con JDK 21, `--release 8` y dex2jar 2.4.
- `herramientas/assemble.py`: ganchos smali idempotentes, empaquetado, alineación y firma v1+v2.
- `herramientas/verify_apk.py`: CRC, DEX, ganchos, badging, alineación y firma.
- `base/`: APK sin firmar suministrado con las fuentes, usado como referencia de compilación.
- `docs/VALIDACION.md`: resultado de la reconstrucción en Termux.

La entrega original no incluía el APK v2.0.0 limpio que mencionaba su script, sino el APK v2.1 Plus
sin firmar. Por ello los scripts actuales usan ese APK como base y eliminan/reaplican de forma
idempotente los dos ganchos, sin duplicarlos. El código Java se recompila por completo.

## Reconstruir en Termux

Requisitos: OpenJDK 21, Python 3, dex2jar 2.4, `apksigner`, `aapt2`, Android `android.jar` de API 35
y `kotlin-stdlib.jar`. En Termux, los paquetes principales se instalan con:

```bash
pkg install openjdk-21 python dex2jar apksigner aapt2 git
export ANDROID_JAR=/ruta/al/android.jar
export KOTLIN_STDLIB_JAR=/ruta/al/kotlin-stdlib.jar
bash herramientas/build.sh
```

`ANDROID_JAR` y `KOTLIN_STDLIB_JAR` se detectan automáticamente en ubicaciones habituales de
Android SDK/Gradle. También se puede usar otra base compatible:

```bash
BASE_APK=/ruta/al/base.apk bash herramientas/build.sh
```

Resultados:

```text
dist/Forge3DStudio_v2_1_plus_SIN_FIRMAR.apk
dist/Forge3DStudio_v2_1_plus_debugfirmado.apk
dist/SHA256SUMS.txt
```

El proceso crea `build/debug.keystore` solo si no existe, lo conserva entre compilaciones y no lo
sube a Git. Para cambiar de clave, borre ese archivo antes de compilar o edite los parámetros de
`herramientas/assemble.py`. Para una actualización que conserve los datos de otra instalación,
firme el APK `SIN_FIRMAR` con la misma clave de esa instalación.

## Alineación y firma

El APK se alinea **antes** de firmar: entradas sin compresión a 4 bytes y bibliotecas `.so` a 16 KiB.
Después se firma con los esquemas v1 (JAR) y v2 (APK Signature Scheme v2). Esto corrige la entrega
original «debugfirmado», que solo tenía firma v1 y no superaba la verificación exigida para target
SDK 35. La clave generada es de depuración y no pretende coincidir con una clave release anterior.

## Limitaciones conocidas

- La lógica y la estructura se pueden validar en JVM/Termux, pero la entrega de fuentes original no
  incluía una prueba visual en dispositivo. La revisión visual en el Samsung A51 sigue siendo
  recomendable.
- No hay GI por trazado de rayos ni *god rays* volumétricos reales: la luz global usa IBL procedural
  y SSAO/GTAO; la niebla es de altura/distancia con dispersión opcional hacia el sol.
- Los materiales PBR sustituyen el material del objeto (opaco, doble cara); no combinan alfa/emisivo
  del material original. Las texturas PBR y los efectos no se guardan en `.f3d`; las vistas sí se
  conservan en `vistas_camara.json`.
- En un A51 se recomiendan texturas de 512, terreno de resolución ≤257, solo 1–2 luces con sombras
  y sombras PCF.

## Carpetas de entregas posteriores

- `plus2/` — Forge3D Studio v2.2 «Plus 2»: 23 herramientas nuevas (arquitectura gótica, decals,
  agua, rayos de luz, LOD y vegetación ampliada). 42 herramientas en total.
- `plus3/` — Forge3D Studio v2.3 «Plus 3»: 9 herramientas nuevas (personajes humanos y escenario
  de cantera). 51 herramientas en total.

Cada carpeta es autocontenida: fuentes, scripts de build adaptados a Termux, APK base de referencia
y `docs/VALIDACION.md`.

## Historial

La versión GLES2 anterior del repositorio permanece en el historial Git anterior a la migración a
esta entrega Filament/Plus.
