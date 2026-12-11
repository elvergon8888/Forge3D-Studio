# Validación de Forge3D Studio v2.3 Plus 3

Fecha: 2026-12-11. Reconstrucción local en Termux con OpenJDK 21.0.13.1, Python 3.14.10,
dex2jar 2.4, `apksigner` y `aapt2`.

`bash herramientas/build.sh` terminó con código 0 y con `TODAS LAS VALIDACIONES HAN PASADO`.

| Comprobación | Resultado |
|---|---|
| 24 fuentes Java con `javac --release 8` | Correcto |
| `classes7.dex` frente a la referencia Plus3 | Idéntico byte por byte |
| SHA-256 de `classes7.dex` | `37fd7a3a1b0ed57ad2b1fbf8d44165961715e8eda38be8c9746d523ec7f91c14` |
| Smali de classes4/classes6, base frente a APK final | Sin diferencias |
| Ganchos `ToolsPlus.register()` / `EnvFx.afterRig(...)` | Uno de cada tipo |
| Entradas distintas de classes4/classes6 | Idénticas al APK base |
| ZIP, CRC y duplicados | Correctos, sin duplicados |
| Siete DEX y alineación stored/`.so` | Válidos; 4 bytes / 16 KiB |
| Paquete y versión | `com.forge3d.studio`, `versionCode=2`, `versionName=2.0.0` |
| Firma | v1=true y v2=true, un firmante RSA 2048 |
| Certificado SHA-256 | `e438f298f7c2281fcf92611f36cd0e534fb7b3bdf60efc8c567df5e9a354932b` |

El certificado es el mismo de las entregas v2.1 Plus y v2.2 Plus 2 reconstruidas anteriormente en
Termux. El APK entregado originalmente como «debugfirmado» solo tenía firma v1; la entrega
reconstruida tiene v1+v2 y supera la verificación exigida para target SDK 35.

## Artefactos

| Archivo | Bytes | SHA-256 |
|---|---:|---|
| `Forge3DStudio_v2_3_plus3_SIN_FIRMAR.apk` | 34,801,522 | `5ac44c1ac16c1c882a7a7acd948a887a84248643c7470e6339224a1b7bff731b` |
| `Forge3DStudio_v2_3_plus3_debugfirmado.apk` | 34,810,431 | `e240f0a5e1de79b258a02cd995240841a391d8e204d13fa006ee83bde24a24b5` |

Nota: el APK sin firmar reconstruido difiere byte a byte del suministrado (el empaquetado ZIP se
rehace en el ensamblado), pero `classes7.dex` es idéntico al de la referencia y el contenido
verificado es el mismo. Las copias colocadas en `Download/Forge3D Studio` son las reconstruidas y
verificadas, no las originales de la entrega.

## Alcance

No se instaló ni desinstaló ninguna aplicación. Las pruebas anteriores validan la reproducción de
las fuentes y la estructura del paquete, pero no sustituyen una prueba visual e interactiva del
renderizado Filament en el teléfono. Las validaciones JVM y de shaders descritas por el paquete de
origen no se repitieron como una suite independiente en esta reconstrucción.
