# SuVaZu Flotante · Versión 0.3

Aplicación nativa de Android (Java, sin bibliotecas comerciales). No es PWA: necesita el permiso de superposición de Android para verse sobre otras apps.

## Funciones
- Reloj `HH:mm` y porcentaje de batería siempre visibles al abrir el panel.
- Batería actualizada con las notificaciones del sistema: verde por encima de 40%, amarillo entre 21% y 40%, rojo hasta 20%, y rayo al conectar a una fuente de alimentación.
- Arrastra el asidero `⠿` a la izquierda de la hora para cambiar la posición; se recuerda al cerrar.
- Pulsa `☷` a la derecha de la hora para mostrar u ocultar el menú de herramientas. Al final del menú, pulsa **Cerrar aplicación** para detener el panel flotante, quitar su notificación y cerrar la tarea de la aplicación. Los valores guardados se conservan.
- Activa por separado dos cronómetros y dos contadores. Las herramientas se apilan debajo del reloj.
- Cronómetros independientes con iniciar/pausar y reiniciar; cuentan horas:minutos:segundos.
- Contadores independientes con +, − y reiniciar. No permiten valores negativos.
- Se conservan los valores de los contadores y del cronómetro al cerrar y volver a abrir el servicio (salvo reinicio del teléfono durante un cronómetro activo).
- Notificación permanente mientras el panel está abierto; la app permite cerrarlo.

## Crear APK gratis con GitHub
1. Crea un repositorio nuevo de GitHub para **SuVaZu-Flotante**.
2. Sube **el contenido** de esta carpeta (incluyendo `.github/workflows/android-apk.yml`) a la raíz de la rama `main`.
3. Abre la pestaña **Actions** > **Crear APK SuVaZu Flotante**. Si GitHub pide habilitar Actions, habilítalo para el repositorio.
4. Ejecuta **Run workflow** (o deja que la publicación en main lo dispare).
5. En el resultado correcto, dentro de **Artifacts**, descarga **SuVaZu-Flotante-v0.3-APK**.
6. Extrae el ZIP de artifacts e instala `SuVaZu-Flotante-v0.3.apk` en tu Android. El sistema puede pedir autorizar instalación de APK de esa fuente.
7. Abre la app, toca **Mostrar panel flotante**, concede **Mostrar sobre otras aplicaciones**, regresa y vuelve a pulsar el botón.

También puedes abrir la carpeta en Android Studio, esperar la sincronización Gradle y usar **Build > Build APK(s)**.

## Requisitos
- Android 8.0 o superior.
- Conexión al compilar por primera vez para descargar Gradle y Android SDK; después la app funciona sin Internet.
- Dispositivo Android que permita ventanas de superposición. Algunas aplicaciones sensibles pueden bloquearlas temporalmente, y algunos fabricantes restringen servicios en segundo plano.

## Nota de desarrollo
Este paquete contiene el **proyecto fuente**, no un APK ya compilado. El APK se construye gratis con GitHub Actions o Android Studio. No se han ejecutado pruebas en un teléfono real.
