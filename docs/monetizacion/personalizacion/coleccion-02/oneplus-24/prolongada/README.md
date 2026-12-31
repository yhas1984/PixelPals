# Validación prolongada de los 24 looks en el OnePlus

[La validación posterior completó las cuatro vueltas](../fluidez/README.md). Aquí se conservan los primeros recorridos interrumpidos.

**31 de diciembre de 2026 · Resultado parcial.** Los 24 looks se mostraron con la edad y el atlas esperados en Inicio y en la ventana real del escritorio. Las 96 variantes completaron al menos una visita. Quedan pendientes cuatro vueltas seguidas en un mismo proceso y el control de liberación final de todos los looks. Se observaron retrasos de fotogramas suficientes para priorizar una revisión de fluidez.

[Abrir el panel de 96 variantes](index.html) · [Resultados de la sesión más larga](interrumpida/README.md) · [Datos por visita](interrumpida/preview/recorridos.csv) · [Detalles por edad y superficie](interrumpida/preview/edades.csv)

## Resultados

La referencia equilibrada es la primera vuelta completa de la sesión de 146 visitas. Las cifras de cada fila incluyen ambos conjuntos de cada mascota en las dos edades. La segunda vuelta quedó interrumpida y se usa solo para comprobar repeticiones.

| Medida en la primera vuelta | Inicio | Escritorio real |
|---|---:|---:|
| Visitas de al menos 9 s | 48 | 48 |
| PSS mediana / máxima | 176,4 / 190,1 MiB | 170,0 / 177,9 MiB |
| CPU del proceso en % de un núcleo | 50,4 % | 45,4 % |
| Corriente parcial de CPU estimada | 24,7 mA | 26,6 mA |
| Tiempo de CPU cubierto por los contadores | 94,6 % | 92,6 % |
| Dibujos por segundo | 34,8 | 41,1 |
| p95 del tiempo de procesamiento de la app | 16,0 ms | 19,5 ms |
| Marcas de retraso de aplicación | 51,5 % | 55,8 % |
| Marcas de retraso del compositor | 54,5 % | 59,8 % |
| Intervalo máximo entre dibujos | 86,7 ms | 98,8 ms |

- **Memoria.** Corgi Explorador bebé fue el primer caso de las tres sesiones. En dos arranques llegó a 197,38 y 197,21 MiB en Inicio. Para aislar el coste del traje hay que repetirlo con la app ya caliente. En la sesión más larga, el máximo fue 190,66 MiB con Tela Costurera adulta en Inicio. La mediana de la diferencia de PSS entre visitas a las mismas 50 variantes fue +1,19 MiB. No se puede descartar una retención progresiva con estos datos.
- **Estabilidad.** Las tres sesiones terminaron con un fallo del test asociado a pérdida de foco o espera de Inicio. En los tramos válidos no se detectó una caída del proceso, OOM, duplicación de ventanas ni pérdida del atlas. El [piloto breve con Corgi Bombero](otros-intentos/piloto.csv) sí alcanzó la liberación tras GC sin vistas ni atlas antiguos observados. Ese control solo cubre un look.
- **Fluidez.** Ningún intervalo dentro de las 183 visitas completas superó 110 ms. Sí hubo plazos incumplidos. Tela Relojera adulta en Inicio registró p95 de 20,1 ms en sus dos visitas y marcas de aplicación en el 97,1 % y el 94,1 % de los registros respectivos. En el escritorio, Corgi Explorador bebé registró p95 de 21,4, 24,0 y 23,2 ms en tres procesos. El siguiente diagnóstico debería comparar estos casos con la misma mascota sin traje y variar qué look abre la app.
- **Consumo.** Las tres sesiones registraron estado térmico 0 en las visitas completas. La temperatura de batería observada por visita osciló entre 24,7 y 30,8 °C. En la sesión de referencia se pudieron atribuir 9,48 mAh de CPU durante 1.346,2 s de medición energética. El dispositivo estaba conectado por USB y su batería está deteriorada. Para medir autonomía se necesita una fuente de corriente fiable o un teléfono con batería en buen estado.

## Registro de sesiones

