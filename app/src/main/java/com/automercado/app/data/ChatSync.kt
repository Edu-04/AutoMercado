package com.automercado.app.data

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import java.util.UUID

data class ChatMessage(
    val id: String,
    val sender: String,
    val text: String,
    val timestamp: Long,
    val seen: Boolean = false
)

data class ChatSummary(
    val id: String,
    val productId: String,
    val productName: String,
    val otherName: String,
    val lastMessage: String,
    val lastTimestamp: Long,
    val otherEmail: String = "",
    val unread: Boolean = false
)

/**
 * Chat básico comprador ↔ vendedor sobre Firestore.
 *  chats/{productoId_correoComprador}            -> datos de la conversación
 *  chats/{...}/mensajes/{id}                     -> mensajes
 * Firestore guarda una copia local: se pueden leer los mensajes sin internet y los que se
 * escriben sin conexión se envían solos al volver la red (por eso las escrituras no se esperan).
 */
object ChatSync {

    private const val CHATS = "chats"
    private const val MENSAJES = "mensajes"

    private fun db() = FirebaseFirestore.getInstance()

    /** Un chat por producto y comprador. */
    fun chatId(productId: String, buyerEmail: String) = "${productId}_${buyerEmail.trim().lowercase()}"

    /** Crea (o actualiza) la conversación sin borrar el último mensaje. */
    fun ensureChat(product: RepuestoEntity, buyerEmail: String, buyerName: String): String {
        val buyer = buyerEmail.trim().lowercase()
        val id = chatId(product.id, buyer)
        val data = mapOf(
            "productId" to product.id,
            "productName" to product.nombre,
            "sellerEmail" to product.ownerEmail,
            "sellerName" to product.ownerName.ifBlank { product.ownerEmail },
            "buyerEmail" to buyer,
            "buyerName" to buyerName.ifBlank { buyer },
            "participants" to listOf(product.ownerEmail, buyer)
        )
        db().collection(CHATS).document(id).set(data, SetOptions.merge())
        return id
    }

    fun sendMessage(chatId: String, senderEmail: String, recipientEmail: String, text: String) {
        val now = System.currentTimeMillis()
        val chatRef = db().collection(CHATS).document(chatId)
        val msgRef = chatRef.collection(MENSAJES).document(UUID.randomUUID().toString())
        val batch = db().batch()
        batch.set(msgRef, mapOf("sender" to senderEmail, "text" to text, "timestamp" to now, "seen" to false))
        batch.set(
            chatRef,
            mapOf(
                "lastMessage" to text,
                "lastTimestamp" to now,
                "lastSender" to senderEmail,
                "unreadFor" to recipientEmail.trim().lowercase()
            ),
            SetOptions.merge()
        )
        batch.commit()   // sin await: con o sin internet la app responde al instante
    }

    fun listenMessages(chatId: String, onChange: (List<ChatMessage>) -> Unit): ListenerRegistration =
        db().collection(CHATS).document(chatId).collection(MENSAJES)
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                onChange(
                    snap.documents.map { d ->
                        ChatMessage(
                            id = d.id,
                            sender = d.getString("sender") ?: "",
                            text = d.getString("text") ?: "",
                            timestamp = d.getLong("timestamp") ?: 0L,
                            seen = d.getBoolean("seen") ?: false
                        )
                    }
                )
            }

    /** El receptor abrió el chat: marca sus mensajes como vistos y apaga el aviso de "sin leer". */
    fun markSeen(chatId: String, messageIds: List<String>) {
        val chatRef = db().collection(CHATS).document(chatId)
        val batch = db().batch()
        messageIds.forEach { batch.update(chatRef.collection(MENSAJES).document(it), "seen", true) }
        batch.set(chatRef, mapOf("unreadFor" to ""), SetOptions.merge())
        batch.commit()
    }

    /** Conversaciones del usuario (como comprador o vendedor), con al menos un mensaje. */
    fun listenChats(myEmail: String, onChange: (List<ChatSummary>) -> Unit): ListenerRegistration {
        val me = myEmail.trim().lowercase()
        return db().collection(CHATS).whereArrayContains("participants", me)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                val list = snap.documents.mapNotNull { d ->
                    val last = d.getString("lastMessage") ?: return@mapNotNull null
                    val iAmSeller = d.getString("sellerEmail") == me
                    ChatSummary(
                        id = d.id,
                        productId = d.getString("productId") ?: "",
                        productName = d.getString("productName") ?: "",
                        otherName = (if (iAmSeller) d.getString("buyerName") else d.getString("sellerName")) ?: "",
                        lastMessage = last,
                        lastTimestamp = d.getLong("lastTimestamp") ?: 0L,
                        otherEmail = (if (iAmSeller) d.getString("buyerEmail") else d.getString("sellerEmail")) ?: "",
                        unread = d.getString("unreadFor") == me
                    )
                }.sortedByDescending { it.lastTimestamp }
                onChange(list)
            }
    }
}
