# Lumi Guardián Astral · Fase 7

[Probador y compra de la fase 6](../fase6/README.md) · [Pruebas](pruebas.txt) · [Mediciones de la tienda](tienda-sola.csv)

Pruebas con un OnePlus NE2213 y Android 16 conectado por USB. Se utilizó una copia de depuración aislada, con saldos ficticios y los banners de prueba habilitados. La compilación de instrumentación desactiva el anuncio de apertura y el formulario de privacidad. No se verificó la entrega de anuncios.

**Fase 7 completada.** Pasaron 736 pruebas JVM y 40 ejecuciones instrumentadas seleccionadas, entre ellas dos recorridos del armario con la superposición activa. Se retiraron la copia temporal y su instrumentación. Se verificó que el inventario de paquetes de PixelPals coincidiera con el inicial salvo esos dos paquetes. La instalación habitual se mantuvo intacta.

[Vídeo de bebé](BABY.mp4) · [Vídeo de adulto](ADULT.mp4) · [Lámina del escritorio](escritorio.jpg) · [Armario](armario.jpg)

## Corrección de la imagen al cambiar de conjunto

La [prueba de regresión](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/LumiAstralIntegrationTest.kt) mantiene abiertas dos vistas con el mismo atlas original, equipa el traje en otra vista y cierra una de las anteriores. Antes de la corrección, la imagen de bebé se reciclaba aunque la segunda vista aún la usaba. El problema se reprodujo al simular el solapamiento de ventanas, sin necesidad de abrir el lanzador.

[BaseBehavior](../../../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/BaseBehavior.kt) ahora suelta su referencia al cerrar la vista. Solo recicla directamente una hoja que haya decodificado para uso privado. En la repetición el atlas siguió disponible para dibujar en ambas edades.

## Tienda e Inicio

![Comparación con el original, marcha, magia y aspecto equipado en bebé y adulto](probador.jpg)

Se abrieron el catálogo y el probador en la pantalla del teléfono, se alternaron 20 veces los estilos por edad y se comprobó la pausa y reanudación del giro al perder y recuperar el foco. La primera confirmación se canceló. La segunda descontó **250 monedas** y dejó 37 de las 287 iniciales. La copia ya tenía desbloqueado a Lumi mediante el monedero de pruebas. Al cambiar a adulto se pudo quitar y volver a equipar el conjunto sin coste.

[Confirmación y armario](compra.jpg) · [Regreso a Inicio en ambas edades](inicio.jpg)

| Medida en tienda sin servicio de escritorio | Bebé | Adulto |
|---|---:|---:|
| Abrir el probador | 144 ms | 131 ms |
| Equipar | 216 ms | 190 ms |
| Bitmaps de Guardián Astral | 2,85 MiB | 2,85 MiB |
| Bitmaps del original | 2,39 MiB | 2,39 MiB |

La conexión de la consola se interrumpió antes de devolver el resultado final del primer recorrido. El teléfono completó la tabla de tiempos y guardó las imágenes hasta Inicio adulto. Se revisaron las capturas de ambas etapas. Esta ejecución queda fuera del recuento de pruebas aprobadas.

## Memoria y dibujo de las vistas instrumentadas

[Mediciones de ambas superficies y cuidados](memory.csv) · [Memoria de dibujo acelerado](hardware.csv) · [Árbol luminoso, magia y estrella](hardware.jpg) · [Cuidados de ambas edades](cuidados.jpg)

Las 43 posiciones de movimiento con el traje comparten 40 imágenes distintas de 216 × 216. El movimiento y el retrato juntos ocupan 7.530.496 bytes (7,18 MiB) por edad. La prueba comprueba que Inicio y la vista de escritorio comparten las imágenes. El panel de cuidados añade 3,38 MiB. En la vista de escritorio cada cuidado añade 0,56 MiB, salvo el descanso con su recuperación, que añade 0,84 MiB.

En dos vueltas por los seis cuidados, el PSS del proceso pasó de 137.954 a 137.075 KiB en bebé y de 138.207 a 137.571 KiB en adulto. Estas mediciones se hicieron en vistas instrumentadas fuera del lanzador. Los tamaños de las imágenes, el PSS y el contador gráfico se solapan y no se suman. Las muestras breves no descartan fugas a largo plazo.

## Comprobaciones

Con Gradle 8.13 se generaron los APK de depuración e instrumentación, se compiló Kotlin de release y se combinaron sus recursos. Los 130 WebP y el manifiesto coinciden con la fase 4 tanto en el APK de prueba como en los recursos combinados de release. Pasaron 736 pruebas JVM sin omisiones, 32 regresiones instrumentadas y cuatro comprobaciones del armario. La selección instrumentada no cubre toda la batería.

## Armario con el servicio de escritorio activo

El [recorrido completo](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/ExplorerLiveTest.kt) pasó en 47,48 segundos. Al abrir la tienda seguían disponibles el traje y las 37 monedas de la primera compra. Por edad se alternaron 20 veces el original y el traje en la vista previa y otras 20 veces quitar y equipar en el armario. Se comprobó que la superposición permaneciera oculta y sin animación sobre la tienda, que la ventana se renovara al equipar y que compartiera las 16 imágenes vestidas del probador. Al cerrar el diálogo se vació su caché. Se comprobó el regreso a Inicio con el traje en ambas edades.

