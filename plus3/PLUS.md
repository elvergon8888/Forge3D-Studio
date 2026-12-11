# Forge3D Studio v2.3 "Plus 3" — personajes y escenario

Parche sobre tu APK v2.0.0 (bytecode original intacto, mismos dos ganchos). Solo cambia `classes7.dex`.
Se mantienen las 42 herramientas de Plus 1 y 2 y se añaden **9** (51 en total).

## Personajes humanos (7 herramientas)
`personaje_crear`, `personaje_editar`, `personaje_plantilla`, `personaje_listar`, `personaje_especificacion`, `personaje_eliminar`, `camara_personaje`.

Un personaje es un conjunto de objetos editables (piel, ojos, iris, pupilas, labios, cejas, pelo, top/vestido, falda, pantalón, ropa_interior, calzado, lazos, gafas, lentes, joyas, uñas) generados por código:
- **Cuerpo**: campo de distancia con mezcla suave (superficie continua y orgánica) extraído a malla con normales exactas. **Morfología libre** mediante multiplicadores: `busto` (tamaño), `busto_proyeccion`, `busto_separacion`, `busto_altura`, `busto_caida` (hasta 2 = alargado/colgante), `cintura`, `caderas`, `gluteos`, `muslos`, `pantorrillas`, `vientre`, `hombros`, `brazos`, `cuello`, `torso`, `piernas`, `cabeza`, `espalda`, más `altura`. El cuerpo base es un maniquí liso, sin detalle anatómico, siempre cubierto por la ropa.
- **Rostro**: ojos (esclera, iris, pupila), cejas, labios, nariz, orejas; gafas redondas/cuadradas/ojo de gato; pendientes de aro; collares dorados proyectados sobre la piel (con colgante opcional); pulseras; uñas pintadas.
- **Pelo**: cientos de mechones en cinta que caen por gravedad y chocan con el cuerpo (hombros, busto), con raya y casquete. Estilos: largo_suelto, bob, corto, coleta.
- **Ropa** (superficies ajustadas a la forma, sin costuras): top (escote V/redondo/cuello alto/hombros fuera, mangas largas/3-4/cortas/sin), falda (lápiz o evasé, dobladillo), vestido, pantalón y sujetador de encaje.
- **Calzado**: tacón peep-toe con tiras, talón, tobillera y lazo; sandalia; cerrado; bota.
- **Pose**: T, A, reposo, manos en la cadera, caminar, sentada, o ángulos por brazo/pierna/cabeza y mano caída/abierta/puño.
- **Texturas PBR nuevas** (`material_pbr`): `piel_clara|media|morena|oscura` (poros y pecas), `floral_azul` (hojas turquesa y puntos blancos sobre azul marino), `punto_acanalado`.
- **Plantillas**: `referencia_cantera` (pelirroja con gafas, blusa floral con escote en V y mangas 3/4, falda de punto acanalado, tacones blancos con lazo, collares y pendientes dorados, uñas rojas, T-pose), `mujer_media`, `atleta`, `silueta_extrema`.

## Escenario (2 herramientas)
`escenario_cantera` (cielo nublado, terreno de cantera con mesetas y paredes de roca con hierba en lo llano, plataforma de adoquines con musgo, lago con reflejos, árboles/arbustos/rocas, GTAO + niebla + bloom + viñeta) y `suelo_adoquines`.

## Receta para replicar la imagen
1. `escenario_cantera {}`
2. `personaje_plantilla {plantilla:'referencia_cantera', crear:true, posicion:[0,0,0], calidad:'alta'}`
3. `camara_personaje {id, vista:'frente'}` (y `espalda_elevada` para la segunda vista) → `camara_recorrido` o captura.
4. Ajustar con `personaje_editar {id, cuerpo:{busto, busto_caida, caderas, gluteos, cintura...}}` hasta igualar proporciones.

## Rendimiento y límites (sin adornos)
- Calidad `baja` ≈ 40k triángulos, `media` ≈ 80k, `alta` ≈ 200k por personaje. En un A51 usa `media` y regenera en `alta` solo para capturas; crear/editar tarda unos segundos (cálculo en CPU).
- Con `baja` los dedos son más finos que el vóxel y no se resuelven bien; usa `media` o `alta`.
- No hay esqueleto animable (solo poses por ángulos, regeneran la malla), ni simulación de tela/pelo; la ropa inferior (falda, pantalón) está pensada para pose de pie.
- El realismo fotográfico no se alcanza: es un renderizador en tiempo real móvil (Filament) sobre mallas procedurales; el rostro es estilizado. El mapeo PBR es triplanar en coordenadas del mundo.
- Sin prueba en dispositivo: comprobado que compila contra las clases reales, que el APK es válido, y la geometría con pruebas en JVM (sin NaN, normales coherentes) y vistas previas renderizadas aquí.

## Reconstruir
`herramientas/build.sh` (JDK 21, `--release 8`, sin lambdas) y `herramientas/assemble.py`.