La suma de los intervalos observados es **27 min 58,49 s** en tres procesos independientes, con 183 visitas completas y 732 muestras activas de memoria. Se excluyen piloto, cambios de vista, pausas, muestras incompletas y tiempo sin lanzador. No se suman los procesos para estimar la retención. Las horas son locales del OnePlus.

| Inicio y proceso | Visitas válidas | Motivo de fin |
|---|---:|---|
| [09:32:09 · 29275](otros-intentos/full/recorridos.csv) | 11 | [Otra actividad en primer plano](otros-intentos/full/results.log) al pasar de Inicio al escritorio con Lumi Guardián Astral adulto. |
| [09:36:53 · 32464](interrumpida/preview/recorridos.csv) | 146 | [Inicio perdió el foco](interrumpida/mediciones/results.log) durante Tela Costurera bebé. La primera vuelta duró 16 min 15 s hasta su control natural y la última visita completa terminó a los 24 min 41 s del inicio. |
| [10:23:58 · 9179](otros-intentos/endurance/recorridos.csv) | 26 | [Pausa recuperada](otros-intentos/endurance/looks-pauses.csv) durante Taro Jardinero adulto. Al abrir Bloop Ilusionista adulto Android pausó la actividad a los 282 ms y el test [agotó la espera](otros-intentos/endurance/results.log). Bloop adulto sí pasó en ambas vistas en la sesión anterior. |

En la tercera sesión se comprobó la reanudación tras una interrupción de 11 min 26 s. El registro de Android mostró creación de la actividad a las 10:40:00.865, pausa a las 10:40:01.147 y parada a las 10:40:01.831. El test esperaba que se cargara la escena. El último ajuste distingue una actividad detenida por otra app antes del primer fotograma de un fallo de carga con PixelPals en primer plano. Esta última variante del medidor [compiló](otros-intentos/compilacion-final.sha256) y se instaló, pero el lanzador siguió ocupado. No se pudo verificar la nueva rama en ejecución. No se pulsó Inicio para forzar la vuelta al lanzador.

La copia temporal y su paquete de instrumentación se desinstalaron. Se verificó la ausencia del paquete temporal, la presencia de las versiones habitual y debug, el permiso de superposición de debug y la [misma huella del APK debug antes y después](otros-intentos/debug.txt). Las pruebas de equipamiento y crecimiento se ejecutaron exclusivamente en la copia temporal. Las huellas de los APK de prueba están disponibles para las [dos primeras sesiones](otros-intentos/primera-prueba.sha256) y la [variante que reanuda](otros-intentos/con-pausas.sha256). No se cambió código de producción.

## Método y límites

