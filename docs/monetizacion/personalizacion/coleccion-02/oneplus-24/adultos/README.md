# Fluidez de cuatro looks adultos en el OnePlus

**31 de diciembre de 2026 · OnePlus NE2213 · Android 16 · USB**

La mejora más clara durante el uso autónomo fue la de Tela. En el escritorio, la proporción de fotogramas de Corgi que necesitaron más de 16,67 ms bajó del 26,39 % al 14,87 %. En Inicio, Ángel y Ginger muestran la mayor diferencia durante la marcha y el vuelo sostenidos, a costa de más CPU durante esos trayectos.

## Cinco vueltas por versión con movimiento autónomo

| Look adulto y vista | Tiempo p95 por fotograma | Intervalo p95 entre dibujos | Fotogramas de más de 16,67 ms | CPU del proceso | Memoria PSS mediana |
|---|---:|---:|---:|---:|---:|
| [Tela Costurera](tela.png) en Inicio | 19,24 → 15,94 ms | 84,23 → 67,30 ms | 12,67 → 2,84 % | 38,99 → 39,24 % | 165,40 → 165,96 MiB |
| [Ángel Mensajero Celestial](angel.png) en Inicio | 15,90 → 15,42 ms | 34,84 → 34,48 ms | 1,52 → 1,40 % | 48,35 → 53,58 % | 159,44 → 159,25 MiB |
| [Ginger Pintora](ginger.png) en Inicio | 16,51 → 15,18 ms | 34,77 → 34,29 ms | 4,38 → 2,30 % | 53,48 → 53,70 % | 159,86 → 161,63 MiB |
| [Corgi Bombero](corgi.png) en el escritorio | 21,87 → 20,90 ms | 83,83 → 69,43 ms | 26,39 → 14,87 % | 37,84 → 37,96 % | 154,06 → 156,73 MiB |

En [las mediciones por visita](visitas.csv), la fila `all` agrupa los fotogramas de las cinco vueltas. El p95 indica el tiempo que no supera el 95 % de las observaciones. El tiempo de fotograma procede de la superficie de Android. El intervalo entre dibujos incluye las pausas de animación. Los 16,67 ms sirven como referencia a 60 Hz. El presupuesto mediano que Android registró para la app fue de 11,67 ms.

En la versión final, un fotograma de Ángel y otro de Corgi en escritorio superaron 33,33 ms. Corgi aún tiene margen de mejora. Su tiempo p95 en el escritorio bajó en las cinco vueltas, pero dos de ellas mantuvieron intervalos p95 de unos 83–84 ms entre dibujos. En la visita de control de Corgi a Inicio el tiempo p95 pasó de 17,39 a 17,58 ms. El movimiento autónomo varía entre visitas, en especial el tiempo que cada mascota pasa quieta. Por eso también se hicieron recorridos con destino fijo.

## Verificación en dispositivo

- Las dos sesiones autónomas sumaron 50 visitas. Otras 12 correspondieron a los cruces controlados. Se conservaron 248 muestras de memoria, cuatro por visita. Cada sesión terminó en el mismo proceso en que empezó, sin pausas por pérdida de foco ni alertas térmicas. Esta prueba focalizada no cubre los otros veinte looks ni mide retención durante horas.
- En la [sesión visual](visual.log) se guardaron las cuatro vistas enlazadas en la tabla. Tela aparece en la telaraña, Ángel conserva las alas y el halo dentro del encuadre, Ginger está junto al ovillo y Corgi conserva el casco y las patas completos. La imagen de escritorio contiene solo la ventana de PixelPals sobre fondo transparente.
- La [prueba de posición de Corgi](geometria.csv) verificó las cuatro esquinas a ±8 px con la burbuja y ambos extremos a ±12 px sin ella. No se recortaron píxeles visibles. Al deshacer cada traslación antes de dibujar, el resultado coincidió píxel a píxel. También se inició y canceló un arrastre desde el margen ampliado sin salto ni bloqueo.
- Pasaron [840 pruebas JVM debug](jvm.csv) de 170 clases y 15 pruebas dirigidas de Android sobre [reloj, telaraña, telar, arpa y trepador](android.log) y [giros y lanzamientos de Corgi](corgi-tests.log). No se ejecutó toda la batería instrumentada.
- La copia usó Gradle 8.13 con dependencias locales y ViewPager2 1.1.0-beta02. Se retiraron el paquete temporal y su instrumentación. Se comprobó la [huella del APK debug habitual](debug.txt) antes y después.

## Marcha y vuelo en el mismo recorrido

En [tres cruces por versión](cruces.csv) se colocó a cada adulto en x = 140 y se le dio el mismo destino x = 860. Se exigió que avanzara al menos hasta x = 490. La aceleración, el dibujo y el reloj fueron los de la app. Cada observación duró al menos nueve segundos. La prueba midió el trayecto y, cuando se alcanzó el destino, el tiempo restante de la visita.

