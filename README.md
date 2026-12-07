# Minimal Car Launcher

Launcher automotriz minimalista en negro puro disenado especificamente para radios Android chinas de bajos recursos (< 1 GB de RAM real) y compatible desde **Android 4.1 (API 16)** hasta **Android 14 (API 34)**.

## Caracteristicas de rendimiento
- **Cero dependencias externas** (sin AndroidX, AppCompat, Material ni Kotlin stdlib): APK final ultra liviano (~150 KB) y consumo minimo de RAM.
- **Reloj digital grande** actualizado por minuto (`Handler`) sin hilos pesados.
- **Velocimetro GPS directo** (`LocationManager` en `km/h`) que se pausa automaticamente cuando abres otra app.
- **Cajon de aplicaciones en overlay** con `LruCache` de iconos escalados a `48dp` (tope 3 MB) para evitar lag y `OutOfMemoryError`.
- **Controles multimedia universales** (`AudioManager`) + acceso rapido configurable para **Radio/Musica** y **Navegacion** (manten presionado el boton para asignar cualquier app).

## Como compilar el APK
1. Abre la carpeta `MinimalCarLauncher` en **Android Studio**.
2. Espera a que Gradle sincronice (tarda segundos porque no descarga librerias externas).
3. Ve a **Build > Build Bundle(s) / APK(s) > Build APK(s)** (o **Generate Signed Bundle / APK** para version release optimizada con ProGuard).
4. Copia el `.apk` generado a una memoria USB o envialo a tu radio e instalalo.
5. Presiona el boton **Home** de la radio y elige **Minimal Car Launcher > Siempre**.
