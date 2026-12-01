# AutoMercado

Marketplace móvil para comprar y vender **repuestos y accesorios de vehículos usados**, desarrollado en **Kotlin para Android**. Los artículos publicados por un usuario los ven los demás en tiempo real, ordenados por cercanía, y el comprador puede escribirle al vendedor desde la app. Funciona sin internet y sincroniza solo al volver la conexión.

> Proyecto final de la asignatura **Desarrollo de Aplicaciones Móviles II (DAM-235)**. Grupo GT-01.

## Equipo

| Integrante | Carnet |
|---|---|
| Luis Eduardo Molina Cáceres | MC23015 |
| Wilfredo Amílcar Hernández Quinteros | HQ22004 |

## Características

**Cuenta**
- Registro con validación de correo, contraseña (8 o más caracteres, solo letras y números, con al menos una letra y un número) y nombre completo (7 o más caracteres).
- Inicio de sesión con sesión persistente y opción "Recordar mis datos" (SharedPreferences).
- Recuperar contraseña verificando correo y nombre registrado.
- Edición de perfil con confirmación; los cambios se guardan en la nube y en el teléfono.

**Compra y venta**
- Inicio con artículos cercanos, buscador (nombre, descripción, categoría, marca y modelo), 10 categorías y filtros por precio, condición y radio de distancia.
- Publicar, editar, eliminar y marcar como vendida (CRUD completo).
- Hasta 8 fotos por publicación, elegidas de la galería del teléfono.
- Marca y modelo del vehículo, contador de vistas y favoritos.
- Perfil del vendedor con sus publicaciones activas.

**Ubicación**
- Permiso de ubicación en tiempo de ejecución.
- Al publicar solo se guarda una **ubicación aproximada** (desplazada hasta 1 km) y el municipio, nunca la ubicación exacta.
- Cada tarjeta muestra la distancia al usuario y el detalle muestra el municipio, por ejemplo "Apopa, a menos de 1 km de ti".

**Comunicación**
- Chat entre comprador y vendedor en tiempo real, con confirmación de "Visto".
- Punto de mensaje nuevo en la pestaña Chats y en la campana, y bandeja de notificaciones.

**Offline-first**
- Todo se guarda primero en la base local (Room). Sin internet, los cambios quedan marcados como pendientes y se sincronizan solos al volver la red. También se puede forzar desde Perfil → Sincronizar ahora.

## Arquitectura

```
┌────────────────────────┐
│  UI (Activities)        │  Pantallas con ViewBinding
└───────────┬────────────┘
            │
┌───────────▼────────────┐
│  AppRepository          │  Decide qué va a local y qué sube a la nube
└───────┬────────┬───────┘
        │        │
┌───────▼──┐  ┌──▼────────────────────┐
│  Room     │  │  FirebaseSync/ChatSync │
│ (SQLite)  │  │  Cloud Firestore       │
└──────────┘  └────────────────────────┘
```

**Sincronización**
1. Un cambio se escribe en Room con `pendingSync = true`.
2. Con internet, se sube a Firestore y `pendingSync` pasa a `false`.
3. Sin internet queda pendiente. Un `NetworkCallback` (en `AutoMercadoApp`) detecta el regreso de la red y ejecuta `syncPendingChanges()`.
4. Un listener en tiempo real baja a Room los cambios de otros usuarios. Si un registro local está pendiente, gana el cambio local.

## Tecnologías

| Componente | Versión |
|---|---|
| Lenguaje | Kotlin 1.9.24 |
| Android Gradle Plugin | 8.5.2 |
| Gradle | 8.7 (wrapper incluido) |
| JDK | 17 (el JBR de Android Studio sirve) |
| compileSdk / targetSdk / minSdk | 34 / 34 / 24 |
| Base local | Room 2.6.1 |
| Nube | Firebase BoM 33.1.2 (Cloud Firestore, Analytics) |
| Ubicación | Google Play Services Location |
| Interfaz | Material Components 1.12.0, ViewBinding, RecyclerView |
| Asincronía | Coroutines y Flow |

## Requisitos

- Android Studio (probado con Panda 4, 2025.3.4).
- Una cuenta de Google para Firebase (el plan gratuito Spark es suficiente).
- Emulador con Google Play Services, o un teléfono Android 7.0 (API 24) o superior con la depuración USB activada.

## Instalación y despliegue

### 1. Obtener el código
```bash
git clone https://github.com/Edu-04/AutoMercado.git
cd AutoMercado
```

