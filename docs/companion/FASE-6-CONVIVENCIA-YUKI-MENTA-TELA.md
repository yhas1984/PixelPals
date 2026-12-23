# Fase 6 · Yuki, Menta y Tela en Inicio y escritorio

Se usó una copia aislada de PixelPals en el OnePlus NE2213. La prueba del lanzador usa el servicio de escritorio real. Las simulaciones de larga duración usan las vistas de Android fuera de pantalla y avanzan sus relojes de animación.

## Correcciones

### Menta conserva su recorrido al detenerse

Una travesía completa podía retrasar una respuesta del escritorio. En la primera pasada, Menta [bebé](../../artifacts/cuarta-tanda/fase-6/antes/live-menta-baby-instinct-launcher.csv) esperó 59,57 s y la [adulta](../../artifacts/cuarta-tanda/fase-6/antes/live-menta-adult-instinct-launcher.csv) 48,83 s desde que el escritorio estuvo disponible. Al llegar al extremo podía empezar otra travesía por azar aunque ya fuera hora de dormir. Con movimiento reducido se detenía la animación de subida y la condición de entrada al descanso seguía esperando el final.

[MentaBehavior](../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/MentaBehavior.kt) ahora frena durante 0,8 s del reloj de movimiento cuando toca un gesto o llega el descanso. Mantiene el destino, la distancia recorrida y el tramo de la curva. Tras el gesto o el despertar recupera el ritmo gradualmente. Con movimiento reducido puede descansar en una posición estática. Los toques conservan la prioridad.

La [primera prueba del descanso](../../artifacts/cuarta-tanda/fase-6/antes/quiet.txt) agotó 12 s de tiempo real tras Yuki bebé. El reloj de la prueba avanzaba 100 ms por espera de 25 ms. Se separó el límite de tiempo simulado del tiempo de carga. Antes de añadir la frenada, la incorporación de Menta al sueño tardó unos [103 a 105 segundos simulados](../../artifacts/cuarta-tanda/fase-6/antes/recorrido-quiet.csv) incluyendo la preparación del dibujo. [MentaTravelTest](../../app/src/androidTest/java/com/pixelpals/app/MentaTravelTest.kt) verifica el frenado en mitad de las dos trayectorias y la llegada al extremo de la pantalla.

### Tela duerme dentro de la vista previa

En la [primera lámina](../../artifacts/cuarta-tanda/fase-6/antes/rest-fourth-rest.png) la fila de Tela bebé en la vista previa estaba vacía y la adulta salía recortada. La prueba anterior verificaba el estado de sueño. [HomeSceneView](../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) usaba las coordenadas de la telaraña en una vista sin telaraña. Ahora la vista previa usa su propio centro y la escena normal conserva la posición y rotación de Tela sobre la red. La nube de sueño se ajusta al tamaño de Tela. Se comprueba la presencia del cuerpo, el margen superior de la nube y la visibilidad tras descargar y volver a cargar el atlas.

En Inicio, Tela mantiene la cadencia de 33 ms durante sus desplazamientos. Al llevar 2,5 s en reposo aplica la espera de 64 ms antes del siguiente refresco. Iniciar una caza adelanta el siguiente dibujo. El despertar recupera la cadencia activa.

## Qué verifica el lanzador real

[LauncherContinuityTest.fourthGroupOnLauncher](../../app/src/androidTest/java/com/pixelpals/app/feature/home/LauncherContinuityTest.kt) arranca desde el lanzador con una copia temporal que tiene permiso de superposición. La prueba monta la vista real de Inicio en una actividad de prueba e inicia el servicio. Cada edad tiene dos recorridos.

1. Dentro de Inicio, la única ventana de mascota del servicio se oculta y deja de animarse. Se prepara una caricia. Al regresar al lanzador se espera el gesto de cercanía y se comprueba que la emoción ya se ha consumido.
2. Se prueba el cierre de la nube al tocar fuera y al arrastrar. Se vuelve a abrir y se prepara un juego. Entrar en Inicio cierra la nube y detiene el escritorio. Inicio muestra el entusiasmo y termina la práctica compartida. Se comprueba que el marcador guardado sea el correcto.
3. Al volver al lanzador se comprueba que reaparezca la misma ventana, sin repetir la reacción. Se detiene el servicio con la nube abierta y se exige que no quede ninguna ventana de mascota ni nube de la copia.

