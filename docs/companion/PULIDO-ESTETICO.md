# Pulido estético de las doce mascotas

[Galería local con comparativas](../../artifacts/pulido-estetico/index.html) · [Mediciones](../../artifacts/pulido-estetico/roster.csv) · [Pruebas Android](../../artifacts/pulido-estetico/instrumentacion.csv)

## Qué cambia

- **Inicio.** La sombra de contacto se adapta a la escala de la mascota y al apoyo de las patas. Se ensancha en reposo y se atenúa con la elevación. Se mantienen las excepciones para Bloop, la telaraña, los saltos con ovillo y las plataformas elevadas de Ginger. Los objetos vectoriales comparten el degradado. Las ilustraciones que ya incluyen sombra se conservan.
- **Escritorio.** Las reacciones breves y los símbolos de tesoro reciben un fondo con borde en la esquina. La nube blanca tiene un fondo azulado y el texto corto se dibuja oscuro. Los mensajes largos mantienen el formato anterior. La zona táctil conserva sus dimensiones.
- **Sueño programado.** Al entrar en reposo, el escritorio carga la ilustración de la cama seleccionada en Inicio o la inicial de cada especie. Observa los cambios de mobiliario y conserva el dibujo vectorial de reserva. La cama mantiene su orientación cuando se gira la mascota. Diablillo conserva su descanso envuelto en las alas.
- **Nubes de sueño.** El encuadre del escritorio reserva el alto y el ancho completos de la ilustración y el recorrido vertical. Al faltar espacio por encima de la mascota, la nube se reduce y se acerca a la esquina para despejar la cabeza.
- **Molinillo de Taro.** Las aspas de la versión vectorial usan un pivote más bajo y un radio menor para que las puntas no salgan de la bandeja durante el giro.

Se reutilizaron las ilustraciones existentes. Los cambios se concentran en `HomeSceneView`, `HomeScenePainter`, `ContactShadow`, `PetView`, `ScheduledPetSleep` y `PetDreamPainter`.

## Cómo se revisó

Se usó una copia aislada de pruebas en un emulador Android 13 (API 33). Las láminas combinan dibujos de las vistas Android sobre lienzos de prueba. En cada grupo aparecen las dos edades de cada especie, con la misma cámara para comparar sus tamaños.

| Comprobación | Evidencia y criterio |
| --- | --- |
| Inicio y escritorio | `RosterProportionTest` muestra las 24 combinaciones de mascota y edad a las 14 h y a las 22 h. La vista nocturna incluye cama y juguete. El escritorio usa fondos oscuro y claro y una ventana calculada con `overlayWindowSize` para un tamaño de referencia de 192 px. |
| Proporciones | Siete poses por edad y mascota. Las 168 mediciones coinciden con la referencia previa. En las 84 parejas el área opaca del bebé es entre el 42,1 % y el 81,6 % de la del adulto. Ninguna silueta medida alcanza el borde con alfa de 128 o más. |
| Reacciones | Se compara la pose de partida con ojos, moneda, nube y signo de exclamación. La prueba detecta píxeles cambiados en el borde y sobre píxeles corporales con alfa de 128 o más. |
| Objetos | Se examinan los 36 recursos iniciales de comida, juego y descanso. `SharedPropArtworkTest` comprueba además el molinillo de reserva cada 5° durante una vuelta entera. |
| Descanso | `CompanionContinuitySoakTest` repite diez ciclos por mascota y edad alternando orientación y movimiento reducido. `PetDreamRenderingTest` recorre las tres nubes, cuatro tamaños de ventana y ambos extremos del desplazamiento. `QuietRenderingTest` usa un reloj simulado para la noche. |

La referencia inicial detectó el recorte del molinillo vectorial. Los dos paneles de objetos se generaron después de separar la validación de ilustraciones y la del molinillo. Las capturas previas de día y noche tienen dos columnas por edad. La tercera columna de la revisión actual añade el sueño de escritorio.

## Resultado de las pruebas

La compilación de la aplicación de prueba y de su APK instrumentado terminó correctamente. Pasaron [698 pruebas JVM de debug](../../artifacts/pulido-estetico/jvm-debug.csv) y [687 de release](../../artifacts/pulido-estetico/jvm-release.csv). En Android se ejecutaron 89 pruebas dirigidas de 21 clases en procesos separados. Tras el último ajuste de la nube se ejecutaron 31 de ellas, incluidas las capturas, el sueño, los cuidados y las transiciones. Se conserva el último resultado de cada clase, sin sumar las repeticiones.

## Límites

Las evidencias locales están en `artifacts/pulido-estetico/`, directorio excluido de Git. La muestra sirve para detectar cambios en las poses y ventanas indicadas. Quedan fuera otros fondos de pantalla, densidades, combinaciones de accesorios y fotogramas intermedios. Conviene revisar especialmente el contraste del contorno blanco de Ángel y Bloop sobre fondos muy claros en el lanzador real.
