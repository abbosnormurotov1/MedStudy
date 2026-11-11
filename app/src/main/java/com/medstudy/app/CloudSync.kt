package com.medstudy.app

import android.content.Context
import android.content.SharedPreferences
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

/**
 * Cloud sync of study progress. Each per-account store on the phone (one SharedPreferences file) is copied
 * whole to Firestore at `users/{uid}/progress/{store}` with the time it last changed. On start the newer copy
 * of each store wins: a new phone downloads everything, a phone with fresher data uploads it. Changes are
 * pushed a few seconds after they happen (Firestore queues them while offline).
 */
object CloudSync {
    /** Stores that travel with the account. The profile itself already lives in `users/{uid}`. */
    val stores = listOf("flash", "quiz", "games", "atlas3d", "goal", "pdfmarks", "reading", "media")
    /** Firestore documents are limited to 1 MiB; a store larger than this stays on the phone. */
    const val MAX_BYTES = 900_000

    fun prefsName(store: String, uid: String) = "medstudy_${store}_$uid"

    /** A store as typed JSON, so ints stay ints and string sets stay sets after a round trip. */
    fun snapshot(prefs: SharedPreferences): String {
        val json = JSONObject()
        prefs.all.toSortedMap().forEach { (key, value) ->
            val entry = when (value) {
                is Int -> JSONArray().put("i").put(value)
                is Long -> JSONArray().put("l").put(value)
                is Boolean -> JSONArray().put("b").put(value)
                is Float -> JSONArray().put("f").put(value.toDouble())
                is String -> JSONArray().put("s").put(value)
                is Set<*> -> JSONArray().put("S").put(JSONArray(value.filterIsInstance<String>().sorted()))
                else -> null
            }
            if (entry != null) json.put(key, entry)
        }
        return json.toString()
    }

    /** Replaces the store's contents with [payload]; a damaged payload leaves the store untouched. */
    fun restore(prefs: SharedPreferences, payload: String) {
        val json = JSONObject(payload)
        val editor = prefs.edit().clear()
        json.keys().forEach { key ->
            val entry = json.getJSONArray(key)
            when (entry.getString(0)) {
                "i" -> editor.putInt(key, entry.getInt(1))
                "l" -> editor.putLong(key, entry.getLong(1))
                "b" -> editor.putBoolean(key, entry.getBoolean(1))
                "f" -> editor.putFloat(key, entry.getDouble(1).toFloat())
                "s" -> editor.putString(key, entry.getString(1))
                "S" -> editor.putStringSet(key, entry.getJSONArray(1).let { a -> (0 until a.length()).map { a.getString(it) }.toSet() })
            }
        }
        editor.commit()
    }

    /** Which stores to download (remote is newer) and which to upload (phone is newer). 0 means "never". */
    fun plan(local: Map<String, Long>, remote: Map<String, Long>): Pair<Set<String>, Set<String>> {
        val down = stores.filter { (remote[it] ?: 0L) > (local[it] ?: 0L) }.toSet()
        val up = stores.filter { (local[it] ?: 0L) > (remote[it] ?: 0L) }.toSet()
        return down to up
    }

    private val _revision = MutableStateFlow(0)
    /** Bumped after downloaded data replaces what the screens already read, so they read it again. */
    val revision: StateFlow<Int> = _revision
    private val _status = MutableStateFlow<SyncStatus>(SyncStatus.Off)
    val status: StateFlow<SyncStatus> = _status
    private var session: Session? = null

    fun start(context: Context, uid: String, remote: SyncRemote = FirestoreSyncRemote(), clock: () -> Long = System::currentTimeMillis): Session {
        session?.stop()
        return Session(context.applicationContext, uid, remote, clock).also { session = it; it.start() }
    }
    fun stop() { session?.stop(); session = null; _status.value = SyncStatus.Off }
    fun syncNow() { session?.syncNow() }
    fun flush() { session?.flush() }

    class Session internal constructor(private val context: Context, val uid: String, private val remote: SyncRemote, private val clock: () -> Long) {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private val meta = context.getSharedPreferences("medstudy_sync_$uid", Context.MODE_PRIVATE)
        private val prefs = stores.associateWith { context.getSharedPreferences(prefsName(it, uid), Context.MODE_PRIVATE) }
        private val dirty = mutableSetOf<String>()
        private var applying = false
        private var pushJob: Job? = null
        private var syncJob: Job? = null
        // SharedPreferences keeps listeners weakly, so the session holds them.
        private val listeners = prefs.mapValues { (store, _) ->
            SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> if (!applying) changed(store) }
        }

