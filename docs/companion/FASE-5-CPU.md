# Fase 5 · CPU de Inicio y escritorio

**Seguimiento.** La [comparación de CPU durante el descanso](FASE-5-CPU-REPOSO.md) mide la cadencia adaptativa de Inicio y la actualización del sueño programado en el escritorio.

[Volver al informe](FASE-5-VALIDACION.md) · [Mediciones aceleradas](../../artifacts/validacion-fase5/cpu/comparativa.csv) · [Muestras en pantalla](../../artifacts/validacion-fase5/cpu/pantalla.csv) · [Recargas nocturnas](../../artifacts/validacion-fase5/cpu/recargas.csv) · [Pruebas dirigidas](../../artifacts/validacion-fase5/cpu/pruebas.txt)

## Diagnóstico

La diferencia del 42–51 % del primer informe comparaba ejecuciones en las que no se fijó la iluminación de la habitación. La misma APK aislada de la fase 5 sumó 28.170 y 28.422 ms de CPU en dos controles matutinos, frente a los 27.683 ms del ensayo histórico. Al fijar las 22 h se reprodujo el salto. En el lienzo de software, aplicar la capa de color nocturna a toda la habitación en cada dibujo añade aproximadamente diez segundos de CPU del hilo principal a una pasada de tres mascotas. Esta es una causa reproducible de la diferencia. No permite reconstruir todas las condiciones del ensayo histórico.

El muestreo de la pila del hilo principal también mostró trabajo en `PetView.updateWindowLayout` durante las caminatas. El ensayo acelerado crea una vista sin ventana y la implementación anterior intentaba moverla mediante `WindowManager`. La gestión de esas excepciones elevaba el coste de la prueba. En el escritorio en uso la vista habitualmente sí está conectada.

## Cambios

- [Home3dArtwork](../../app/src/main/java/com/pixelpals/app/feature/home/Home3dArtwork.kt) compone el fondo, el árbol fijo de Ginger y el tinte en un hilo de trabajo. [HomeSceneView](../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) reutiliza el resultado en el hogar `COZY` de las tres mascotas entre las 20 h y las 7 h. La firma, las decoraciones, los juguetes y la mascota siguen dibujándose por separado. El resto de los hogares mantiene su ruta de dibujo.
- Al cambiar de hora se mantiene el tinte original hasta disponer de la imagen. Se cancela la tarea y se descarta la referencia al amanecer, al cambiar de entorno o mascota y al liberar la vista. Una imagen ARGB de 1000 × 760 supone 3.040.000 bytes, unos 2,90 MiB adicionales mientras se conserva. La composición inicial ocurre antes del bucle cronometrado.
- [PetView](../../app/src/main/java/com/pixelpals/app/PetView.kt) conserva la posición lógica en cada paso de física. Si se acumulan varios pasos en un fotograma, solo envía al sistema la última posición y mueve la nube una vez. Mantiene el token y las opciones de la ventana. Los movimientos directos fuera de ese bucle se aplican de inmediato. Las vistas sin padre conservan la posición sin solicitar una operación al sistema. La ruta de ventana es común al catálogo.
- Se mantuvieron los fotogramas, tiempos de animación, frecuencia de actualización, decisiones y reglas de cuidado. Las pruebas comparan posición final, anclaje y dibujos. El cambio no supone una medición de autonomía.

## Método

23 de diciembre de 2026. OnePlus NE2213, API 36, 1080 × 2412, USB. Base `e373db8` con los cambios locales de las fases anteriores, compilación 2.7.17 (52). Gradle 8.13 y Java 17 sin conexión. Se alternaron APK de prueba con un identificador aislado en el mismo teléfono. En las comparaciones de un mismo ensayo se utilizó la misma instrumentación para A y B.

| APK | SHA-256 |
| --- | --- |
| A · Referencia aislada | `ead21caea8641b646b3195c54bf4ae04d4e6e950832c9177eb806684ba73161a` |
| B · Optimizada aislada | `c818ca60f1811de29206d3d5e193263a9a6d572341f4a52ec8a7ba13e5357cd8` |
| Debug de usuario | `3e07c3dbfcf7e2bcc1cb34f6261e60aab4d7e101b7e91a297522b24c36c86c7c` |

### Ensayo acelerado

En [CompanionEnduranceTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/CompanionEnduranceTest.kt), ejecutar `bothSurfacesKeepCycling` con `-e profileLoops true -e roomHour 14` y después con `-e roomHour 22`. La hora controla el dibujo y las decisiones horarias de Inicio. El reloj de invitaciones sigue a las 14 h y el descanso programado se deshabilita en las preferencias de prueba. El resto de la simulación mantiene su variabilidad habitual. La instrumentación escribe `companion-profile.csv` y `companion-endurance.csv` en la caché del paquete de prueba. Guardar ambos antes de repetir.

Se realizaron doce pasadas, tres por combinación de APK e iluminación. Cada pasada actualizó las dos vistas fuera de pantalla en pasos de 50 ms durante veinte minutos simulados por mascota, con 24.000 actualizaciones y 1.200 dibujos por superficie y mascota. Se contrastó que ambas seguían completando rutinas en la segunda mitad. Los tiempos por operación vienen de `Debug.threadCpuTimeNanos()`. La CPU del proceso incluye otros hilos y trabajo fuera de esas operaciones. Los totales son medianas de las sumas por pasada.