[Capturas del armario e Inicio](armario.jpg) · [Mediciones individuales](tienda.csv)

| Armario con el servicio activo | Bebé | Adulto |
|---|---:|---:|
| Apertura del probador | 139 ms | 102 ms |
| Mediana de quitar o equipar, incluida la renovación de la ventana | 194 ms | 168,5 ms |
| PSS al iniciar la serie | 151,09 MiB | 156,93 MiB |
| PSS tras 10 cambios | 152,49 MiB | 157,22 MiB |
| PSS tras 20 cambios | 153,02 MiB | 157,74 MiB |

Las tres muestras de PSS se tomaron con el mismo conjunto equipado, después de solicitar recolección y esperar 450 ms. El aumento entre la primera y la última fue de 1,93 MiB en bebé y 0,81 MiB en adulto. Los picos transitorios de las filas intermedias no son medidas de memoria retenida.

### Segunda serie de 80 cambios por edad

Se repitió el recorrido durante 94,73 segundos. Se comprobó que la ventana se renovara en cada cambio y que al terminar se siguieran compartiendo las imágenes del probador con el escritorio. [Muestras y tiempos](tienda-80.csv) · [Cachés de texturas](texturas-80.txt)

| PSS del proceso | Inicial | Cambio 20 | Cambio 40 | Cambio 60 | Cambio 80 |
|---|---:|---:|---:|---:|---:|
| Bebé, MiB | 148,14 | 151,28 | 152,33 | 151,62 | 151,55 |
| Adulto, MiB | 157,02 | 158,17 | 157,73 | 156,58 | 156,90 |

Entre los cambios 20 y 80 el PSS varió +284 KiB en bebé y −1.292 KiB en adulto. No se observó un crecimiento sostenido durante la serie. Los tiempos medianos de cambio fueron 176,5 ms y 157 ms respectivamente. La prueba no equivale a una sesión de varias horas.

## Memoria en el lanzador del OnePlus

Se compararon tres pasadas por edad y aspecto, invirtiendo el orden en la segunda y deteniendo el servicio entre muestras. La [sonda de memoria](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/ExplorerMemoryProbe.kt) comprueba que la vista esté visible y acelerada. Espera 1,5 s, solicita recolección y espera otros 600 ms. La tabla muestra medianas en MiB sin grabación ni cuidados activos.

| Edad y aspecto | Imágenes medidas | PSS del proceso | Memoria nativa asignada | summary.graphics |
|---|---:|---:|---:|---:|
| Bebé original | 22,50 | 162,13 | 56,42 | 2,67 |
| Bebé Guardián Astral | 7,18 | 144,30 | 34,81 | 3,12 |
| Adulto original | 22,50 | 161,85 | 56,13 | 2,77 |
| Adulto Guardián Astral | 7,18 | 144,87 | 34,80 | 3,04 |

[Doce muestras](escritorio.csv) · [Cachés de texturas de Android](texturas.txt)

El atlas original ocupa 23.040 KiB. Las imágenes de movimiento con el traje ocupan 7.290 KiB y el retrato otros 64 KiB. El PSS mediano bajó 17,83 MiB en bebé y 16,98 MiB en adulto. El contador gráfico del proceso subió 0,45 y 0,27 MiB, respectivamente. Android comunicó 729 KiB en la caché de imágenes del traje y hasta 29,30 MiB en la caché temporal Scratch. Son contadores distintos. Estas cifras no demuestran una reducción equivalente del consumo total de GPU.

## Animación en el escritorio real

[Vídeo de bebé](BABY.mp4) · [Vídeo de adulto](ADULT.mp4) · [Secuencia de bebé](timeline-BABY.csv) · [Secuencia de adulto](timeline-ADULT.csv)

![Lumi bebé y adulto en el lanzador, con la estrella, el giro y los seis cuidados](escritorio.jpg)

Se usó la ventana de tipo `TYPE_APPLICATION_OVERLAY` con el lanzador del OnePlus en primer plano. La [captura](../../../../app/src/androidTest/java/com/pixelpals/app/feature/home/ExplorerLauncherCapture.kt) dibuja solo las vistas de la app sobre fondo neutro. Conserva el desplazamiento horizontal y sigue la altura de la mascota, sin grabar el fondo ni los iconos personales. El test inicia las secuencias de movimiento y cuidados con el reloj de la app. Los vídeos reproducen los tiempos registrados, sin sonido.

Se registraron 451 muestras de bebé y 449 de adulto. En ambas edades aparecieron los ocho fotogramas de marcha, los cinco de giro (12, 13, 14, 42 y 15) y los cuatro de magia. La estrella respondió a la acción de accesibilidad y rechazó la segunda activación inmediata. Los seis cuidados se iniciaron y terminaron. Se verificó que el conjunto seguía cargado al terminar cada uno.

Se inspeccionaron visualmente muestras de las dos edades y se analizaron los bordes de las 900 capturas. No se detectaron fotogramas vacíos ni cortes visibles. El análisis toma la ventana de 300 × 300, descuenta los 30 píxeles de margen horizontal de la posición lógica y cuenta los píxeles con al menos 60 niveles de diferencia respecto del fondo en algún canal RGB. El margen mínimo detectado fue de 3 píxeles en bebé y 4 en adulto. El umbral excluye brillos muy tenues.