### 2. Crear el proyecto de Firebase
1. Entra a [console.firebase.google.com](https://console.firebase.google.com) y crea un proyecto.
2. Agrega una app **Android** con el nombre de paquete `com.automercado.app`.
3. Descarga el archivo `google-services.json` y cópialo en la carpeta `app/`. El archivo no se sube al repositorio.
4. Ve a **Compilación → Firestore Database → Crear base de datos** y elige una ubicación.
5. En la pestaña **Reglas**, pega las reglas de la sección siguiente y toca **Publicar**.

### 3. Reglas de Firestore
```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /usuarios/{email} {
      allow get, create, update: if true;
      allow list, delete: if false;
    }
    match /repuestos/{id} {
      allow read, write: if true;
    }
    match /chats/{chatId} {
      allow read, write: if true;
      match /mensajes/{msgId} {
        allow read, write: if true;
      }
    }
  }
}
```
Estas reglas no vencen, pero son abiertas porque la app no usa Firebase Authentication. Son aptas para un proyecto académico; en producción hay que migrar a Firebase Authentication y restringir el acceso por usuario.

### 4. Abrir y ejecutar
1. Abre la carpeta del proyecto en Android Studio.
2. Deja que Gradle sincronice. Usa el wrapper del proyecto (Gradle 8.7) y no aceptes actualizaciones automáticas del plugin.
3. Elige un emulador o tu teléfono en el menú de dispositivos y pulsa **Run ▶** (Shift + F10).
4. Acepta el permiso de ubicación al abrir la app. En el emulador, define un punto en ⋯ → Location → Set Location.

### 5. Generar el APK
```bash
# Windows
gradlew.bat assembleDebug

# Linux o macOS
./gradlew assembleDebug
```
El archivo queda en `app/build/outputs/apk/debug/app-debug.apk`. Para instalarlo en un teléfono conectado:
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Estructura del proyecto

```
app/src/main/java/com/automercado/app/
├── AutoMercadoApp.kt          Inicialización y sincronización al volver la red
├── data/                      Room (entidades y DAO), AppRepository, FirebaseSync, ChatSync
├── util/                      Validators, SessionManager, ImageUtil, LocationHelper, Catalog
└── ui/
    ├── splash/  auth/         Splash, login, registro y recuperar contraseña
    ├── home/  categories/  filters/    Inicio, categorías y filtros
    ├── product/  seller/  favorites/   Detalle, perfil del vendedor y favoritos
    ├── repuestos/  profile/  notifications/   CRUD, perfil y notificaciones
    └── chat/                  Chats y conversación
```

## Modelo de datos (Cloud Firestore)

| Colección | Contenido |
|---|---|
| `usuarios/{correo}` | nombre, hash SHA-256 de la contraseña, fecha de actualización |
| `repuestos/{id}` | nombre, categoría, precio, estado, descripción, marca, modelo, fotos (Base64), lat, lng, lugar, vendido, vistas, dueño |
| `chats/{productoId_correoComprador}` | producto, vendedor, comprador, último mensaje, pendiente de lectura |
| `chats/{id}/mensajes/{id}` | emisor, texto, fecha, visto |

## Pruebas manuales sugeridas

1. Registrar un usuario con datos inválidos y luego válidos; cerrar la app por completo y reabrirla (la sesión se mantiene).
2. Publicar un artículo con fotos, marca y modelo; verlo en Firestore; editar el precio; marcarlo como vendido; eliminarlo.
3. Con otro usuario (segundo dispositivo o emulador), ver el artículo en Inicio, abrir el detalle (suben las vistas) y escribirle al vendedor. Comprobar el punto de mensaje nuevo y el "Visto".
4. Activar el **modo avión**, publicar un artículo (queda "Pendiente"), desactivarlo y comprobar que se sincroniza solo.

## Limitaciones conocidas

- El contacto es por el chat interno. No hay teléfono en el registro ni botón de WhatsApp.
- Las fotos se guardan en Base64 dentro de Firestore (máximo 8, cerca de 60 KB cada una) porque Firebase Storage requiere un plan de pago.
- Recuperar contraseña verifica correo y nombre registrado; en producción debería enviarse un enlace por correo con Firebase Authentication.
- Los favoritos se guardan solo en el dispositivo.
- No hay API REST propia; la app accede a Firestore con su SDK.
- Para obtener el municipio se necesita internet.

## Licencia

Proyecto académico. Uso educativo.