| Inicio | Dibujos/s | Intervalo p95 entre dibujos | Procesamiento p95 | CPU del proceso |
|---|---:|---:|---:|---:|
| Ángel Mensajero Celestial | 30,63 → 58,28 | 35,10 → 18,72 ms | 15,90 → 12,14 ms | 46,92 → 61,13 % |
| Ginger Pintora | 30,69 → 58,49 | 35,18 → 18,73 ms | 16,76 → 12,19 ms | 50,16 → 60,15 % |

La CPU se expresa respecto a un núcleo. El aumento de 14,21 y 9,99 puntos se midió en recorridos sostenidos de Ángel y Ginger. El teléfono estaba conectado por USB. El ensayo no mide autonomía. Los dibujos por segundo pertenecen a la vista. Android puede componer o presentar una cantidad distinta.

## Cambios aplicados

- **Tela Costurera adulta.** Las paradas breves en la telaraña usan el mismo ritmo de 66 ms que Tela Relojera. Durante el desplazamiento a 33 ms, el reloj conserva la fase de la pantalla. Se mantienen los ritmos de sueño, caza y contacto.
- **Ángel Mensajero Celestial y Ginger Pintora adultos.** [FrameCadence](../../../../../../app/src/main/java/com/pixelpals/app/core/motion/FrameCadence.kt) elige la cadencia rápida en función de la velocidad y del ritmo propio de cada especie. Un límite fijo de 60 unidades por segundo dejaba fuera el vuelo base de Ángel, que alcanza 59,5. Los nuevos umbrales son 42 para Ángel y 57 para Ginger. Cambia la frecuencia de dibujo y se conserva la velocidad de desplazamiento.
- **Inicio.** [HomeSceneView](../../../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) comparte las lecturas repetidas de movimiento reducido y visibilidad dentro de una actualización o un dibujo. El bloque de limpieza descarta estos datos incluso en las salidas anticipadas. El cambio de lecturas es común a la vista. Las reglas de cadencia se seleccionan por arte cargado y etapa.
- **Corgi Bombero adulto.** [PetView](../../../../../../app/src/main/java/com/pixelpals/app/PetView.kt) absorbe más pasos horizontales cortos dentro del margen existente y sincroniza los desplazamientos suaves con la pantalla. La [política de dibujo](../../../../../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/PetFramePacingPolicy.kt) reserva al menos la mitad del margen y limita el desplazamiento al 5 % del tamaño del sprite. Sin movimiento ni interacción, el Bombero despierto puede actualizar los gestos cada 66 ms. El descanso, la reducción de movimiento, la nube de cuidados y el arrastre conservan su prioridad. No se agrandó la ventana táctil.

## Método y datos

Se midió en una copia debug aislada sobre el lanzador real. La instrumentación exige el paquete temporal, comprueba la etapa, el atlas y el foco, y comprueba que la superposición se oculte en Inicio. En el recorrido autónomo se cronometran cuatro visitas de Inicio y una de escritorio por vuelta. La visita de Corgi a Inicio prepara su salida al escritorio y se mantiene como control adicional. El orden de los looks fue directo, inverso, inverso, directo y directo.

La referencia de ejecución es el código anterior de la app en `26640308`, versión 2.7.33 (68). La versión final es la copia 2.7.34-debug (69) con los ajustes locales de esta prueba. Las sesiones de rendimiento se separaron de las capturas y las pruebas táctiles.

[Resultados de referencia](control/results.log) · [Resultados finales](final/results.log) · [Cruces de referencia](path-control/results.log) · [Cruces finales](path-tempo/results.log)

El [medidor](../../../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/LookWindowMetrics.kt) separa los registros de la superficie y los de la ventana de la actividad. Se descartó un ensayo preliminar que duplicaba registros auxiliares de Inicio en escritorio y otro interrumpido al recibir datos durante la escritura. El medidor ahora ignora las llamadas tardías y guarda una copia de las muestras antes de pasarlas al hilo de escritura. Se repitió la referencia con el medidor corregido. El escritorio usa los datos de su propia superficie. Las columnas exclusivas de la ventana de actividad quedan vacías en esas filas.

[LooksSoakTest](../../../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/LooksSoakTest.kt) usó `focus=adult-four`, `order=abba`, `windowMetrics=yes`, `pauseOnFocusLoss=yes` e `intervalMs=2250`. Solo en los cruces se añadió `route=crossing`. Para reproducir las tablas desde la raíz del proyecto con Python 3, ejecuta

```bash
d=docs/monetizacion/personalizacion/coleccion-02/oneplus-24/adultos
(cd "$d" && sha256sum -c sha256.txt)
python3 -B tools/coleccion_02/adult_profile.py "$d/control" "$d/final" | cmp - "$d/visitas.csv"
python3 -B tools/coleccion_02/adult_profile.py --rounds 3 --crossing "$d/path-control" "$d/path-tempo" | cmp - "$d/cruces.csv"
```

La prueba del umbral por especie incluye cambios locales posteriores a `cd49d18a`. Para identificar las compilaciones ensayadas se conservaron las huellas SHA-256 de los dos APK de cada sesión en [control](control/apks.sha256), [final](final/apks.sha256), [cruce inicial](path-control/apks.sha256) y [cruce final](path-tempo/apks.sha256).