        /** When the store last changed here; data from before sync existed counts as "just now" once. */
        internal fun localUpdated(store: String): Long {
            val stamp = meta.getLong("updated_$store", 0L)
            return if (stamp == 0L && prefs.getValue(store).all.isNotEmpty()) 1L else stamp
        }

        internal fun start() {
            prefs.forEach { (store, p) -> p.registerOnSharedPreferenceChangeListener(listeners.getValue(store)) }
            syncNow()
        }

        fun stop() {
            prefs.forEach { (store, p) -> p.unregisterOnSharedPreferenceChangeListener(listeners.getValue(store)) }
            flush()
            scope.cancel()
        }

        private fun changed(store: String) {
            meta.edit().putLong("updated_$store", clock()).apply()
            dirty += store
            pushJob?.cancel()
            pushJob = scope.launch { delay(3_000); pushDirty() }
        }

        /** Sends whatever changed right away (e.g. when the app goes to the background). */
        fun flush() { if (dirty.isNotEmpty()) CoroutineScope(Dispatchers.Main.immediate).launch { pushDirty() } }

        internal suspend fun pushDirty() {
            val stores = dirty.toList(); dirty.clear()
            try { stores.forEach { push(it) }; _status.value = SyncStatus.Synced(clock()) }
            catch (e: CancellationException) { dirty += stores; throw e }
            catch (e: Exception) { dirty += stores; _status.value = SyncStatus.Failed(e.denied()) }
        }

        private suspend fun push(store: String) {
            val payload = snapshot(prefs.getValue(store))
            if (payload.toByteArray().size > MAX_BYTES) return
            remote.push(uid, store, payload, localUpdated(store).coerceAtLeast(1L))
        }

        fun syncNow() {
            syncJob?.cancel()
            syncJob = scope.launch {
                while (isActive) {
                    _status.value = SyncStatus.Syncing
                    try { syncOnce(); return@launch }
                    catch (e: CancellationException) { throw e }
                    catch (e: Exception) { _status.value = SyncStatus.Failed(e.denied()); if (e.denied()) return@launch }
                    delay(60_000)   // offline: try again in a minute
                }
            }
        }

        /** One full comparison with the cloud: download newer stores, upload newer ones. */
        internal suspend fun syncOnce() {
            val remoteStores = remote.fetch(uid)
            val (down, up) = plan(stores.associateWith { localUpdated(it) }, remoteStores.mapValues { it.value.updated })
            if (down.isNotEmpty()) {
                withContext(Dispatchers.Main.immediate) {
                    applying = true
                    try {
                        down.forEach { store ->
                            val copy = remoteStores.getValue(store)
                            try { restore(prefs.getValue(store), copy.data); meta.edit().putLong("updated_$store", copy.updated).commit() }
                            catch (_: org.json.JSONException) { }
                        }
                    } finally { applying = false }
                }
                _revision.value++
            }
            up.forEach { push(it) }
            _status.value = SyncStatus.Synced(clock())
        }
    }
}

sealed interface SyncStatus {
    data object Off : SyncStatus
    data object Syncing : SyncStatus
    data class Synced(val at: Long) : SyncStatus
    /** [denied]: the server refused (usually the Firestore rules have not been published yet). */
    data class Failed(val denied: Boolean) : SyncStatus
}

private fun Exception.denied() = this is FirebaseFirestoreException && code == FirebaseFirestoreException.Code.PERMISSION_DENIED

data class RemoteStore(val data: String, val updated: Long)

/** Where progress is kept in the cloud; Firestore in the app, a map in tests. */
interface SyncRemote {
    suspend fun fetch(uid: String): Map<String, RemoteStore>
    suspend fun push(uid: String, store: String, data: String, updated: Long)
    suspend fun deleteAll(uid: String)
}

class FirestoreSyncRemote(private val db: FirebaseFirestore = FirebaseFirestore.getInstance()) : SyncRemote {
    private fun progress(uid: String) = db.collection("users").document(uid).collection("progress")
    override suspend fun fetch(uid: String): Map<String, RemoteStore> = coroutineScope {
        // Read each known store directly from the server (the rules allow documents, not listing).
        CloudSync.stores.map { store -> async {
            val doc = progress(uid).document(store).get(Source.SERVER).await()
            val data = doc.getString("data"); val updated = doc.getLong("updated")
            if (data != null && updated != null) store to RemoteStore(data, updated) else null
        } }.awaitAll().filterNotNull().toMap()
    }
    override suspend fun push(uid: String, store: String, data: String, updated: Long) {
        progress(uid).document(store).set(mapOf("data" to data, "updated" to updated, "v" to 1)).await()
    }
    override suspend fun deleteAll(uid: String) {
        CloudSync.stores.forEach { progress(uid).document(it).delete().await() }
    }
}
