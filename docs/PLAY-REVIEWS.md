# Valoraciones de PixelPals

## Cómo interpretar un aviso que no aparece

En una compilación con este cambio, mantener pulsado **Ajustes → Valorar PixelPals** abre el diagnóstico local en español o inglés. Una pulsación breve abre la ficha de Google Play y, si falta la aplicación de la tienda, intenta abrirla en el navegador. La consulta del diagnóstico no solicita una reseña.

La pantalla indica los días y sesiones, el número de intentos, la última comprobación y el resultado más reciente disponible. Las versiones anteriores solo conservaban los contadores y la fecha del intento. Una solicitud completada puede terminar sin mostrar el formulario. La API tampoco revela si hubo reseña. [Documentación de la API de Google Play](https://developer.android.com/guide/playcore/in-app-review/kotlin-java).

## Cuándo se solicita

- Se requieren 12 horas desde la primera sesión o adopción conocida, 3 sesiones de la actividad principal en al menos 2 días locales y 8 puntos de vínculo con la mascota del evento. Se cuenta otra sesión cuando han pasado 30 minutos desde el comienzo de la última contabilizada. Tener la mascota en el escritorio no abre sesiones de la actividad principal.
- Hay un único momento pendiente por instalación, válido hasta 72 horas. Puede proceder de cuidados completados, racha, recuerdos, hitos de vínculo, respuesta a un ritual, evolución confirmada, tesoro, decoración o recompensa de expedición. Un toque del escritorio que aumenta el vínculo también cuenta. Las animaciones espontáneas y las compras no generan solicitudes.
- Inicio o Aventuras deben estar activos y tener el foco. Se aplaza durante cuidados, edición, introducción, diálogos, consentimiento, apertura de anuncios y durante 30 segundos tras cerrar un anuncio de apertura. Si la espera breve termina, se vuelve a evaluar al regresar, recuperar el foco, cambiar de pantalla o registrar otro momento.
- Se permiten hasta 3 intentos locales por instalación, separados al menos 30 días. Las actualizaciones mantienen el contador existente. Se necesita un momento vigente al finalizar la pausa. El intervalo es una decisión de PixelPals y es independiente de la [cuota de Google Play](https://developer.android.com/guide/playcore/in-app-review).
- Mientras Play prepara la solicitud se reserva el turno en memoria. Si la actividad pierde el foco o el momento cambia, se descarta la reserva. Al lanzar el flujo se persiste el intento. Un error revierte el contador y deja pendiente el momento. Solo se consume el mismo evento tras completarse la tarea, o se descarta si ha caducado o es inválido.
- Debug utiliza el simulador oficial con contador separado. **Simular API** solo prueba la llamada de prueba sin gastar intentos ni borrar el evento. El diagnóstico no recoge cuentas, estrellas ni texto de reseñas.

## Verificación

Las pruebas de política son `ReviewPromptPolicyTest`. Las de dispositivo son `PendingReviewMomentStoreTest`, `PlayReviewLauncherTest`, `AdventuresEventPersistenceTest` y `ReviewJourneyTest`. Ejecutarlas en una instalación desechable porque usan preferencias sintéticas. La última exige el identificador de pruebas `com.pixelpals.app.backupqareview`. Usa un cuidado con origen escritorio en el coordinador real, datos locales de tres días, Inicio, Tienda, un diálogo, un cuidado de habitación y Ajustes. No requiere permiso de superposición.

Para validar la tarjeta real, la cuenta principal seleccionada en Google Play debe pertenecer al canal interno, haber descargado la versión de prueba y no tener una reseña previa. Verificar los requisitos locales y realizar un cuidado. Comparar el diagnóstico con la observación directa del formulario sin enviar una reseña. En el canal interno Google no aplica su cuota de visualización. [Guía oficial de pruebas](https://developer.android.com/guide/playcore/in-app-review/test).
