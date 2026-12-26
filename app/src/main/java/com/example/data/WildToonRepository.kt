package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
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

class WildToonRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before saving to your studio.")

    private fun usersCollection() = db.collection("users")

    suspend fun upsertUserProfile(
        displayName: String,
        email: String?,
        photoUrl: String?,
        preferredLanguage: String = "English",
    ): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = usersCollection().document(uid)
            path = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                val updates = mutableMapOf<String, Any?>(
                    "displayName" to displayName.trim().ifBlank { "Creator" }.take(80),
                    "email" to email?.take(120),
                    "photoUrl" to photoUrl?.take(500),
                    "preferredLanguage" to preferredLanguage.take(30),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                @Suppress("UNCHECKED_CAST")
                ref.update(updates as Map<String, Any>).await()
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to displayName.trim().ifBlank { "Creator" }.take(80),
                    "email" to email?.take(120),
                    "photoUrl" to photoUrl?.take(500),
                    "preferredLanguage" to preferredLanguage.take(30),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                @Suppress("UNCHECKED_CAST")
                ref.set(payload as Map<String, Any>).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeProjects(userId: String): Flow<List<CartoonProject>> = flow {
        val path = "users/$userId/projects"
        emitAll(
            usersCollection().document(userId).collection("projects")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents.mapNotNull { doc ->
                        try {
                            val scenesRaw = doc.get("scenes") as? List<*>
                            val scenes = scenesRaw?.mapNotNull { entry ->
                                (entry as? Map<*, *>)?.let { StoryboardScene.fromMap(it) }
                            } ?: emptyList()
                            val charRaw = doc.get("characterNames") as? List<*>
                            val chars = charRaw?.mapNotNull { it as? String } ?: emptyList()
                            CartoonProject(
                                id = doc.id,
                                userId = doc.getString("userId") ?: userId,
                                title = doc.getString("title") ?: "Untitled Cartoon",
                                synopsis = doc.getString("synopsis") ?: "",
                                prompt = doc.getString("prompt") ?: "",
                                originalScript = doc.getString("originalScript") ?: "",
                                mode = doc.getString("mode") ?: "PROMPT",
                                style = doc.getString("style") ?: "3D Cartoon",
                                aspectRatio = doc.getString("aspectRatio") ?: "16:9",
                                resolution = doc.getString("resolution") ?: "HD",
                                targetDurationSec = (doc.getLong("targetDurationSec") ?: 60L).toInt(),
                                language = doc.getString("language") ?: "English",
                                voiceStyle = doc.getString("voiceStyle") ?: "Playful Storyteller",
                                musicMood = doc.getString("musicMood") ?: "Sunny Adventure",
                                environmentSound = doc.getString("environmentSound") ?: "Birds & River",
                                status = doc.getString("status") ?: "STORYBOARD_READY",
                                characterNames = chars,
                                backgroundCategory = doc.getString("backgroundCategory") ?: "NATURAL",
                                backgroundName = doc.getString("backgroundName") ?: "Green Forest",
                                timeOfDay = doc.getString("timeOfDay") ?: "Day",
                                weather = doc.getString("weather") ?: "Sunny",
                                subtitlesEnabled = doc.getBoolean("subtitlesEnabled") ?: true,
                                sampleArtworkKey = doc.getString("sampleArtworkKey"),
                                scenes = scenes.sortedBy { it.sceneNumber },
                                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                            )
                        } catch (_: Exception) {
                            null
                        }
                    }.sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveProject(project: CartoonProject): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects"
        return try {
            val uid = requireUserId()
            val col = usersCollection().document(uid).collection("projects")
            val isExistingCloudDoc = project.id.isNotBlank() &&
                !project.id.startsWith("sample_") &&
                !project.id.startsWith("draft_")
            if (isExistingCloudDoc) {
                val docRef = col.document(project.id)
                path = docRef.path
                docRef.update(project.toUpdateMap()).await()
                Result.success(project.id)
            } else {
                val docRef = col.document()
                path = docRef.path
                docRef.set(project.toCreateMap(uid)).await()
                Result.success(docRef.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/projects/$projectId"
        return try {
            val uid = requireUserId()
            val docRef = usersCollection().document(uid).collection("projects").document(projectId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeCharacters(userId: String): Flow<List<SavedCharacter>> = flow {
        val path = "users/$userId/characters"
        emitAll(
            usersCollection().document(userId).collection("characters")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedCharacter::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveCharacter(character: SavedCharacter): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/characters"
        return try {
            val uid = requireUserId()
            val col = usersCollection().document(uid).collection("characters")
            if (character.id.isNotBlank()) {
                val docRef = col.document(character.id)
                path = docRef.path
                docRef.update(character.toUpdateMap()).await()
                Result.success(character.id)
            } else {
                val docRef = col.document()
                path = docRef.path
                docRef.set(character.toCreateMap(uid)).await()
                Result.success(docRef.id)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCharacter(characterId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/characters/$characterId"
        return try {
            val uid = requireUserId()
            val docRef = usersCollection().document(uid).collection("characters").document(characterId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeBackgrounds(userId: String): Flow<List<SavedBackground>> = flow {
        val path = "users/$userId/backgrounds"
        emitAll(
            usersCollection().document(userId).collection("backgrounds")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedBackground::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveBackground(background: SavedBackground): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/backgrounds"
        return try {
            val uid = requireUserId()
            val docRef = usersCollection().document(uid).collection("backgrounds").document()
            path = docRef.path
            docRef.set(background.toCreateMap(uid)).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBackground(backgroundId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/backgrounds/$backgroundId"
        return try {
            val uid = requireUserId()
            val docRef = usersCollection().document(uid).collection("backgrounds").document(backgroundId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeExports(userId: String): Flow<List<ExportRecord>> = flow {
        val path = "users/$userId/exports"
        emitAll(
            usersCollection().document(userId).collection("exports")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ExportRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun recordExport(record: ExportRecord): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/exports"
        return try {
            val uid = requireUserId()
            val docRef = usersCollection().document(uid).collection("exports").document()
            path = docRef.path
            docRef.set(record.toCreateMap(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
