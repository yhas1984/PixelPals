# Fase 1.1 · Correcciones visuales de Yuki, Menta y Tela

La [auditoría inicial](FASE-1-RECURSOS-YUKI-MENTA-TELA.md) encontró inversiones de tamaño, recortes en los dibujos y 336 muestras de cuidados fuera de ventana. Tras las correcciones, las tres mascotas bebé son menores en las poses comparadas y las 9.072 muestras quedan dentro del encuadre.

## Comparación visual

[Antes](../../artifacts/cuarta-tanda/recursos/oneplus-fourth-stages.png) · [Después](../../artifacts/cuarta-tanda/fase-1.1/oneplus-fourth-stages.png) · [Habitaciones de Inicio](../../artifacts/cuarta-tanda/fase-1.1/oneplus-fourth-rooms.png) · [Mediciones](../../artifacts/cuarta-tanda/fase-1.1/oneplus-fourth-poses.csv)

Alturas visibles en px, bebé / adulto. Se mantuvo la misma base de comparación de 208 px en Inicio y 192 px en escritorio. El sueño mide el cuerpo sin la cama. La primera postura de Tela en Inicio corresponde al desplazamiento en la red.

| Mascota | Inicio | Paseo | Descanso en Inicio | Escritorio | Sueño en escritorio |
|---|---:|---:|---:|---:|---:|
| Yuki | 123 / 165 | 115 / 150 | 116 / 151 | 121 / 156 | 107 / 139 |
| Menta | 116 / 166 | 60 / 79 | 93 / 108 | 106 / 146 | 86 / 99 |
| Tela | 53 / 68 | 54 / 69 | 47 / 68 | 52 / 66 | 42 / 58 |

[PetArtworkScale](../../app/src/main/java/com/pixelpals/app/core/motion/PetArtworkScale.kt) mantiene la calibración adulta y aplica factores bebé de 0,74 para Yuki, 0,76 para Menta y 0,61 para Tela. Tela conserva el factor de especie 0,60. La escala es constante durante la marcha. [HomeLocomotion](../../app/src/main/java/com/pixelpals/app/feature/home/HomeLocomotion.kt) decodifica a resolución completa las celdas de 256 px de Yuki y Menta para evitar ampliar una copia de 128 px. Este cambio puede ocupar unos 3 MiB adicionales por hoja activa de 1024 × 1024 en ARGB_8888.

## Reparaciones por mascota

- **Yuki** · [Bebé](../../artifacts/cuarta-tanda/fase-1.1/oneplus-fourth-yuki-baby.png) · [Adulto](../../artifacts/cuarta-tanda/fase-1.1/oneplus-fourth-yuki-adult.png) · [Calor en ambas etapas](../../artifacts/cuarta-tanda/fase-1.1/oneplus-fourth-heat.png). Al parpadear, la desviación horizontal de la silueta bebé bajó de 29,5 a 0,5 px. Se alineó el tronco, se limpió el halo de las ramas y se utilizaron tres zonas de una [tira restaurada](../../tools/companion/sources/fourth-group/thermal-strip.png) para [completar el pompón y los bordes de nieve](../../artifacts/cuarta-tanda/fase-1.1/snow.png). [YukiMeltArt](../../app/src/main/java/com/pixelpals/app/feature/care/YukiMeltArt.kt) resuelve la hoja por etapa. [CareStageView](../../app/src/main/java/com/pixelpals/app/feature/care/CareStageView.kt) descarta cargas antiguas al cambiar de mascota o crecer. Se conservaron los gestos de calor propios del bebé.
- **Menta** · [Bebé](../../artifacts/cuarta-tanda/fase-1.1/oneplus-fourth-menta-baby.png) · [Adulta](../../artifacts/cuarta-tanda/fase-1.1/oneplus-fourth-menta-adult.png). La limpieza se limita al borde neutro conectado a la transparencia. El porcentaje de borde duro claro de la hoja de movimiento pasó de 58,3 % a 0,13 % en bebé y de 89,4 % a 0,17 % en adulta. Se conservan las zonas claras interiores, incluidos ojos y marcas. El cuenco y la base de la piedra ya salen separados de la hoja original.
- **Tela** · [Bebé](../../artifacts/cuarta-tanda/fase-1.1/oneplus-fourth-tela-baby.png) · [Adulta](../../artifacts/cuarta-tanda/fase-1.1/oneplus-fourth-tela-adult.png). Se recuperó la [punta de la pata en la pose 15](../../artifacts/cuarta-tanda/fase-1.1/climb.png) de la [fuente original](../../tools/tela/pipeline/raw/04_wall_climb.png). El dibujo empieza ahora en la fila 36 en vez de la 48, con el apoyo inferior intacto. Se aplicó a las hojas de movimiento principal y debug y a la extendida de descanso. Se mantuvo la revisión histórica del generador original por separado.

