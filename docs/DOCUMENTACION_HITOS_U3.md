# Documentación de Principales Hitos — Evaluación Final Unidad III
**Asignatura:** Programación Android (IEI-093) — Santo Tomás  
**Aplicación base:** Gestión de Inventario / Bodega (`com.example.sqlite`, Java + SQLite)  
**Integraciones incorporadas:** Firebase Realtime Database (`bodega-leander`) + Protocolo MQTT (Eclipse Paho MQTT v3)

---

## Hito 1: Integración en la Aplicación Base y Configuración de Dependencias
Se mantuvo intacta toda la lógica y persistencia local en **SQLite** (`DBHelper.java`), incorporando en el menú principal (`MenuActivity` / `activity_menu.xml`) la nueva sección **Nube y Alertas IoT (Unidad III)** con acceso directo a **Firebase (Nube)** y **Alertas MQTT**.

**Configuración técnica aplicada:**
- Plugin `com.google.gms.google-services` (`4.6.0`) en `build.gradle.kts`, `app/build.gradle.kts` y `gradle/libs.versions.toml`.
- Librerías oficiales de Firebase mediante `firebase-bom:35.2.0` + `firebase-database`.
- Archivo real `app/google-services.json` vinculado al proyecto **`bodega-leander`** (`https://bodega-leander-default-rtdb.firebaseio.com`) y paquete **`com.example.sqlite`**.
- Cliente MQTT **`org.eclipse.paho:org.eclipse.paho.client.mqttv3:1.2.5`**.
- Permisos `INTERNET` y `ACCESS_NETWORK_STATE` declarados en `AndroidManifest.xml`.

![Menú principal con accesos a Firebase y MQTT](capturas/01_menu_integracion_u3.jpg)

---

## Hito 2: Conexión, Envío y Consulta de Datos en Firebase Realtime Database
Se creó la clase **`FirebaseManager.java`** para replicar automáticamente hacia **Firebase Realtime Database** las tres entidades principales de la bodega sin eliminar SQLite:
- **`/categorias`**: replicado automáticamente al crear o editar en `CategoriasActivity` y desde el formulario directo de `FirebaseActivity`.
- **`/productos`**: replicado automáticamente al guardar/editar en `ProductoActivity` y actualizado en cada movimiento.
- **`/movimientos`**: replicado automáticamente al registrar cada `ENTRADA` o `SALIDA` en `MovimientosActivity`.

En **`FirebaseActivity`** (`activity_firebase.xml`) se implementó:
1. Formulario para enviar datos a Firebase mediante el botón **"Enviar a Firebase"** (y botón **"Sincronizar todo SQLite → Firebase"**).
2. Selector de nodo (`/categorias`, `/productos`, `/movimientos`) y botón **"Cargar lista desde Firebase"** que consulta la base remota y muestra los registros en tiempo real en un `ListView`.

### Evidencia en la App Android (Envío y Carga de Lista desde Firebase)
![Formulario y listado de datos recibidos desde Firebase](capturas/02_firebase_formulario_y_lista.jpg)

### Evidencia en Firebase Console (Base de Datos Externa `bodega-leander`)
![Base de datos Realtime Database en Firebase Console](capturas/03_firebase_console_rtdb.png)

---

## Hito 3: Integración del Protocolo MQTT y Configuración del Bróker
Se implementó el cliente MQTT en **`MqttManager.java`** utilizando **Eclipse Paho MQTT v3** en un hilo dedicado (`ExecutorService`) con reconexión automática (`setAutomaticReconnect(true)`) y entrega `QoS 1`, evitando bloqueos de interfaz y problemas de compatibilidad en Android 11+.

- **Bróker MQTT:** `tcp://broker.hivemq.com:1883` *(editable desde la pantalla `MqttActivity`)*.
- **Tópico de publicación y suscripción:** `santotomas/bodega/leander/alertas` *(editable desde la pantalla `MqttActivity`)*.

---

## Hito 4: Formulario MQTT, Recepción en Vivo y Alerta Automática de Stock Crítico
Se implementaron dos flujos integrados:
1. **Envío y recepción desde la app (`MqttActivity` / `activity_mqtt.xml`):** permite conectar/desconectar del bróker, escribir un mensaje en el formulario, publicarlo al tópico con **"Publicar mensaje MQTT"** y visualizar inmediatamente los mensajes recibidos como suscriptor en el `ListView` (incluidos mensajes enviados desde clientes externos como HiveMQ WebSocket Client).
2. **Alerta automática de stock crítico (`MovimientosActivity.java`):** al registrar un movimiento que deja el stock actual del producto igual o por debajo del `stockMinimo` (`actualizado.stockBajo()`), la app publica automáticamente un mensaje `[ALERTA STOCK CRITICO]` en el tópico MQTT hacia todos los suscriptores.

### Evidencia de Envío, Recepción y Alerta de Stock Crítico en MQTT
![Envío y recepción de mensajes y alerta de stock crítico por MQTT](capturas/04_mqtt_envio_recepcion_alerta.jpg)

---

## Hito 5: Pruebas y Verificación Técnica
- **Pruebas unitarias (`./gradlew testDebugUnitTest`):** 20/20 pruebas aprobadas sin errores (`DBHelperUnitTest`, `ProductoUnitTest`, `ProveedorUnitTest` y `FirebaseMqttUnitTest`).
- **Compilación y despliegue en dispositivo físico:** APK compilado (`app-debug.apk`) e instalado y validado en teléfono físico Android sobre red móvil 4G+ con escritura/lectura real en Firebase Console y publicación/recepción real en `broker.hivemq.com`.
