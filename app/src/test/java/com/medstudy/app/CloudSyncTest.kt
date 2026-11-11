package com.medstudy.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class CloudSyncTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    private class FakeRemote : SyncRemote {
        val docs = mutableMapOf<String, RemoteStore>()
        val pushed = mutableListOf<String>()
        override suspend fun fetch(uid: String) = docs.toMap()
        override suspend fun push(uid: String, store: String, data: String, updated: Long) { docs[store] = RemoteStore(data, updated); pushed += store }
        override suspend fun deleteAll(uid: String) { docs.clear() }
    }

    @After fun stop() = CloudSync.stop()

    private fun wipe(uid: String) = clearLocalAccountData(context, uid)

    @Test fun snapshotRestoresEveryValueType() {
        val a = context.getSharedPreferences("sync-a", Context.MODE_PRIVATE)
        a.edit().clear().putInt("i", 7).putLong("l", 1L shl 40).putBoolean("b", true).putFloat("f", 1.5f)
            .putString("s", "{\"json\":\"inside\"}").putStringSet("S", setOf("x", "y")).commit()
        val b = context.getSharedPreferences("sync-b", Context.MODE_PRIVATE)
        b.edit().putString("old", "gone").commit()
        CloudSync.restore(b, CloudSync.snapshot(a))
        assertEquals(a.all, b.all)
        assertNull(b.getString("old", null))
        try { CloudSync.restore(b, "not json"); fail() } catch (_: Exception) { }
        assertEquals(7, b.getInt("i", 0))          // a damaged copy leaves the store as it was
    }

    @Test fun newerCopyWins() {
        val (down, up) = CloudSync.plan(mapOf("flash" to 5L, "quiz" to 9L, "goal" to 0L), mapOf("flash" to 8L, "quiz" to 3L, "games" to 4L))
        assertEquals(setOf("flash", "games"), down)
        assertEquals(setOf("quiz"), up)
    }

    @Test fun aNewPhoneDownloadsTheAccountsProgress() {
        val uid = "sync-new-phone"; wipe(uid)
        // Progress made on the old phone, as it sits in the cloud.
        val old = context.getSharedPreferences("sync-old", Context.MODE_PRIVATE)
        old.edit().clear().putInt("best_osteology", 90).putInt("attempts_osteology", 3).commit()
        val remote = FakeRemote().apply { docs["quiz"] = RemoteStore(CloudSync.snapshot(old), 1_000L) }
        val before = CloudSync.revision.value
        CloudSync.start(context, uid, remote) { 5_000L }
        assertEquals(90, QuizStore(context, uid).best("osteology"))
        assertEquals(3, QuizStore(context, uid).attempts("osteology"))
        assertEquals(before + 1, CloudSync.revision.value)          // screens re-read the restored data
        assertTrue(remote.pushed.isEmpty())                          // nothing on this phone to send back
        assertEquals(SyncStatus.Synced(5_000L), CloudSync.status.value)
    }

    @Test fun progressFromBeforeSyncIsUploadedAndChangesFollow() {
        val uid = "sync-old-phone"; wipe(uid)
        QuizStore(context, uid).record("t", QuizScore(1, 2))       // made before sync existed
        val remote = FakeRemote()
        var now = 10_000L
        val session = CloudSync.start(context, uid, remote) { now }
        assertEquals(listOf("quiz"), remote.pushed)
        // A later change is marked with its time and uploaded.
        now = 20_000L
        FlashStore(context, uid).markStudied(100)
        runBlocking { session.pushDirty() }
        assertEquals(listOf("quiz", "flash"), remote.pushed)
        assertEquals(20_000L, remote.docs.getValue("flash").updated)
        // The cloud copy restores the same data on another phone.
        val other = context.getSharedPreferences("sync-check", Context.MODE_PRIVATE)
        CloudSync.restore(other, remote.docs.getValue("flash").data)
        assertEquals(setOf("100"), other.getStringSet("study_days", null))
    }

    @Test fun olderCloudCopyDoesNotOverwriteFresherProgress() {
        val uid = "sync-fresher"; wipe(uid)
        val remote = FakeRemote()
        var now = 50_000L
        CloudSync.start(context, uid, remote) { now }
        QuizStore(context, uid).record("t", QuizScore(2, 2))        // changed at 50 000
        CloudSync.stop()
        val stale = context.getSharedPreferences("sync-stale", Context.MODE_PRIVATE)
        stale.edit().clear().putInt("best_t", 10).commit()
        remote.docs["quiz"] = RemoteStore(CloudSync.snapshot(stale), 40_000L)
        now = 60_000L
        CloudSync.start(context, uid, remote) { now }
        assertEquals(100, QuizStore(context, uid).best("t"))
        assertEquals(50_000L, remote.docs.getValue("quiz").updated)  // the phone's newer copy was sent instead
    }
}
