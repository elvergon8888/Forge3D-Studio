# Forge3D Studio v2.3 «Plus 3»

Esta carpeta se añade sobre las entregas Plus 1 y Plus 2 sin modificar sus fuentes, scripts, base ni
documentación. Plus 3 conserva el bytecode original y los dos ganchos de Plus 1; solamente cambia
`classes7.dex`. Mantiene las 42 herramientas de Plus 1 y 2 y añade **9 herramientas** (51 en total):
7 de personajes humanos y 2 de escenario.

## Novedades: 9 herramientas

### Personajes humanos (7)

`personaje_crear`, `personaje_editar`, `personaje_plantilla`, `personaje_listar`,
`personaje_especificacion`, `personaje_eliminar`, `camara_personaje`.

Un personaje es un conjunto de objetos editables (piel, ojos, iris, pupilas, labios, cejas, pelo,
top/vestido, falda, pantalón, ropa_interior, calzado, lazos, gafas, lentes, joyas, uñas) generados
por código:

- **Cuerpo**: campo de distancias con mezcla suave (superficie continua y orgánica) extraído a
  malla con normales exactas. Morfología libre mediante multiplicadores: `busto`,
  `busto_proyeccion`, `busto_separacion`, `busto_altura`, `busto_caida` (hasta 2 = alargado/colgante),
  `cintura`, `caderas`, `gluteos`, `muslos`, `pantorrillas`, `vientre`, `hombros`, `brazos`,
  `cuello`, `torso`, `piernas`, `cabeza`, `espalda` y `altura`. El cuerpo base es un maniquí liso,
  sin detalle anatómico, siempre cubierto por la ropa.
- **Rostro**: ojos (esclera, iris, pupila), cejas, labios, nariz, orejas; gafas redondas/cuadradas/
  ojo de gato; pendientes de aro; collares dorados proyectados sobre la piel (con colgante opcional);
  pulseras; uñas pintadas.
- **Pelo**: cientos de mechones en cinta que caen por gravedad y chocan con el cuerpo (hombros,
  busto), con raya y casquete. Estilos: `largo_suelto`, `bob`, `corto`, `coleta`.
- **Ropa** (superficies ajustadas a la forma, sin costuras): top (escote V/redondo/cuello alto/
  hombros fuera, mangas largas/3-4/cortas/sin), falda (lápiz o evasé, dobladillo), vestido, pantalón
  y sujetador de encaje.
- **Calzado**: tacón peep-toe con tiras, talón, tobillera y lazo; sandalia; cerrado; bota.
- **Pose**: T, A, reposo, manos en la cadera, caminar, sentada, o ángulos por brazo/pierna/cabeza y
  mano caída/abierta/puño.
- **Texturas PBR nuevas** (`material_pbr`): `piel_clara|media|morena|oscura` (poros y pecas),
  `floral_azul` (hojas turquesa y puntos blancos sobre azul marino), `punto_acanalado`.
- **Plantillas**: `referencia_cantera` (pelirroja con gafas, blusa floral con escote en V y mangas
  3/4, falda de punto acanalado, tacones blancos con lazo, collares y pendientes dorados, uñas
  rojas, T-pose), `mujer_media`, `atleta`, `silueta_extrema`.

### Escenario (2)

`escenario_cantera` (cielo nublado, terreno de cantera con mesetas y paredes de roca con hierba en
lo llano, plataforma de adoquines con musgo, lago con reflejos, árboles/arbustos/rocas, GTAO +
niebla + bloom + viñeta) y `suelo_adoquines`.

### Receta para replicar la imagen de referencia

1. `escenario_cantera {}`
2. `personaje_plantilla {plantilla:'referencia_cantera', crear:true, posicion:[0,0,0], calidad:'alta'}`
3. `camara_personaje {id, vista:'frente'}` (y `espalda_elevada` para la segunda vista) →
   `camara_recorrido` o captura.
4. Ajustar con `personaje_editar {id, cuerpo:{busto, busto_caida, caderas, gluteos, cintura...}}`
   hasta igualar proporciones.

### Rendimiento y límites (sin adornos)

- Calidad `baja` ≈ 40k triángulos, `media` ≈ 80k, `alta` ≈ 200k por personaje. En un A51 usa
  `media` y regenera en `alta` solo para capturas; crear/editar tarda unos segundos (cálculo en CPU).
- Con `baja` los dedos son más finos que el vóxel y no se resuelven bien; usa `media` o `alta`.
- No hay esqueleto animable (solo poses por ángulos, regeneran la malla), ni simulación de tela/pelo;
  la ropa inferior (falda, pantalón) está pensada para pose de pie.
- El realismo fotográfico no se alcanza: es un renderizador en tiempo real móvil (Filament) sobre
  mallas procedurales; el rostro es estilizado. El mapeo PBR es triplanar en coordenadas del mundo.
- La entrega original no incluía una prueba en dispositivo: se comprobó que compila contra las
  clases reales, que el APK es válido, y la geometría con pruebas en JVM (sin NaN, normales
  coherentes) y vistas previas renderizadas por el autor.

## Reconstruir en Termux

Los scripts son una adaptación independiente de los de Plus 1 y Plus 2 (mismo esquema); no dependen
de `/home/claude` ni de `/mnt/user-data`. Requieren OpenJDK 21, Python 3, dex2jar 2.4, `apksigner`,
`aapt2`, Android API 35 y `kotlin-stdlib.jar`.

```bash
cd plus3
export ANDROID_JAR=/ruta/al/android.jar             # si no se detecta automáticamente
export KOTLIN_STDLIB_JAR=/ruta/al/kotlin-stdlib.jar # si no se detecta automáticamente
bash herramientas/build.sh
```

También se puede indicar otra base compatible con `BASE_APK=/ruta/base.apk`.

Resultados:

```text
dist/Forge3DStudio_v2_3_plus3_SIN_FIRMAR.apk
dist/Forge3DStudio_v2_3_plus3_debugfirmado.apk
dist/SHA256SUMS.txt
```

El proceso compila las 24 clases, normaliza y aplica una sola vez los ganchos, alinea antes de
firmar y genera firma v1+v2. `build/debug.keystore` no se sube a Git (es el mismo certificado de
depuración reutilizado desde Plus 1 y Plus 2, SHA-256
`e438f298f7c2281fcf92611f36cd0e534fb7b3bdf60efc8c567df5e9a354932b`).

## Base suministrada

El paquete original no incluía el APK v2.0.0 limpio; incluía el APK Plus 3 sin firmar. Ese APK se
conserva en `base/` y se utiliza como referencia. El ensamblado es idempotente: elimina y reaplica
los ganchos sin duplicarlos. El código Java se recompila por completo y `classes7.dex` resultante
coincide byte por byte con el de la referencia.

## Limitaciones

- Sin edición/desplegado UV: se usa mapeo triplanar y decals proyectados.
- Las texturas PBR y los efectos no se guardan en `.f3d`; las vistas sí se conservan en
  `vistas_camara.json`.
- La ropa inferior y las poses de sentada no están pensadas para usarse juntas.
- La prueba visual en dispositivo sigue pendiente. En un A51 se recomiendan texturas 512 y calidad
  `media` para personajes.

Contenido original de la entrega: ver `PLUS.md`.
