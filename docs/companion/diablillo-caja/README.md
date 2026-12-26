# Diablillo y la caja de sorpresas

[Vídeo de las cuatro variantes](../../../artifacts/diablillo-caja/diablillo-caja.mp4) · [Comparativa en imágenes](../../../artifacts/diablillo-caja/comparativa.jpg) · [Manivela](../../../artifacts/diablillo-caja/manivela.jpg) · [Sorpresa](../../../artifacts/diablillo-caja/sorpresa.jpg) · [Rebote](../../../artifacts/diablillo-caja/rebote.jpg)

## Cómo jugar

En Inicio, toca la caja o usa **Dar cuerda a la caja de sorpresas**. El bebé duda y retrocede un poco antes de completar una vuelta. El adulto da dos vueltas seguidas. Diablillo pulsa el botón, la tapa se abre y una estrella salta sobre el muelle. Diablillo se sobresalta y espera tu turno.

Toca la estrella cuando aparezca el anillo luminoso o elige **Hacer saltar la estrella de la caja**. El bebé salta y la devuelve con el puño. El adulto sopla una llamarada. Con el look Pirata, las chispas se convierten en doblones decorativos que no afectan al saldo. Si dejas pasar el turno, la estrella se recoge sola. En ambos finales se cierra la tapa y Diablillo vuelve al lugar de partida.

## Contacto y movimiento

- [ImpBoxPlay](../../../app/src/main/java/com/pixelpals/app/feature/home/ImpBoxPlay.kt) coordina el giro de la manivela, el botón, la apertura, el muelle y los dos arcos de vuelo. Comparte el reloj de la visita, el ritmo y la memoria del mueble. Acepta una respuesta por visita.
- [HomeLocomotion](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt) mide la palma, el puño y la punta de la llama respecto a los ojos según la etapa y la ropa. [ImpCrankArm](../../../app/src/main/java/com/pixelpals/app/feature/home/ImpCrankArm.kt) mueve el brazo en una copia de la pose lateral que se crea bajo demanda. Sus 192 × 192 píxeles ARGB ocupan 144 KiB. Se conservan los atlas existentes.
- [ImpBoxPainter](../../../app/src/main/java/com/pixelpals/app/feature/home/ImpBoxPainter.kt) reutiliza la caja y la estrella originales. El borde delantero oculta el muelle, la estrella pasa detrás del puño del bebé y delante de la llama del adulto. La [comparación del rincón lleno](../../../artifacts/diablillo-caja/rincon.jpg) muestra a la izquierda el solapamiento inicial con los globos y a la derecha la posición corregida. Los muebles del usuario siguen en sus casillas.

## Validación en el OnePlus NE2213

| Recorrido completo | Fotogramas | Tiempo de acción simulado | Vueltas |
|---|---:|---:|---:|
| [Bebé original](../../../artifacts/diablillo-caja/clips/BABY-BASE.mp4) | 315 | 8,55 s | 1 |
| [Bebé Pirata](../../../artifacts/diablillo-caja/clips/BABY-LOOK.mp4) | 315 | 8,55 s | 1 |
| [Adulto original](../../../artifacts/diablillo-caja/clips/ADULT-BASE.mp4) | 294 | 7,90 s | 2 |
| [Adulto Pirata](../../../artifacts/diablillo-caja/clips/ADULT-LOOK.mp4) | 294 | 7,90 s | 2 |

- [767 pruebas JVM](../../../artifacts/diablillo-caja/jvm.csv) sin fallos ni omisiones. [ImpBoxPlayTest](../../../app/src/test/java/com/pixelpals/app/feature/home/ImpBoxPlayTest.kt) comprueba el contacto con la manivela, el botón y la estrella, las respuestas temprana y tardía y el cierre sin respuesta en cinco ubicaciones.
- [Once pruebas instrumentadas seleccionadas](../../../artifacts/diablillo-caja/corners.log) con [interrupciones y regreso](../../../artifacts/diablillo-caja/geometry.csv). [ImpBoxRenderingTest](../../../app/src/androidTest/java/com/pixelpals/app/feature/home/ImpBoxRenderingTest.kt) obtiene 256 muestras en cuatro distribuciones de Inicio y cubre el toque anticipado, el doble toque, el arrastre, la pulsación larga, la cancelación, la accesibilidad y la salida sin respuesta. Hay pruebas de regresión de Ángel, Bloop, Patito, Taro, Moki, Lumi y los gestos de Inicio.
- [Exportación](../../../artifacts/diablillo-caja/sequence.log) de 1.218 fotogramas y [mediciones](../../../artifacts/diablillo-caja/medidas.csv). El vídeo conjunto alinea las llegadas a la caja. Cada clip individual incluye la ida y el regreso.

[Procedimiento reproducible](../../../tools/animation_audit/README.md#diablillos-jack-in-the-box). La vista real de Inicio se dibujó en memoria en el OnePlus con gestos simulados y pasos de 50 ms. Quedan fuera de esta prueba la latencia táctil real y la fluidez en pantalla. El proyecto aislado usó Gradle 8.13, ViewPager2 1.1.0-beta02 y annotation-experimental 1.5.0. Se retiraron los dos paquetes temporales.
