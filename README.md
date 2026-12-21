# SuVaZu Flotante · Versión 0.7

Aplicación Android nativa sin conexión a Internet.

## Controles
- Hora (HH:mm) y batería arriba; asidero para mover y menú para mostrar u ocultar herramientas.
- Dos cronómetros independientes, con iniciar/pausar y reiniciar.
- Dos temporizadores. Toca el tiempo o el engrane para abrir el teclado numérico. Introduce horas, minutos y segundos de derecha a izquierda (ejemplo: 1500 = 00:15:00). Aceptar guarda el tiempo como ajuste para próximas veces. ▶/Ⅱ inicia/pausa; ↺ vuelve al tiempo guardado.
- Los temporizadores siguen corriendo aunque se oculten mientras el servicio esté activo. Al cerrar expresamente la aplicación se pausan; el tiempo configurado y el restante se conservan.
- Batería: avisos al bajar a 30%, 20%, 10% y 5%; si se salta un nivel se anuncia el más crítico. Cada nivel se rearma al cargar por encima. Un aviso de batería más crítico reemplaza el anterior.
- Las alarmas de temporizador y batería usan sonido y vibración repetidos hasta pulsar Detener alarma, desde el panel o la notificación permanente. Si hay varias alarmas simultáneas, el botón reconoce todas las alertas que se muestran.
- El teléfono puede limitar sonido/vibración por ajustes del sistema o detener el servicio; no se garantiza supervisión con la app cerrada.
- Botón Cerrar aplicación en el menú flotante: cierra el panel y su notificación, silencia alarmas y pausa los temporizadores.
- WA y WB: entra en Permisos → Avisos de WhatsApp y WB y concede el acceso a notificaciones. Los iconos parpadean suavemente mientras existan notificaciones activas, no necesariamente mensajes sin leer. El contador representa notificaciones, no mensajes. Toca el icono para abrir la aplicación correspondiente. No se consulta ni guarda el texto de mensajes; solo el paquete y la presencia de avisos.

El acceso a notificaciones permite al sistema entregar las notificaciones de otras apps al servicio: el código ignora los paquetes distintos de WhatsApp y WhatsApp Business. No hay permiso de Internet.
Mientras haya un temporizador activo o una alarma, el servicio mantiene despierta la CPU para poder avisar con la pantalla apagada; se libera al pausar o detener.

## APK
En GitHub Actions ejecuta **Crear APK SuVaZu Flotante** o espera la compilación al publicar en main. Descarga **SuVaZu-Flotante-v0.7-APK** desde Artifacts, extrae el ZIP e instala SuVaZu-Flotante-v0.7.apk. Android 8.0+; autoriza Mostrar sobre otras aplicaciones. Si Android restringe el acceso a notificaciones de un APK instalado externamente, revisa la sección de información de esta app y habilita el ajuste solo si confías en ella.

APK de prueba, compilado en modo debug. La firma puede cambiar entre ejecuciones; si Android no admite la actualización, desinstalar la versión anterior borra los valores locales. No se ha probado en un dispositivo físico.

## Herramientas
- Doble toque en los seis puntos: queda únicamente el asidero, que se puede mover o volver a expandir. En modo oculto parpadea en verde ante avisos WA/WB y en rojo ante alarma. Los temporizadores siguen funcionando.
- Menú de seis herramientas con submenús para los dos cronómetros y dos contadores/temporizadores. Lámpara: necesita el permiso de cámara, usa solo el flash, se apaga al cerrar el panel si fue encendida por él. Puede estar indisponible si otra aplicación usa la cámara.
- Calculadora ampliada (350 dp, limitada al ancho disponible), resultado verde grande, teclas de 56 dp. Copia el resultado o agrega un importe a una nota de texto. Al cerrarla, se restaura el ancho normal.
- Ajustes: permiso y conexión WA/WB, recuentos, reconexión manual y automática, prueba visual de ocho segundos (simulada) y selección de los cuatro niveles de batería.
- El indicador usa las notificaciones activas de ambos paquetes y agrupa resúmenes, sin leer contenido. Puede incluir otros avisos aparte de los mensajes. Si no aparece, comprobar estado de conexión y recuentos en Ajustes. No está garantizado que MIUI mantenga el servicio conectado.
- La aplicación no usa Internet y guarda las notas en el dispositivo. Las notas no se sincronizan entre dispositivos.

## Notas rápidas 0.7
- Notas de texto libre: copia texto de cualquier aplicación y pulsa Pegar. Se conservan los saltos de línea y se añade el texto si ya hay una nota. Editar permite corregir, insertar o borrar texto. Listo vuelve a lectura. El pegado solicita temporalmente el foco a Android; si no se permite, mantén pulsado el campo y selecciona Pegar.
- Varias notas: ‹ / ›, +, copiar, tamaño de letra A− / A＋, guardado automático y borrado confirmado. Pegar activa la nota sin desactivar las anteriores. Activar fija cada nota por separado y ✓ Activa permite desactivarla.
- Al minimizar aparecen el asidero y un icono amarillo numerado por cada nota activa. Toca uno para leer la nota o cambiar a otra; repite el toque o pulsa ✕ para ocultarla. Si no caben todos los iconos, desliza la fila horizontalmente. Los temporizadores siguen corriendo.
- Los datos estructurados de 0.5 se convierten en texto si se conserva la instalación y sus datos. Desinstalar la versión anterior borra las notas guardadas, así que copia el texto importante primero. No se lee el portapapeles automáticamente.


## Pantalla principal 0.7
- Inicio oscuro, estado real del servicio y un único botón Activar / Desactivar aplicación.
- Permisos en un solo apartado: superposición (necesario), notificaciones de la app (recomendado), acceso a avisos de WA/WB y cámara para lámpara (opcionales). Cada fila indica su estado real y abre la autorización correspondiente de Android.
- Las notas activas se guardan individualmente; si permanecen los datos de la 0.6, la nota previamente activa se conserva. Si es necesario desinstalar por una firma distinta, se borrarán los datos locales.