La prueba fija el estado de salud y el capítulo previo. Fechó la caricia y el juego 65 segundos antes para superar los 45 segundos de espera al alternar vistas. Los gestos se observan en tiempo real cada 40 ms. Los eventos táctiles se envían a las vistas de la copia. La primera columna temporal mide la reaparición de la mascota al cerrar la actividad. Las dos restantes miden la espera desde que cada vista está disponible. Hay una muestra por combinación y versión. El inicio de un gesto también depende de la ruta y la actividad de la mascota.

| Caso | Reaparición | Cercanía en escritorio | Entusiasmo en Inicio |
|---|---:|---:|---:|
| [Yuki bebé](../../artifacts/cuarta-tanda/fase-6/live-yuki-baby.txt) | 123 ms | 22,02 s | 11,76 s |
| [Yuki adulto](../../artifacts/cuarta-tanda/fase-6/live-yuki-adult.txt) | 472 ms | 8,50 s | 12,69 s |
| [Menta bebé](../../artifacts/cuarta-tanda/fase-6/live-menta-baby.txt) | 341 ms | 11,19 s | 51,34 s |
| [Menta adulta](../../artifacts/cuarta-tanda/fase-6/live-menta-adult.txt) | 534 ms | 11,30 s | 50,61 s |
| [Tela bebé](../../artifacts/cuarta-tanda/fase-6/live-tela-baby.txt) | 488 ms | 9,63 s | 13,29 s |
| [Tela adulta](../../artifacts/cuarta-tanda/fase-6/live-tela-adult.txt) | 575 ms | 10,64 s | 13,25 s |

Las [seis combinaciones](../../artifacts/cuarta-tanda/fase-6/launcher.csv) completaron los dos recorridos. Al salir del servicio se registraron cero ventanas pendientes. La prueba de Menta se repitió tras añadir la parada progresiva. Los recorridos de Yuki y Tela preceden al último ajuste de la nube de sueño de Tela. Se realizaron despiertas. El ajuste visual se verificó aparte.

Las dos esperas de Menta en Inicio merecen seguimiento. En las primeras pasadas fueron 46,36 y 35,22 s. [HomeInstinct](../../app/src/main/java/com/pixelpals/app/feature/home/HomeInstinct.kt) espera a que la mascota observe sin girar y cede ante el descanso. El registro no desglosa qué parte de la espera se dedicó a cada actividad. El cambio de frenado afecta al escritorio.

Para repetir un caso se requiere una copia de pruebas de paquete con prefijo `com.pixelpals.app.backupqa`, con permiso de superposición y el lanzador visible. Ejecutar el método anterior con `-e disposablePackage` seguido del identificador de esa copia y `-e onlyCase MENTA,BABY`. Recoger `cache/instinct-launcher.csv` antes de empezar el siguiente.

## Alternancia, descanso y recargas

[CompanionEnduranceTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/CompanionEnduranceTest.kt) alternó 135 s de escritorio y 45 s de Inicio diez veces por combinación. Son tres horas simuladas de animación, con pasos de 50 ms y 114 cambios de vista. La prueba fija la salud y la temperatura de Yuki. Los plazos del historial siguen el reloj real.

| Mascota | Edad | Gestos iniciados en escritorio | En Inicio | Interrumpidos al cambiar | Menor espera tras volver |
|---|---|---:|---:|---:|---:|
| Yuki | Bebé | 25 | 5 | 1 | 5 s |
| Yuki | Adulto | 26 | 5 | 0 | 5 s |
| Menta | Bebé | 28 | 5 | 0 | 5 s |
| Menta | Adulto | 28 | 5 | 1 | 5 s |
| Tela | Bebé | 14 | 10 | 0 | 5 s |
| Tela | Adulto | 21 | 10 | 2 | 6,45 s |

