# Lumi Guardián Astral · Fase 2

[Vídeo de 14,4 s](lumi-astral.mp4) · [Atlas bebé](arte-bebe.png) · [Atlas adulto](arte-adulto.png) · [Mediciones](medidas.csv) · [Instrucciones de arte](prompts.md)

![Lumi bebé y adulto en tres momentos de la secuencia](previa.png)

La película compara la escala de bebé a la izquierda y la de adulto a la derecha. La fila clara reproduce el ritmo de Inicio y la oscura el del escritorio. Es una simulación local con fondos de contraste y brillo de prueba. Los archivos quedan fuera del APK.

## Qué mirar en el vídeo

| Secuencia | Inicio | Escritorio | Observación |
|---|---|---|---|
| Marcha de ida | 0–2,52 s | 0–2,52 s | Se reordenaron los apoyos para alternar extensión y flexión. En bebé se retiró una pulsera trasera y se recuperó la pata delantera oculta bajo el pecho. En ambos se ve el borde violeta sobre las caderas. |
| Giro | 2,52–2,88 s | 2,52–4,20 s | La capa abre por los dos lados. La cola pasa por detrás del cuerpo y reaparece al otro lado. El centro frontal oculta también el brillo. |
| Regreso y pausa | 2,88–4,54 s | 4,20–5,86 s | Se prueban las ocho poses en sentido inverso de desplazamiento, conservando el orden del ciclo. |
| Descanso | 4,54–10,94 s | 5,86–12,26 s | Flexiona las patas, apoya el hocico y recoge la cola. En el adulto, el primer descenso del orbe de 154 px se sustituyó por dos pasos de 82 y 55 px, sin rebote al final. |
| Despertar | 10,94–12,14 s | 12,26–13,06 s | Vuelve sobre los mismos dibujos, primero libera la cola y luego extiende las patas. |

## Formato y límites de la prueba

Cada hoja contiene 16 celdas de 384 × 384 px con pivote (192, 368). Se normalizó el alfa y se encajó cada dibujo sin deformarlo. La escala de bebé es 0,76. El generador integrado produjo los dibujos y las correcciones de vestuario.

| Índices en la hoja | Uso propuesto |
|---|---|
| 0–7 | Marcha hacia la derecha, con espejo para volver. |
| 8–10 | Perfil izquierdo, tres cuartos y frente. Para girar hacia la izquierda se usan 8 y 9 reflejados, 10, 9 y 8. |
| 11–15 | Somnolencia, flexión, tumbado, cola a media altura y postura recogida. La última imagen cubre M34 y M35. |

Se han revisado secuencias de fotogramas del vídeo y las láminas sobre fondos de contraste. Las 32 celdas tienen márgenes de al menos 16 px con alfa superior a 12/255 y ningún píxel visible en los bordes. El extremo inferior exclusivo es 368 en todas. Puede corresponder a la cola al dormir. Durante la marcha, el orbe se mueve menos de 10 px de un dibujo al siguiente, incluido el cierre del ciclo.

La [prueba JVM](../../../../tools/lumi_astral/Review.kt) usa HomeGait, GroundGait y PetArtworkScale del proyecto. Lee de ambas especificaciones la duración del giro de escritorio y el sueño. La distancia y la velocidad del recorrido son de prueba. Se usan 238 px como tamaño de referencia de escritorio. Las poses intermedias se reparten dentro del tiempo del clip. El halo de prueba sigue la zona turquesa de la cola y se oculta en la vista frontal.

**Pendiente de integración.** La hoja es específica del probador artístico. El giro de cinco dibujos y los pasos del descanso requieren una correspondencia propia con los cuatro fotogramas de cada clip original. El centro del orbe difiere hasta 23 px de [LumiOrb](../../../../app/src/main/java/com/pixelpals/app/core/visuals/LumiOrb.kt) en la marcha. Usar las coordenadas del look para los efectos y las interacciones. Los cambios de dibujo son discretos, especialmente al recoger la cola. Queda comprobar en Android el deslizamiento de las patas a distintas velocidades, la respiración, los efectos reales y las interrupciones del descanso. No se ha ejecutado en el OnePlus.

## Reproducir la validación

Desde la raíz, con JDK, la distribución local de Gradle 8.13 y FFmpeg con libx264 disponibles, ejecutar

```sh
bash tools/lumi_astral/revisar.sh
diff docs/companion/lumi-guardian-astral/fase2/medidas.csv build/lumi-astral-review/fase2/validacion/medidas.csv
```

La prueba genera el vídeo de 720 fotogramas, la portada y el CSV en build. Verifica los bordes, la base, la trayectoria del orbe y la cobertura de 26 combinaciones de dibujo y orientación por edad y superficie. El CSV usa coordenadas locales anteriores al espejo. La última columna compara posiciones con la referencia base de la misma ranura, sin equivalencia anatómica exacta tras reordenar las zancadas. Las celdas vacías indican oclusión o falta de una referencia equivalente.