- OnePlus NE2213, Android 16, PixelPals 2.7.32-debug (67). La prueba usa el paquete temporal `com.pixelpals.app.backupqacollection2`. Se cotejaron 1.086 entradas de `assets/looks` con el APK debug habitual, incluidos los dos recursos comunes. Coincidieron byte a byte, al igual que los 463 archivos de Kotlin y Java de `main`, 249 recursos de `main` y 19 fuentes de `debug`. La compilación de pruebas usa la copia local de ViewPager2 1.1.0-beta02. Las medidas incluyen el coste de instrumentación y de una build debug.
- [LooksSoakTest](../../../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/LooksSoakTest.kt) equipa el look, fija la etapa y comprueba la mascota, el atlas de movimiento, la visibilidad y la aceleración por hardware. Primero activa Inicio con el servicio oculto y luego verifica la ventana real `TYPE_APPLICATION_OVERLAY` sobre el lanzador. Al terminar el par detiene el servicio y comprueba que la ventana desaparece. Se desactivaron descanso programado y movimiento reducido. Se midió animación autónoma, sin auras equipadas, sin grabar pantalla y sin gestos manuales.
- Un caso equivale a un look, una edad y una superficie. En estas sesiones, cuatro muestras por visita, espaciadas 2,25 s, miden memoria del proceso, no el peso individual de la prenda. El plan completo recorre las 48 parejas de look y edad en orden directo, inverso, inverso y directo, siempre con Inicio antes del escritorio. Se registran 96 visitas por vuelta. El diseño no aísla el posible coste de abrir primero Inicio.
- La PSS reparte la memoria compartida. El heap nativo asignado, los bitmaps de movimiento y la categoría gráfica de Android son indicadores complementarios. Se solapan y no se suman. El máximo de estas muestras puede omitir picos más breves. En cada cierre se esperan 1,5 s sin solicitar recolección. Solo al terminar las cuatro vueltas se solicitan dos recolecciones para revisar vistas y atlas antiguos mediante referencias débiles.
- [LookWindowMetrics](../../../../../../app/src/androidTest/java/com/pixelpals/app/feature/store/LookWindowMetrics.kt) recoge registros de la superficie mediante [SurfaceControl.JankData](https://developer.android.com/reference/android/view/SurfaceControl.JankData). Las marcas de aplicación, compositor y otros componentes son bits combinables. Un mismo registro puede aparecer en ambas columnas. Los porcentajes se calculan sobre callbacks únicos por ventana y sincronización. No equivalen a fotogramas perdidos ni a una estimación de tirones visibles. El p95 de procesamiento se calcula sobre tiempos válidos. El presupuesto observado fue de 11,67 ms.
- El intervalo entre dibujos se mide dentro de cada visita con `OnDrawListener`. Excluye la apertura y el cierre. Los dibujos y los callbacks tienen límites temporales y cobertura distintos. [Inicio](../../../../../../app/src/main/java/com/pixelpals/app/feature/home/HomeSceneView.kt) y [escritorio](../../../../../../app/src/main/java/com/pixelpals/app/feature/overlay/behavior/PetFramePacingPolicy.kt) ajustan la cadencia a la actividad. En reposo el escritorio puede espaciar dibujos 83 ms. Se cuentan los huecos mayores de 110 y 250 ms para localizar parones, sin convertir esos cortes en una garantía de fluidez.
- Los porcentajes de CPU expresan tiempo del proceso respecto a un núcleo. Para estimar la parte atribuible a la CPU se cruzan los contadores de tiempo por frecuencia de los hilos presentes al inicio y final de cada visita con el [perfil de potencia de Android](https://source.android.com/docs/core/power/values) del propio dispositivo. Se acumulan los segundos de cada frecuencia multiplicados por sus mA y se divide entre 3.600 para obtener mAh. La cobertura compara los segundos atribuidos con el tiempo total de CPU del proceso en la ventana energética, que incluye la última lectura de memoria. El cálculo excluye los cambios entre visitas, la pantalla, la GPU, la radio, el sistema y los hilos sin contador comparable. No se corrige al alza el tiempo que falta.
- El USB estuvo conectado. El desgaste conocido de la batería, los contadores de corriente y energía sin datos útiles y la alimentación externa impiden convertir estas cifras en descarga por hora o autonomía del móvil. La batería y el estado térmico se consultaron por separado.

## Reproducción

La prueba está restringida a la copia aislada de QA y a Android 16 o posterior. Se necesita el lanzador del OnePlus disponible y permiso de superposición solo en esa copia. El script comprueba dispositivo, paquete y marcador de instalación. Para repetir en condiciones comparables se conserva el intervalo de 2.250 ms. El segundo comando se ejecuta cuando termina la instrumentación, con el nombre de la carpeta que imprime el primero. Antes de retirar la copia hay que conservar los datos extraídos.

```bash
bash tools/coleccion_02/oneplus.sh long-start
bash tools/coleccion_02/oneplus.sh long-pull "$nombre_de_carpeta"
python3 tools/coleccion_02/long_run.py "build/coleccion-02/android/$nombre_de_carpeta" /tmp/pixelpals-resumen
```

[El analizador](../../../../../../tools/coleccion_02/long_run.py) cruza visitas, muestras, callbacks y CPU. La comprobación completa exige un único PID, cuatro vueltas en el orden previsto, los cuatro cierres naturales, la lectura final tras GC y el resultado satisfactorio del test. El modo `--preview` únicamente analiza el prefijo completo de una sesión y separa su salida en la carpeta `preview`. El analizador admite CSV originales o comprimidos con gzip.