## Objetos y cuidados

[Objetos completos](../../artifacts/cuarta-tanda/fase-1.1/oneplus-fourth-objects.png) · [24 posturas de comida](../../artifacts/cuarta-tanda/fase-1.1/oneplus-fourth-feeding.png) · [Cuidados](../../artifacts/cuarta-tanda/fase-1.1/oneplus-fourth-panels.png) · [Límites en cian](../../artifacts/cuarta-tanda/fase-1.1/oneplus-fourth-bounds.png)

Se reexportaron diez objetos con divisiones independientes por fila. Los [cortes](../../artifacts/cuarta-tanda/fase-1.1/seams.csv) pasan por zonas transparentes. Se corrigieron los cuatro puntos de la boca para cada bebé y se colocó el borde superior del cuenco a la altura de la boca. [SpeciesCareRenderer](../../app/src/main/java/com/pixelpals/app/feature/care/SpeciesCareRenderer.kt) limita la base de las camas de Yuki y Menta y reserva espacio al impacto de la bola de nieve. Se mantuvo la ventana táctil.

| Desbordamientos en la muestra | Antes | Después |
|---|---:|---:|
| Camas de Yuki y Menta | 328 | 0 |
| Partículas de Yuki sin objeto 3D | 8 | 0 |

## Comprobaciones y reproducción

- [Compilación y pruebas JVM](../../artifacts/cuarta-tanda/fase-1.1/build.txt) con Gradle 8.13. Pasaron 661 pruebas debug y 650 release. Se compiló la aplicación debug y su APK de instrumentación en la copia aislada de QA, identificada como 2.7.19-debug (54), con las fuentes actualizadas del repositorio basado en e31cd97.
- [Prueba visual](../../artifacts/cuarta-tanda/fase-1.1/oneplus.txt) en un OnePlus NE2213 API 36. [FourthGroupArtworkTest](../../app/src/androidTest/java/com/pixelpals/app/feature/home/FourthGroupArtworkTest.kt) compara ambas etapas, comprueba los límites y genera 13 láminas, 324 medidas de poses y [9.072 muestras de cuidados](../../artifacts/cuarta-tanda/fase-1.1/oneplus-fourth-care.csv). Son seis variantes, tres ventanas, seis acciones, dos modos de movimiento, con y sin objetos 3D, en 21 instantes. Se verificaron los renderizadores Android en lienzos controlados. La superposición sobre el lanzador real queda para la sesión de convivencia.
- [36 pruebas instrumentadas adicionales](../../artifacts/cuarta-tanda/fase-1.1/regresion.txt) de movimiento, interacción, calor y descanso superadas, incluidas las dos de ScheduledSleepSpeciesSizeTest. Se retiraron los dos paquetes temporales. La selección cubre esta fase y deja pendiente la batería instrumentada completa.
- [Inventario](../../artifacts/cuarta-tanda/fase-1.1/inventory.txt) con 85/85 coincidencias en el APK debug. Ninguna de las 291 celdas activas toca borde. Persisten tres contactos en la hoja histórica inactiva tela_sheet_v1. La [auditoría](../../tools/companion/audit_fourth_group.py) comprueba las divisiones, el contorno de Menta, el cuenco y los cortes planos. Las evidencias de artifacts son locales.

Para regenerar los recursos desde la raíz con JDK 17 e ImageMagick 7, usar una copia independiente de app/src de e31cd97 como entrada. El empaquetado vuelve a escribir los recursos de estas tres mascotas. La corrección de la pata se aplica después del atlas histórico de Tela.

```bash
java -Djava.awt.headless=true tools/companion/PackFourthGroup.java /ruta/a/e31cd97/app/src
bash tools/companion/fourth_group_objects.sh
python3 -B tools/companion/audit_fourth_group.py
```
