# Patito y el estanque

[Vídeo comparativo](../../../artifacts/patito-estanque/patito-estanque.mp4) · [Nado](../../../artifacts/patito-estanque/nado.jpg) · [Burbuja](../../../artifacts/patito-estanque/burbuja.jpg) · [Salto](../../../artifacts/patito-estanque/salto.jpg)

## Cómo jugar

Toca el estanque de Inicio o pulsa **Chapotear en el estanque**. Patito se acerca, aletea para entrar, nada y se sumerge. Cuando asoma del otro lado, tienes unos dos segundos para tocar la burbuja luminosa. Con un lector de pantalla, usa **Explotar la burbuja con Patito**.

El bebé responde con dos saltitos y el adulto con un salto largo. Si dejas pasar la burbuja, Patito sigue nadando, moja el pico y vuelve a tierra. Solo se admite una respuesta por visita. Arrastrar o mantener pulsada la burbuja no activa el salto ni abre los cuidados.

## Animación

- [PatitoPondPlay](../../../app/src/main/java/com/pixelpals/app/feature/home/PatitoPondPlay.kt) coordina el salto desde tierra, las remadas, el giro bajo el agua y la salida. Ajusta el recorrido a la esquina disponible y conserva la diferencia de tamaño entre etapas.
- [HomeLocomotion](../../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt) alinea cada pose de natación con su estela en los cuatro atlas existentes. El aspecto original y Marinero tienen la misma secuencia y conservan sus propias proporciones.
- [PatitoPondPainter](../../../app/src/main/java/com/pixelpals/app/feature/home/PatitoPondPainter.kt) recorta la parte sumergida, anima las ondas y dibuja la burbuja en las coordenadas del toque. En las esquinas estrechas el estanque mantiene la anchura útil con menos profundidad.
- [SignatureVisit](../../../app/src/main/java/com/pixelpals/app/feature/home/SignatureVisit.kt) conserva la memoria y las visitas espontáneas. El cambio se limita al estanque de Inicio. Se reutilizan las imágenes incluidas en la app.

## Validación en el OnePlus NE2213

| Recorrido completo | Fotogramas totales | Tiempo simulado en el agua | Saltos al tocar |
|---|---:|---:|---:|
| [Bebé original](../../../artifacts/patito-estanque/clips/BABY-BASE.mp4) | 321 | 6,55 s | 2 |
| [Bebé Marinero](../../../artifacts/patito-estanque/clips/BABY-LOOK.mp4) | 321 | 6,55 s | 2 |
| [Adulto original](../../../artifacts/patito-estanque/clips/ADULT-BASE.mp4) | 299 | 5,95 s | 1 |
| [Adulto Marinero](../../../artifacts/patito-estanque/clips/ADULT-LOOK.mp4) | 299 | 5,95 s | 1 |

- [761 pruebas JVM](../../../artifacts/patito-estanque/jvm.csv) sin fallos ni omisiones. [PatitoPondPlayTest](../../../app/src/test/java/com/pixelpals/app/feature/home/PatitoPondPlayTest.kt) comprueba las trayectorias, los tiempos de respuesta y la recuperación.
- [Ocho pruebas instrumentadas](../../../artifacts/patito-estanque/corners.log) con [interrupciones y regreso](../../../artifacts/patito-estanque/geometry.csv). Se generaron 256 muestras del estanque en cuatro distribuciones, con ambos aspectos y edades. La tanda incluye regresión de Taro, Moki, Lumi y gestos de Inicio.
- [Exportación](../../../artifacts/patito-estanque/sequence.log) de 1.240 fotogramas y [mediciones](../../../artifacts/patito-estanque/medidas.csv). La comparativa alinea los saltos de entrada. Los vídeos individuales incluyen el camino de ida y vuelta.

[Procedimiento reproducible](../../../tools/animation_audit/README.md#patitos-pond). Se utilizó una copia aislada con Gradle 8.13, ViewPager2 1.1.0-beta02 y annotation-experimental 1.5.0. El teléfono dibujó la vista de Inicio en memoria con pasos de 50 ms y gestos simulados. Quedan fuera de esta prueba los tiempos de presentación en pantalla y la latencia táctil real. Se retiraron los dos paquetes temporales.
