# Validación de la reconstrucción

Fecha: 2026-12-09. Compilación realizada localmente en Termux para el Samsung SM-A516U
(Android 10, API 29), usando OpenJDK 21.0.13.1, Python 3.14.10, dex2jar 2.4, `apksigner`
y `aapt2`.

## Resultado

`bash herramientas/build.sh` terminó con código 0 y con el mensaje `TODAS LAS VALIDACIONES HAN PASADO`.

| Comprobación | Resultado |
|---|---|
| Nueve fuentes Java con `javac --release 8` | Correcto |
| `classes7.dex` frente a la referencia | Idéntico byte por byte |
| SHA-256 de `classes7.dex` | `daa5da31f0cc7841100e39582d098e46681207cf152ce22e1903b52e7c48735c` |
| Smali de `classes4.dex` y `classes6.dex`, referencia frente a APK final | Sin diferencias |
| `ToolsPlus.register()` / `EnvFx.afterRig(...)` | Un gancho de cada tipo |
| Entradas ZIP y CRC | Correctos, sin duplicados |
| Siete DEX | Cabeceras válidas |
| Alineación stored / `.so` | 4 bytes / 16 KiB, correcta |
| Paquete y versión | `com.forge3d.studio`, `versionCode=2`, `versionName=2.0.0` |
| Firma del APK final | v1=true y v2=true, un firmante RSA 2048 |
| Certificado de depuración SHA-256 | `e438f298f7c2281fcf92611f36cd0e534fb7b3bdf60efc8c567df5e9a354932b` |

`apksigner` informa también de que v3/v4 no están habilitados, como se configuró. El aviso sobre
`META-INF/com/android/build/gradle/app-metadata.properties` corresponde a la cobertura JAR de esa
entrada de metadatos; no impide la verificación y el esquema v2 protege el APK completo.

## Artefactos

| Archivo | Bytes | SHA-256 |
|---|---:|---|
| `Forge3DStudio_v2_1_plus_SIN_FIRMAR.apk` | 34,706,305 | `abc3d3bceccf3dffe16d31c685928a35ba97443469508c863a4c6539ba0a6932` |
| `Forge3DStudio_v2_1_plus_debugfirmado.apk` | 34,716,223 | `021e303a8e7c861a73a8c61c656365f17839e8f09b6ac09480153c71d9a2ee7a` |

Las copias colocadas en `Download/Forge3D Studio` se verificaron durante la copia con los mismos
SHA-256.

## Alcance

No se desinstaló ni se instaló ninguna aplicación y no se modificaron datos de usuario. Estas
pruebas validan la compilación y la estructura del paquete, pero no sustituyen una prueba visual e
interactiva del renderizado Filament en el teléfono. La clave de depuración generada no es la clave
privada de una instalación anterior; para actualizar conservando datos debe firmarse el APK sin
firmar con la clave original correspondiente.
