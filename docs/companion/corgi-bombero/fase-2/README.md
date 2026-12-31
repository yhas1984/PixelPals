# Corgi Bombero · Fase 2

[Abrir el visor](index.html) · [Vídeo de 21,98 s](../../../../artifacts/corgi-bombero/movimiento/corgi-bombero.mp4) · [Plancha clara](../../../../artifacts/corgi-bombero/movimiento/plancha-luz.png) · [Plancha oscura](../../../../artifacts/corgi-bombero/movimiento/plancha-noche.png)

El piloto de movimiento compara al cachorro de chaleco y pañuelo rojo con el adulto de chaqueta y linterna. El casco amarillo y las bandas reflectantes se conservan en las dos edades. El visor funciona sin conexión. Todo el material de esta fase se guarda fuera del paquete Android.

## Qué mirar

| Secuencia | Comienzo en el vídeo | Revisión visual |
| --- | --- | --- |
| Marcha | 0,00 s | Cuatro dibujos por ciclo, dos ciclos antes del giro y dos de regreso. La posición de la cabeza se registra con la mandíbula y las cuatro imágenes comparten escala. En el cruce M12 del cachorro, una pata posterior queda oculta. |
| Giro | 3,20 s | Los dos M21 nuevos se acercan al frontal. M22 es una imagen única. La linterna del adulto y el nudo del bebé permanecen a la izquierda de quien mira al cruzar el frente y se ocultan al mostrar el otro costado. |
| Descanso | 5,60 s | Primero bajan los cuartos traseros. Tras el cabeceo, el casco se desprende, rebota una vez y queda junto a las patas. Corgi conserva su ropa. Al despertar el casco vuelve a su sitio en un gesto estilizado. |
| Hueso | 14,48 s | El hocico queda delante de la goma al agacharse. El hueso sigue la boca mientras Corgi gira, lo ofrece y vuelve. Al depositarlo se mantiene en el punto de contacto. La recogida está en 15,52 s del vídeo, la invitación en 17,96 s y la suelta en 21,32 s. |

Selecciona una acción para repetirla. **Empezar hacia la izquierda** reproduce el otro costado. **Suelo y mordida** marca el apoyo del cuerpo y el centro del agarre. Prueba **¼ ×** y arrastra el control de tiempo. El fondo Hogar viene de PixelPals y el encuadre está ampliado para revisar el arte. La opción de escritorio representa un actor de 80 píxeles CSS con el factor 0,73 del bebé. En móvil se apilan las dos escenas.

## Decisiones para la siguiente fase

- [Medidas y tiempos de referencia](movimiento.md) y [fuentes de arte](PROMPTS.md). Se añaden 14 hojas transparentes y se reutilizan las dos de la fase 1. De 96 celdas inspeccionadas se dibujan 78, incluidas las piezas del casco. Las celdas de ensayo descartadas permanecen en las hojas de trabajo.
- [Movimiento y mandíbula](movimiento.js) y [dibujo del juguete](dibujo.js). Los puntos se expresan dentro de cada imagen original. Al preparar los atlas habrá que trasladarlos a las celdas finales. Para M3 se usa un recorte específico del labio por edad. La pose baja de juego M2 es propia de este look en el adulto.
- El gesto de descanso añade 940 ms de preparación y 940 ms de recuperación a los 7 s del cuidado. El juego conserva los momentos de [CorgiBonePlay](../../../../app/src/main/java/com/pixelpals/app/feature/home/CorgiBonePlay.kt). La distancia de demostración es fija. El vídeo concatena escenas independientes. El visor se limita a la presentación del juguete sin respuesta táctil.
- La visibilidad lateral de la linterna y del pañuelo requiere elegir dibujos por orientación en Android. Reflejar una única hoja movería los accesorios de costado. Las hojas maestras de alta resolución se quedan en el estudio hasta la preparación y compresión del paquete.

## Cómo repetir la validación

Desde la raíz del proyecto con Python, Pillow, NumPy, Playwright, Chrome o Chromium y FFmpeg disponibles localmente.

```sh
python3 -B docs/companion/corgi-bombero/fase-2/medir.py
python3 -B docs/companion/corgi-bombero/fase-2/validar.py --video
```

[Informe de la ejecución](../../../../artifacts/corgi-bombero/movimiento/validacion.json) · [Pruebas del visor](pruebas.js) · [Vista de 360 px](../../../../artifacts/corgi-bombero/movimiento/visor-360.png)

- Margen visible mínimo de 7 px a partir de alfa 8/255. Alfa máximo de 1/255 en los bordes de las celdas. La medición solo lee las hojas.
- 16 recorridos muestreados cada 5 ms, con 17.584 muestras de estado. Se contrastan la secuencia de poses, la altura relativa de ambas edades, el encuadre del visor, el cambio de sentido y los cierres de marcha, giro y descanso. En las 4.640 muestras de agarre, el centro del juguete sigue la coordenada programada de boca. El ajuste anatómico se inspecciona además en las planchas.
- 144 combinaciones de tamaño de ventana, acción, fondo, escala y orientación en Chrome local sin red. Reproducción a velocidad normal y un cuarto. El vídeo contiene 1.099 fotogramas a 50 fps, H.264, 1280 × 680 y sin audio. Los 50 fps son la frecuencia de exportación. La cadencia de los dibujos se conserva.
- El comprobador de articulaciones 3D quedó incompleto. El material es 2D y carece de rotaciones articulares y pistas de contacto de cada pata. La línea de apoyo revisa la base visible, sin certificar la ausencia de deslizamiento individual. Queda por probar el resultado en los atlas Android, Inicio, superposición real y OnePlus.