En el [resumen](../../artifacts/cuarta-tanda/fase-6/daily-instinct-daily.csv) y el [registro de gestos](../../artifacts/cuarta-tanda/fase-6/daily-instinct-events.csv) se ve cómo las seis combinaciones completan la historia en orden. Tela adulta reintentó la práctica interrumpida. Las seis conservaron el capítulo final y terminaron sin hábitos aprendidos de forma espontánea, emociones pendientes ni cuidados abiertos. La [primera ejecución](../../artifacts/cuarta-tanda/fase-6/antes/daily-instinct-daily.csv) registró 10 y 11 gestos de Menta en escritorio. La nueva parada le permite aprovechar más turnos. Conviene observar si esa frecuencia resulta natural durante el uso diario.

[Descanso en ambas edades](../../artifacts/cuarta-tanda/fase-6/rest-fourth-rest.png). Cada fila alterna la vista previa de descanso de Inicio y el dibujo del escritorio. Primero aparecen las tres crías y luego los adultos, en orden Yuki, Menta y Tela. [Diez ciclos por caso](../../artifacts/cuarta-tanda/fase-6/rest.txt) alternaron orientación y movimiento reducido. Se verificaron también [18 pruebas de recorridos, escala, temperatura y sueño](../../artifacts/cuarta-tanda/fase-6/travel.txt).

En seis segundos simulados por caso, Tela durmiendo en Inicio pasó de 180 a 90 dibujos. La suma de CPU del hilo para ambas edades fue de 478,7 ms en la [referencia](../../artifacts/cuarta-tanda/fase-6/base-quiet.csv) y 242,2 ms en el [recorrido con pausa](../../artifacts/cuarta-tanda/fase-6/quiet-quiet.csv). La referencia fuerza la antigua cadencia en la misma compilación. Yuki y Menta ya tenían la pausa de reposo y se compararon con una referencia de 60 Hz. En escritorio se verificaron 1.800 pasos de 100 ms por combinación y el despertar. Menta entró en descanso en 61 pasos de la prueba, incluyendo la carga. El tiempo de preparación depende del dispositivo.

## Regresión y límites

- La [compilación aislada](../../artifacts/cuarta-tanda/fase-6/build.txt) pasó 675 pruebas JVM de debug y 664 de release.
- Al terminar las [24 recargas](../../artifacts/cuarta-tanda/fase-6/loads-companion-reloads.csv) quedaron a cero los contadores de referencias débiles vivas de Inicio y escritorio. Pasaron [8 pruebas de recursos, tamaño y recarga](../../artifacts/cuarta-tanda/fase-6/artwork.txt), [14 de hábitos y persistencia](../../artifacts/cuarta-tanda/fase-6/habits.txt) y [17 de historias, gestos y emociones](../../artifacts/cuarta-tanda/fase-6/stories.txt).
- En las [5 pruebas de la nube de cuidados](../../artifacts/cuarta-tanda/fase-6/cloud.txt), el ensayo de reapertura recorre las doce mascotas veinte veces. Los paneles de actividad también comprueban ocultación, rotación, pantalla apagada, cambio de mascota y cierre del servicio en ambas etapas. Esta parte simula los avisos del sistema.
- Se retiraron los dos paquetes temporales del OnePlus con su permiso de superposición. Se ejecutó una selección de pruebas instrumentadas. Quedan fuera las interacciones manuales con la aplicación habitual, el bloqueo físico, el teclado y el uso durante varios días.
- El teléfono estaba alimentado por USB y tiene la batería deteriorada. Las cifras de CPU incluyen instrumentación y no permiten calcular autonomía. El [medidor](../../tools/companion/field_session.py) reconoce ya las doce especies y ambas edades. Pasaron sus [siete pruebas](../../artifacts/cuarta-tanda/fase-6/field.txt). El [diario de convivencia](CONVIVENCIA-FASE-6-YUKI-MENTA-TELA.csv) queda vacío para observaciones reales de siete días.