| APK y hora | Actualizar Inicio | Dibujar Inicio | Actualizar escritorio | Dibujar escritorio | Proceso completo |
| --- | ---: | ---: | ---: | ---: | ---: |
| A · 14 h | 1.136 ms | 7.172 ms | 5.833 ms | 3.506 ms | 29.311 ms |
| B · 14 h | 970 ms | 7.089 ms | 1.472 ms | 3.470 ms | 17.446 ms |
| A · 22 h | 1.198 ms | 17.562 ms | 6.176 ms | 3.519 ms | 41.513 ms |
| B · 22 h | 961 ms | 4.978 ms | 1.454 ms | 3.422 ms | 15.169 ms |

**Dibujo de Inicio a las 22 h.** El tiempo mediano del hilo principal bajó un 71,7 % al reutilizar la habitación compuesta. Por mascota pasó de 5.620 a 1.666 ms para Corgi, de 5.869 a 1.172 ms para Ginger y de 6.066 a 2.156 ms para Lumi. Las medianas por mascota se calculan por separado. Ginger se beneficia también de incluir el árbol estático. El dibujo diurno total cambió cerca de un 1 %.

**Interpretación del escritorio.** Parte de la caída en la CPU total proviene de dejar de enviar operaciones a una ventana inexistente. En una ventana de aplicación real se comprobó que cuatro pasos de simulación agrupados producen una sola notificación de posición, con las mismas coordenadas finales que cuatro pasos independientes. Eso reduce solicitudes cuando se acumulan pasos de física. La diferencia de CPU del escritorio fuera de pantalla no estima el ahorro del servicio sobre el lanzador.

**Estabilidad.** En doce horas simuladas se registraron 933 cierres de rutina en Inicio y 686 en escritorio. La temperatura de batería al arrancar las pruebas osciló entre 27,6 y 30,3 °C y el estado térmico de Android fue 0. La mayor PSS observada a las 22 h pasó de 223,2 a 231,6 MiB. El máximo incluye objetos Java aún pendientes de recolección. En una prueba nocturna separada se liberaron 24 pares de vistas. La PSS tras la última descarga fue de 140,5 MiB. Conviene repetir en un móvil con menos memoria.

### Vista previa en pantalla

[HomeDisplayProfileTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/HomeDisplayProfileTest.kt) abre la actividad de previsualización, espera 30 dibujos y registra 120 intervalos de dibujo por habitación y horario. La actividad usa la escena real con una semilla de revisión. La métrica es CPU del proceso durante el intervalo. Depende de la carga del móvil e incluye la actividad, la instrumentación y el trabajo de renderizado de la app. El observador de la ventana no cuenta fotogramas presentados por la GPU ni mide gasto energético.

Se alternaron B, A, A y B con el teléfono despierto, aceleración gráfica activa, estado térmico 0 y la batería entre 30,7 y 30,8 °C. En las dos últimas pasadas se invirtió el orden día y noche con `-e reverse true`. Cada fila suma las dos pasadas de las tres mascotas, 720 intervalos en total.

| APK y hora | CPU del proceso | Tiempo transcurrido | CPU por segundo transcurrido |
| --- | ---: | ---: | ---: |
| A · 14 h | 6.208 ms | 12.771 ms | 486 ms/s |
| B · 14 h | 5.949 ms | 12.840 ms | 463 ms/s |
| A · 22 h | 5.687 ms | 12.553 ms | 453 ms/s |
| B · 22 h | 5.944 ms | 12.949 ms | 459 ms/s |

**En pantalla no se confirmó un ahorro estable.** La CPU por segundo bajó un 4,7 % de día y subió un 1,3 % de noche. Dos pasadas breves por versión y horario son insuficientes para separar cambios pequeños del ruido. La aceleración gráfica evita que el hilo principal haga la misma mezcla de píxeles que en el lienzo de software. La composición nocturna reduce las operaciones de dibujo, con el coste de memoria indicado. Falta contrastar su impacto en energía y en equipos con menos memoria antes de ampliarla a más especies.

## Regresión y límites

- Pasaron 618 pruebas JVM en debug y 607 en release. Los conjuntos se solapan. En Android pasaron 76 pruebas dirigidas en la versión optimizada, además de recargas, perfilado y mediciones de duración. Queda fuera el conjunto instrumentado completo.
- Al ejecutar por la mañana el grupo de rutinas, el generador de prueba devolvió el índice 3 para tres opciones. Se corrigió el doble de `PetRandom` en [DailyRoutineRenderingTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/DailyRoutineRenderingTest.kt) para respetar el límite superior exclusivo y repetir el caso a las 8, 14 y 22 h. Se mantuvo la selección de la app y se repitió el grupo completo.
- [Home3dArtworkTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/Home3dArtworkTest.kt) compara la composición del fondo píxel a píxel a 1000 × 760 con la implementación previa, incluido el árbol de Ginger. Comprueba los límites de las 7 y las 20 h, el cambio de entorno y la liberación de la vista. A otros tamaños puede variar el filtrado del árbol al escalar la imagen ya compuesta.
- [PetWindowFrameTest](../../app/src/androidTest/java/com/pixelpals/app/PetWindowFrameTest.kt) utiliza un panel de actividad conectado al gestor de ventanas de Android. Verifica los tres animales, la conservación de las opciones y del token, el desplazamiento del área táctil respecto al sprite, la posición de la nube, el movimiento directo y la desconexión. Falta medir el servicio sobre el lanzador con la actividad habitual del usuario.
- Las muestras y la APK debug se guardan en `artifacts/`, excluido de Git. [Captura de las historias diurnas](../../artifacts/validacion-fase5/cpu/historias.png). La fase sigue abierta para sesiones de batería sin cable y convivencia. Para comparar futuras versiones hay que mantener la misma hora de la escena, método de dibujo y estado de conexión de la ventana.
