# Corgi Bombero · Fase 5

[Visor con cámara lenta](index.html) · [Saltos](oneplus/saltos.mp4) · [Cuidados](oneplus/cuidados.mp4) · [Evolución](oneplus/evolucion.mp4) · [Hueso a partir del segundo 12](oneplus/rescate.mp4#t=12)

**Referencia histórica de la fase 5.** La [fase 6](../fase-6/README.md) sustituyó el interruptor por la selección del armario. En la variante debug utilizada para esta prueba se seguía el procedimiento siguiente. Al elegir a Corgi en Inicio aparece el interruptor «DEBUG · Bombero» junto al cambio de etapa. Muestra el uniforme durante la sesión, recarga la habitación y solicita la renovación de la mascota de escritorio. Al apagarlo o reiniciar el proceso se recupera el aspecto guardado. Un pase de Explorador activo tiene prioridad. La prueba no compra el producto ni modifica el inventario.

![Bebé y adulto en pleno salto en Inicio y en el lienzo del escritorio](oneplus/saltos.png)

## Qué probar

| Acción | Resultado esperado |
|---|---|
| Colocar y tocar la pelota en Inicio | Tras el rebote, Corgi se agacha, salta, aterriza y devuelve el juguete. El vuelo dura 495 ms en bebé y 610 ms en adulto. |
| Deslizar rápido a Corgi hacia un lado desde el suelo en el escritorio | Con espacio para aterrizar, desplaza la ventana siguiendo el arco del salto. El contacto se calcula sobre la pose visible. Se conserva la física de caída al soltarlo en el aire. |
| Tocar el hueso en Inicio | Lo busca, lo recoge con la boca, lo ofrece y responde al toque. La posición de la mordida depende de la edad y el costado. [Cuatro momentos del recorrido](oneplus/hueso.png). |
| Abrir cuidados | Comida, juego, caricia, aseo, descanso y medicina conservan las proporciones. La cuchara evita la nariz. El panel de Inicio y el escritorio usan distintas poses para jugar con la pelota. [Muestras](oneplus/cuidados.png). |
| Evolucionar con el uniforme activo | La escena toma un retrato independiente de cada etapa. El bebé lleva pañuelo y chaleco. El adulto lleva linterna y chaqueta. El interruptor de etapa permite ver ambos modelos directamente. La escena completa se comprobó en la prueba de evolución. |

El paquete de [15 archivos](../../../../app/src/main/assets/looks/corgi_bombero/) suma **1.869.179 B** y coincide con el de fase 4. Se cotejó con el contenido del APK. La compra, el probador de tienda y la selección permanente corresponden a la fase 6.

## Validación en el OnePlus NE2213

Se compiló una copia aislada de 2.7.32-debug (67) con el código de la aplicación y el identificador terminado en `backupqabombero5`. El dispositivo usó API 36. La copia y su paquete de pruebas se retiraron. La instalación habitual se mantuvo intacta.

- [15 pruebas instrumentadas dirigidas](oneplus/pruebas.log) pasaron juntas en 93,156 s. También pasaron [47 pruebas JVM de Corgi](oneplus/jvm.csv) de 12 clases.
- Se recogieron [279 muestras del salto](oneplus/integracion.csv) en [ocho recorridos](oneplus/saltos.csv). Las siete poses aparecieron en los dos sentidos, edades y superficies. En escritorio, con un sprite lógico de 240 px, la altura máxima fue 46 px en bebé y 83 px en adulto. Se exigió que el área táctil cubriese al menos el 97 % de los puntos opacos muestreados, que las poses quedaran dentro de la ventana y que esta regresase al suelo.
- Se comprobaron la [entrega del hueso en bebé](oneplus/BABY-hueso.csv) y [en adulto](oneplus/ADULT-hueso.csv) con toque simulado. Hubo seis combinaciones de etapa y distribución de muebles. Las 421 posiciones registradas en la distribución con dos objetos conservaron el estado del agarre y la respuesta. El desplazamiento del punto calculado de mordida fue inferior a 0,001 px frente a la fase 3.
- Las [1.056 muestras de cuidados](oneplus/samples.csv) y [600 de gestos de referencia](oneplus/gestos.csv) conservaron los tiempos y no tocaron los bordes al umbral de la prueba. Los cinco primeros capítulos de «Hueso y gestos» usan el reproductor de referencia. El vídeo «Saltos» usa la persecución en la vista de Inicio y el controlador del escritorio integrados.
- Se dibujaron 121 instantes de la escena de evolución cada 80 ms, incluida la revelación. Se verificó que cada retrato coincide con la celda de Inicio y sobrevive al cierre de su atlas. Se comprobaron también el aspecto original y la carga de Explorador.

Los dibujos se hicieron en el OnePlus fuera de pantalla. El escritorio utiliza un puente de prueba que reproduce las coordenadas de la ventana sobre el lienzo azul. Los vídeos permiten inspeccionar los dibujos y tiempos de animación. Quedan pendientes la superposición en el lanzador real, la fluidez en pantalla y la medición prolongada de una sesión habitual.

## Memoria

Se sumó una sola vez cada mapa de bits de los atlas mediante `allocationByteCount`. La carga del costado opuesto en escritorio permite que la linterna y el nudo desaparezcan al girar. Respecto a la fase 4, añade 1,06 MiB en bebé y 1,49 MiB en adulto cuando solo está abierto el escritorio. Inicio ya cargaba ese costado para el hueso.

| Atlas activos | Bebé | Adulto |
|---|---:|---:|
| Inicio | 4,37 MiB | 6,11 MiB |
| Escritorio con los dos costados | 3,90 MiB | 5,45 MiB |
| Inicio y escritorio simultáneos | 4,37 MiB | 6,11 MiB |
| Ambos más un salto en un sentido | 5,44 MiB | 7,59 MiB |
| Escritorio durante un cuidado | 4,37 MiB | 6,11 MiB |
| Panel completo de cuidados por separado | 2,84 MiB | 3,96 MiB |

En [ocho ciclos de los dos consumidores](oneplus/owners.csv) se verificó la identidad de ambas hojas compartidas y su liberación después del último cierre. Se alternaron etapa, dirección y orden de cierre. La hoja del salto se liberó tanto al aterrizar como al destruir el controlador. Otras [24 comprobaciones](oneplus/propietarios.csv) ejercitaron la caché. Se conservan las [90 mediciones](oneplus/memoria.csv) y el [resumen por escenario](oneplus/resumen.csv). Las filas de gestos individuales de ese resumen miden el reproductor de referencia.

En la prueba de cuatro poses con `HardwareRenderer` e `ImageReader`, la mediana del incremento de memoria gráfica de Android fue **1.688 KiB en bebé y 2.220 KiB en adulto**. El incremento de PSS del proceso fue 11.884 y 17.304 KiB, respectivamente. Son diferencias entre un búfer vacío y el mismo búfer tras cinco dibujos en tres repeticiones. Estas métricas se solapan y se interpretan por separado. [Lecturas](oneplus/hardware.csv) · [Medianas y rangos](oneplus/deltas.csv).

## Reproducir

Los scripts usan el SDK Android 36 y las dependencias locales del [entorno de fase 4](../fase-4/README.md). El puerto del servidor ADB utilizado en este equipo fue 5217. Ejecutar desde la raíz.

```bash
p=tools/corgi_bombero
b=build/corgi-bombero/fase5/android
if [ ! -e "$b" ]; then bash "$p/fase3/prepare.sh" --fase5; fi
node "$p/fase5/stage.mjs"
bash "$p/fase3/build.sh" --fase5
bash "$p/fase5/unit.sh"
ADB_SERVER_PORT=5217 bash "$p/fase5/oneplus.sh" all
```

Asignar a `ensayo` la ruta impresa después de «Ensayo en» para volver a montar las pruebas visuales.

```bash
node "$p/fase3/proof.mjs" "$ensayo" --fase5
node "$p/fase3/galeria.mjs" "$ensayo" --fase5
node "$p/fase4/report.mjs" "$ensayo" --fase5
node "$p/fase5/media.mjs" "$ensayo"
```
