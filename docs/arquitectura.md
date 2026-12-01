# Arquitectura de AutoMercado

## Capas
- **UI (Activities):** pantallas en Kotlin con ViewBinding. No acceden a datos directamente.
- **AppRepository:** decide qué se guarda en Room y qué se sube a Firebase.
- **Room (SQLite local):** tablas users, repuestos y favoritos. Funciona sin internet.
- **FirebaseSync / ChatSync (Firestore):** colecciones usuarios, repuestos y chats (con subcolección mensajes).

## Flujo offline-first
1. El usuario guarda un cambio: se escribe en Room con pendingSync = true.
2. Si hay internet, se sube a Firestore y pendingSync pasa a false.
3. Si no hay internet, queda pendiente. Un NetworkCallback (AutoMercadoApp) detecta la red y llama a syncPendingChanges().
4. Un listener en tiempo real baja a Room los cambios de otros usuarios.

## Decisiones
- Fotos en Base64 dentro de Firestore (hasta 8, ~60 KB cada una) porque Firebase Storage ya es de pago.
- Ubicación aproximada: se desplaza hasta 1 km y solo se guarda el municipio.
- Contraseñas con hash SHA-256.
