package com.example.data

import android.content.Context
import com.example.R
import com.example.model.LinkPlatform
import com.example.model.SavedLink
import com.example.security.LinkSecurity
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class LinkRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) {
            "User must be signed in with Google before accessing Firestore."
        }
        return uid
    }

    fun observeLinks(userId: String): Flow<List<SavedLink>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch; refusing cross-user read." }
        val path = "users/$uid/links"
        emitAll(
            db.collection("users").document(uid).collection("links")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedLink::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<SavedLink> { it.pinned }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createLink(
        title: String,
        platform: LinkPlatform,
        url: String,
        handleOrTarget: String,
        note: String,
        pinned: Boolean,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/links"
        return try {
            val uid = requireUserId()
            val trimmedTitle = title.trim()
            val trimmedTarget = handleOrTarget.trim()
            val trimmedNote = note.trim()
            require(trimmedTitle.length in 1..80) { "العنوان يجب أن يكون بين 1 و 80 حرفاً." }
            require(url.length in 7..1000) { "طول الرابط غير صالح." }
            require(LinkSecurity.isSafeToOpenExternally(url)) { "الرابط المراد حفظه غير آمن." }
            require(trimmedTarget.length in 1..300) { "الهدف المدخل غير صالح." }
            require(trimmedNote.length <= 240) { "الملاحظة يجب ألا تتجاوز 240 حرفاً." }

            val docRef = db.collection("users").document(uid).collection("links").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to trimmedTitle,
                "platform" to platform.name,
                "url" to url,
                "handleOrTarget" to trimmedTarget,
                "note" to trimmedNote,
                "pinned" to pinned,
                "clickCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLink(
        linkId: String,
        title: String,
        platform: LinkPlatform,
        url: String,
        handleOrTarget: String,
        note: String,
        pinned: Boolean,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/links/$linkId"
        return try {
            val uid = requireUserId()
            require(linkId.isNotBlank()) { "معرّف الرابط مطلوب للتعديل." }
            val trimmedTitle = title.trim()
            val trimmedTarget = handleOrTarget.trim()
            val trimmedNote = note.trim()
            require(trimmedTitle.length in 1..80) { "العنوان يجب أن يكون بين 1 و 80 حرفاً." }
            require(url.length in 7..1000) { "طول الرابط غير صالح." }
            require(LinkSecurity.isSafeToOpenExternally(url)) { "الرابط المراد تحديثه غير آمن." }
            require(trimmedTarget.length in 1..300) { "الهدف المدخل غير صالح." }
            require(trimmedNote.length <= 240) { "الملاحظة يجب ألا تتجاوز 240 حرفاً." }

            val docRef = db.collection("users").document(uid).collection("links").document(linkId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "title" to trimmedTitle,
                    "platform" to platform.name,
                    "url" to url,
                    "handleOrTarget" to trimmedTarget,
                    "note" to trimmedNote,
                    "pinned" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun togglePinned(linkId: String, newPinned: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/links/$linkId"
        return try {
            val uid = requireUserId()
            require(linkId.isNotBlank()) { "معرّف الرابط مطلوب." }
            val docRef = db.collection("users").document(uid).collection("links").document(linkId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "pinned" to newPinned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementClickCount(linkId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/links/$linkId"
        return try {
            val uid = requireUserId()
            require(linkId.isNotBlank()) { "معرّف الرابط مطلوب." }
            val docRef = db.collection("users").document(uid).collection("links").document(linkId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "clickCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteLink(linkId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/links/$linkId"
        return try {
            val uid = requireUserId()
            require(linkId.isNotBlank()) { "معرّف الرابط مطلوب للحذف." }
            val docRef = db.collection("users").document(uid).collection("links").document(linkId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
