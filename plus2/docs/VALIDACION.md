# Validación de Forge3D Studio v2.2 Plus 2

Fecha: 2026-12-09. Reconstrucción local en Termux con OpenJDK 21.0.13.1, Python 3.14.10,
dex2jar 2.4, `apksigner` y `aapt2`.

`bash herramientas/build.sh` terminó con código 0 y con `TODAS LAS VALIDACIONES HAN PASADO`.

| Comprobación | Resultado |
|---|---|
| 17 fuentes Java con `javac --release 8` | Correcto |
| `classes7.dex` frente a la referencia Plus2 | Idéntico byte por byte |
| SHA-256 de `classes7.dex` | `24bcb3650d763d71d24ac6cb51c26282e4beeaf155578caa0601e0bc94daf7aa` |
| Smali de classes4/classes6, base frente a APK final | Sin diferencias |
| Ganchos `ToolsPlus.register()` / `EnvFx.afterRig(...)` | Uno de cada tipo |
| Entradas distintas de classes4/classes6 | Idénticas al APK base |
| ZIP, CRC y duplicados | Correctos, sin duplicados |
| Siete DEX y alineación stored/`.so` | Válidos; 4 bytes/16 KiB |
| Paquete y versión | `com.forge3d.studio`, `versionCode=2`, `versionName=2.0.0` |
| Firma | v1=true y v2=true, un firmante RSA 2048 |
| Certificado SHA-256 | `e438f298f7c2281fcf92611f36cd0e534fb7b3bdf60efc8c567df5e9a354932b` |

El certificado es el mismo de la entrega v2.1 Plus reconstruida anteriormente en Termux. El APK
suministrado originalmente como «debugfirmado» solo tenía v1 y no superaba la exigencia v2 para
target SDK 35; la entrega reconstruida sí supera esa verificación.

## Artefactos

| Archivo | Bytes | SHA-256 |
|---|---:|---|
| `Forge3DStudio_v2_2_plus2_SIN_FIRMAR.apk` | 34,766,147 | `cd852a1215d94049a9ce865d93c157191342ce1067bb0b039ce4b9ca190068f0` |
| `Forge3DStudio_v2_2_plus2_debugfirmado.apk` | 34,777,663 | `6624424bb2c130f1637dcedcd1722d89979f2baf8d11624d835bfb3f56c1a954` |

Las copias colocadas en `Download/Forge3D Studio` fueron verificadas durante la copia con estos
mismos hashes.

## Alcance

No se instaló ni desinstaló ninguna aplicación. Las pruebas anteriores validan la reproducción de
las fuentes y la estructura del paquete, pero no sustituyen una prueba visual e interactiva del
renderizado Filament en el teléfono. Las validaciones JVM y de shaders descritas por el paquete de
origen no se repitieron como una suite independiente en esta reconstrucción.
