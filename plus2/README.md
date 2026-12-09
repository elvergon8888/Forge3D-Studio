# Forge3D Studio v2.2 «Plus 2»

Esta carpeta se añade sobre la entrega Plus 1 sin modificar sus fuentes, scripts, base ni documentación.
Plus 2 conserva el bytecode original y los dos ganchos de Plus 1; solamente cambia `classes7.dex`.
Mantiene las 19 herramientas anteriores y añade 23, para un total de 42.

## Novedades: 23 herramientas

### Arquitectura gótica y medieval (13)

`arco_gotico`, `ventana_gotica`, `puerta_madera`, `boveda_cruceria`, `contrafuerte_volante`,
`pinaculo`, `almenas`, `gargola`, `escalera_caracol`, `torre`, `tejado`, `chimenea` y `muro_sillares`.

Las piezas devuelven ids por parte y aceptan posición, giro, pieza, color y textura. Incluyen arcos
ojivales y otras variantes, vidrieras con iluminación, bóvedas de crucería, techos de varias aguas,
almenas irregulares y muros bloque a bloque.

### Superficies y luz (6)

- `decal_crear`: grietas, musgo, hollín, humedad, óxido, goteras, liquen, manchas, runas o PNG con alfa.
- `agua_crear`: ondas animadas, color por profundidad, espuma y reflejos de cielo/pantalla.
- `rayos_luz`: haces geométricos aditivos orientados desde ventanas, puntos o el sol.
- `luz_emisiva`: brillo propio y luz puntual real junto al objeto.
- `efecto_quitar`.
- `hiedra`: tallos ramificados y hojas sobre la cara de un muro.

### Optimización (4)

`lod_configurar`, `lod_listar`, `lod_quitar` y `estadisticas_escena`.

### Mejoras a lo existente

- `vegetacion_dispersar`: roble, pino, abedul, sauce, cerezo, árbol seco, hierba alta, helecho y maleza;
  parámetros de calidad, colocación junto a objetos y distancia LOD.
- `material_pbr`: presets `pizarra`, `teja`, `sillares` y mapas de altura/desplazamiento, con derivación
  de normales desde la altura cuando no existe mapa normal.

## Reconstruir en Termux

Los scripts son una adaptación independiente de los de Plus 1; no dependen de `/home/claude` ni de
`/mnt/user-data`. Requieren OpenJDK 21, Python 3, dex2jar 2.4, `apksigner`, `aapt2`, Android API 35
y `kotlin-stdlib.jar`.

```bash
cd plus2
export ANDROID_JAR=/ruta/al/android.jar             # si no se detecta automáticamente
export KOTLIN_STDLIB_JAR=/ruta/al/kotlin-stdlib.jar # si no se detecta automáticamente
bash herramientas/build.sh
```

También se puede indicar otra base compatible con `BASE_APK=/ruta/base.apk`.

Resultados:

```text
dist/Forge3DStudio_v2_2_plus2_SIN_FIRMAR.apk
dist/Forge3DStudio_v2_2_plus2_debugfirmado.apk
dist/SHA256SUMS.txt
```

El proceso compila las 17 clases, normaliza y aplica una sola vez los ganchos, alinea antes de firmar
y genera firma v1+v2. `build/debug.keystore` no se sube a Git. En la compilación validada se reutilizó
el certificado de la entrega Plus 1, para mantener compatibilidad entre ambas entregas generadas en
Termux. En un clon nuevo, si no se proporciona un keystore, se crea uno de depuración.

## Base suministrada

El paquete original no incluía el APK v2.0.0 limpio que mencionaba su script, sino el APK Plus2 sin
firmar. Ese APK se conserva en `base/` y se utiliza como referencia. El ensamblado es idempotente:
elimina y reaplica los ganchos sin duplicarlos. El código Java se recompila por completo.

## Limitaciones

- Sin edición/desplegado UV: se usa mapeo triplanar y decals proyectados.
- El agua usa IBL y SSR; no tiene espejo planar y solo refleja lo visible en pantalla.
- Los rayos son haces geométricos, no volumetría física. No hay GI por trazado de rayos.
- LOD oculta por distancia; no genera automáticamente mallas LOD ni occlusion culling.
- Decals/rayos se alinean a ejes o a punto+normal; la hiedra trabaja en caras ±x/±z alineadas.
- Materiales y efectos Plus no se guardan en `.f3d`; las propiedades normales del objeto sí.
- La prueba visual en dispositivo sigue pendiente. En un A51 se recomiendan texturas 512, menos de
  350.000 triángulos y solo 1–2 luces con sombras.

Consulte `docs/VALIDACION.md` para hashes y pruebas de esta reconstrucción. La entrega Plus 1 y su
etiqueta `v2.1-plus` permanecen disponibles por separado.
