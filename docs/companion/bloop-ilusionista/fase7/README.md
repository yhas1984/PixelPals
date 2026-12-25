# Bloop Ilusionista · Fase 7

## Resultado visual en el OnePlus NE2213

- [Tienda](oneplus/tienda.jpg) y [recorrido de compra](oneplus/compra.jpg). El catálogo muestra un producto de 250 monedas para bebé y adulto. Con 249 se ofrece el acceso a monedas. Con 287 se puede confirmar o cancelar. Tras la compra quedan 37. Equipar, quitar, evolucionar y abrir el armario en otro proceso conservan la propiedad.
- [Probador](oneplus/probador.jpg) y [matriz de poses](oneplus/poses.jpg). Las filas muestran bebé original, bebé con traje, adulto original y adulto con traje. Las columnas muestran flotación, cariño, magia y descanso. La prueba de movimiento reducido comprobó que las cuatro opciones permanecen quietas y se distinguen en cada edad y estilo. Se comprobaron [88 muestras de encuadre](oneplus/margenes.csv).
- [Del armario al escritorio](oneplus/armario.png). Con el servicio activo se quitó y volvió a equipar el conjunto desde la tienda para cada edad. Se detectó el reemplazo de la ventana mientras la app estaba en primer plano y una sola mascota al volver. Los registros recogen cuatro cambios [durante el descanso](oneplus/handoff-rest.csv) y cuatro [con Bloop despierto](oneplus/handoff.csv). El saldo se mantuvo en 37. [Vista nocturna](oneplus/armario-noche.png).
- [Travesuras en el lanzador](oneplus/escritorio.jpg). Filas en el mismo orden que en el probador. Columnas de flotación, mirada, desaparición, susto, risa, cariño y descanso. Se activó la travesura desde el test y se dejó avanzar el reloj de la app hasta observar transparencia total y la vuelta a la vista. Se seleccionó de forma puntual la celda de sueño para comprobar sus bordes. El ensayo de la tienda al escritorio también mostró el descanso con la nube.
- [Repeticiones](oneplus/repeticiones.jpg). Se realizaron seis rondas alternando el orden de los aspectos, con recarga desde el servicio de tienda en las cuatro últimas. La instrumentación verificó que el lanzador de OnePlus estaba en primer plano antes y después de cada secuencia, que la ventana era una superposición Android visible y acelerada y que se retiraba al detener el servicio. Las [48 muestras](oneplus/frames.csv) conservaron margen en los cuatro bordes con umbral alfa de 32, incluidos los indicadores de la interfaz.

Las imágenes del escritorio se generaron dibujando la ventana real de la mascota sobre un fondo de revisión. No incluyen el fondo de pantalla ni las otras aplicaciones del teléfono. Las imágenes de tienda proceden de las vistas de la app.

## Corrección de descanso

[FlightFrames](../../../../app/src/main/java/com/pixelpals/app/core/visuals/FlightFrames.kt) resuelve ahora el descanso original del adulto con la pose 18 de cuidados y decodifica solo su región. Se evita el PNG antiguo recortado al cambiar de apariencia en el escritorio. [BloopFitting](../../../../app/src/main/java/com/pixelpals/app/feature/store/BloopFitting.kt) usa el mismo lector, sin una segunda implementación ni nuevos recursos gráficos. [Comparación de descanso](oneplus/descanso.jpg).

## Memoria

Medianas en MiB. La columna de imágenes cuenta las hojas activas de la comparación o los mapas de bits únicos del actor. La memoria gráfica y la PSS corresponden al proceso completo. Cada muestra se registró con la vista acelerada visible, después de una pausa y una solicitud de recolección de basura.

| Superficie y aspecto | Muestras | Imágenes | Gráfica de Android | PSS |
| --- | ---: | ---: | ---: | ---: |
| Probador, bebé con traje | 12 | 1,42 | 6,51 | 131,49 |
| Probador, adulto con traje | 12 | 1,69 | 6,53 | 132,06 |
| Comparación, bebé | 12 | 2,54 | 6,88 | 132,88 |
| Comparación, adulto | 12 | 2,81 | 6,84 | 133,00 |
| Escritorio, bebé original | 6 | 1,76 | 1,85 | 130,30 |
| Escritorio, bebé con traje | 6 | 1,42 | 1,71 | 131,37 |
| Escritorio, adulto original | 6 | 1,54 | 1,73 | 130,31 |
| Escritorio, adulto con traje | 6 | 1,69 | 1,83 | 131,84 |

Las 24 aperturas terminaron con la vista desmontada y la caché del probador vacía. La subida inicial del indicador `summary.graphics` de la fase 6 se reprodujo. Tras el primer cierre registró 2112 KiB. En los últimos doce cierres se mantuvo entre 6412 y 7160 KiB, con 6752 KiB al final. No hubo crecimiento continuado en esa segunda mitad. El ensayo del probador duró 107 s y el del escritorio 80 s. Estas mediciones no estiman el pico de GPU ni permiten descartar fugas durante horas de uso.

[Medianas](oneplus/memory.csv) · [Muestras de la tienda](oneplus/shop.csv) · [Muestras del lanzador](oneplus/desktop.csv)

## Alcance e incidencia

Se completaron [24 pruebas JVM y 13 ejecuciones instrumentadas correctas](oneplus/pruebas.txt), incluidas las repeticiones. Hubo además un [tiempo de espera agotado](oneplus/primera-reapertura.txt) al capturar el diálogo del adulto en la primera reapertura. El método ya había verificado que la compra, la etapa adulta, el equipo y las monedas se conservaron. Se repitió en otro proceso y luego en tres procesos adicionales sin repetir la compra. Las cuatro repeticiones pasaron. No se pudo determinar la causa del fallo inicial.

Se usó una instalación debug independiente en el OnePlus conectado por USB, con Gradle 8.13 sin conexión, ViewPager2 1.1.0-beta02 de la caché local y una selección de pruebas. No se ejecutó la batería completa ni una compilación de publicación. Se retiraron los dos paquetes temporales y se comprobó su ausencia.

## Reproducción

Ejecutar desde la raíz con un directorio de fase 7 nuevo. Si el fabricante impide la concesión del permiso por ADB, la superposición se activa en Ajustes solo para **PixelPals Pruebas · Bloop 7** antes de iniciar los recorridos. El primer recorrido del armario respeta el horario del teléfono. Para reproducir las fotos nocturnas, ejecutar durante el horario de sueño. El recorrido del lanzador desactiva el descanso programado solamente en la copia temporal.

```sh
t=tools/bloop_ilusionista/fase7
bash "$t/prepare.sh"
bash "$t/build.sh"
bash "$t/jvm.sh"
bash "$t/install.sh"
# Con la superposición habilitada, volver al lanzador.
bash "$t/oneplus.sh" shop
bash "$t/oneplus.sh" handoff
bash "$t/oneplus.sh" desktop
bash "$t/oneplus.sh" memory
bash "$t/oneplus.sh" repeat
bash "$t/oneplus.sh" awake
bash "$t/proof.sh"
bash "$t/cleanup.sh"
```

Si la instrumentación se interrumpe tras completar la evolución, la opción `reopen` permite reanudar la prueba sin una segunda compra. La retirada de la instalación temporal también puede ejecutarse por separado.
