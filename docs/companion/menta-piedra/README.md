# Menta y la piedra

[Comparar las cuatro variantes](../../../artifacts/menta-piedra/menta-piedra.mp4) · [Asomarse](../../../artifacts/menta-piedra/piedra.jpg) · [Invitación](../../../artifacts/menta-piedra/visita.jpg) · [Saludo](../../../artifacts/menta-piedra/nariz.jpg)

## Cómo jugar

En Inicio, toca la piedra o elige **Tomar el sol en la piedra**. Menta repta por detrás, asoma la cabeza y se enrosca sobre la superficie. De día la iluminan los rayos del sol y por la noche la luz de la luna.

Cuando aparezca el círculo luminoso, toca la mariposa o usa **Invitar a la mariposa a acercarse a Menta**. La bebé se asoma dos veces y sigue a la mariposa hasta la punta de su cola. Después la recibe en el hocico y hace un pequeño gesto de cosquillas. La adulta estira el cuello y sigue un vuelo más amplio hasta que la mariposa se posa en su hocico. Con el look Princesa, la mariposa es rosa. Con el aspecto original es dorada.

Sin tocar la mariposa, Menta se relaja y la deja ir. En ambos casos baja por detrás de la piedra y regresa al punto de partida.

## Movimiento y dibujo

- [MentaStonePlay](../../../app/src/main/java/com/pixelpals/app/feature/home/MentaStonePlay.kt) coordina el desplazamiento, la invitación y el vuelo. Calcula el contacto de la mariposa a partir de la cola y del hocico en movimiento.
- [MentaCoil](../../../app/src/main/java/com/pixelpals/app/feature/home/MentaCoil.kt) usa la pose enroscada del atlas equipado y mantiene fija la base. El cuello se curva, la cabeza gira y la punta de la cola se mueve de forma independiente. Los puntos de contacto se calibran para las dos edades y las dos apariencias.
- [MentaStonePainter](../../../app/src/main/java/com/pixelpals/app/feature/home/MentaStonePainter.kt) usa la piedra original, oculta la parte del cuerpo que queda detrás y dibuja la sombra, la iluminación y la mariposa. [HomeLocomotion](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt) mantiene los ciclos de reptar al entrar y salir para evitar un cambio brusco a reposo.

## Validación en el OnePlus NE2213

| Recorrido | Fotogramas | Contacto con el hocico | Contacto con la cola |
|---|---:|---:|---:|
| [Bebé original](../../../artifacts/menta-piedra/clips/BABY-BASE.mp4) | 453 | 16 | 7 |
| [Bebé Princesa](../../../artifacts/menta-piedra/clips/BABY-LOOK.mp4) | 453 | 16 | 7 |
| [Adulta original](../../../artifacts/menta-piedra/clips/ADULT-BASE.mp4) | 426 | 15 | 0 |
| [Adulta Princesa](../../../artifacts/menta-piedra/clips/ADULT-LOOK.mp4) | 426 | 15 | 0 |

Las [mediciones](../../../artifacts/menta-piedra/medidas.csv) cuentan los fotogramas en que las coordenadas del aterrizaje coinciden con las del punto de apoyo. El vídeo conjunto alinea la llegada a la piedra. Los clips individuales incluyen la aproximación y el regreso.

- [771 pruebas JVM](../../../artifacts/menta-piedra/jvm.csv) sin fallos ni omisiones. [MentaStonePlayTest](../../../app/src/test/java/com/pixelpals/app/feature/home/MentaStonePlayTest.kt) comprueba cinco ubicaciones, invitaciones tempranas y tardías y la salida sin intervención.
- [14 pruebas instrumentadas seleccionadas](../../../artifacts/menta-piedra/corners.log) y [control de interrupciones](../../../artifacts/menta-piedra/geometry.csv). [MentaStoneRenderingTest](../../../app/src/androidTest/java/com/pixelpals/app/feature/home/MentaStoneRenderingTest.kt) comprueba el toque, el doble toque, el arrastre, la pulsación larga, la cancelación, la accesibilidad y la espera sin respuesta.
- [Exportación de los cuatro recorridos](../../../artifacts/menta-piedra/sequence.log) y [verificación de las imágenes](../../../artifacts/menta-piedra/archivo.log) con 1.758 fotogramas y 256 muestras adicionales en cuatro distribuciones de la habitación.

[Procedimiento reproducible](../../../tools/animation_audit/README.md#mentas-stone). El OnePlus dibujó la vista de Inicio en memoria con pasos de 50 ms y gestos simulados. La prueba deja fuera la latencia táctil y la fluidez real en pantalla. El proyecto aislado usó Gradle 8.13, ViewPager2 1.1.0-beta02 y annotation-experimental 1.5.0. Se retiraron los dos paquetes temporales.
