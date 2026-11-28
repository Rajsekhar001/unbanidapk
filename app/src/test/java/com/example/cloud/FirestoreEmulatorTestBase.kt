package com.example.cloud

import android.content.Context
import android.util.Base64
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.tasks.await
import org.junit.After
import org.junit.Before
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
abstract class FirestoreEmulatorTestBase {

    protected lateinit var firestore: FirebaseFirestore
    protected lateinit var auth: FirebaseAuth
    protected lateinit var databaseId: String

    private val projectId = "demo-test"
    private val firestoreHost = "127.0.0.1"
    private val firestorePort = 8085
    private val authPort = 9099

    @Before
    fun baseSetUp() {
        ShadowLog.stream = System.out
        val context = ApplicationProvider.getApplicationContext<Context>()
        databaseId = context.getString(R.string.firestore_database_id)

        FirebaseApp.clearInstancesForTest()
        val options = FirebaseOptions.Builder()
            .setProjectId(projectId)
            .setApplicationId("1:1234567890:android:abcdef")
            .setApiKey("fake-api-key-for-emulator")
            .build()
        val app = FirebaseApp.initializeApp(context, options)

        auth = FirebaseAuth.getInstance(app)
        auth.useEmulator(firestoreHost, authPort)

        firestore = FirebaseFirestore.getInstance(app, databaseId)
        firestore.useEmulator(firestoreHost, firestorePort)
        firestore.firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
            .build()

        val reachable = checkEmulatorReachable()
        org.junit.Assume.assumeTrue(
            "Firestore emulator is not reachable on $firestoreHost:$firestorePort",
            reachable
        )
        if (reachable) {
            uploadLatestRulesToEmulator()
            clearEmulatorData()
        }
    }

    private fun checkEmulatorReachable(): Boolean {
        return try {
            val socket = java.net.Socket()
            socket.connect(java.net.InetSocketAddress(firestoreHost, firestorePort), 1000)
            socket.close()
            true
        } catch (_: Exception) {
            false
        }
    }

    @After
    fun baseTearDown() {
        try {
            firestore.terminate()
        } catch (_: Exception) {
        }
        FirebaseApp.clearInstancesForTest()
    }

    protected suspend fun signInTestUser(
        sub: String = "user_1",
        email: String = "$sub@example.com"
    ): String {
        val header = Base64.encodeToString(
            """{"alg":"none","typ":"JWT"}""".toByteArray(),
            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        )
        val payload = Base64.encodeToString(
            """{"sub":"$sub","email":"$email","email_verified":true}""".toByteArray(),
            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        )
        val fakeIdToken = "$header.$payload."
        val credential = GoogleAuthProvider.getCredential(fakeIdToken, null)
        return auth.signInWithCredential(credential).await().user!!.uid
    }

    private fun uploadLatestRulesToEmulator() {
        val rulesFile = listOf(
            java.io.File("../firestore.rules"),
            java.io.File("firestore.rules")
        ).firstOrNull { it.exists() } ?: return

        val rulesContent = rulesFile.readText()
        val releaseNames = listOf(
            null,
            "projects/$projectId/releases/cloud.firestore/$databaseId",
            "projects/$projectId/releases/cloud.firestore/(default)"
        )
        for (releaseName in releaseNames) {
            try {
                val payloadJson = org.json.JSONObject().apply {
                    if (releaseName != null) {
                        put("releaseName", releaseName)
                    }
                    put(
                        "ruleset",
                        org.json.JSONObject().apply {
                            put(
                                "files",
                                org.json.JSONArray().put(
                                    org.json.JSONObject().apply {
                                        put("name", "firestore.rules")
                                        put("content", rulesContent)
                                    }
                                )
                            )
                        }
                    )
                }.toString()

                val url = URL("http://$firestoreHost:$firestorePort/emulator/v1/projects/$projectId/securityRules")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "PUT"
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    connectTimeout = 10000
                    readTimeout = 15000
                }
                conn.outputStream.use { it.write(payloadJson.toByteArray(Charsets.UTF_8)) }
                conn.responseCode
                conn.disconnect()
            } catch (_: Exception) {
            }
        }
    }

    private fun clearEmulatorData() {
        val url = URL(
            "http://$firestoreHost:$firestorePort/emulator/v1/projects/$projectId/databases/$databaseId/documents"
        )
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "DELETE"
            connectTimeout = 10000
            readTimeout = 15000
        }
        conn.responseCode
        conn.disconnect()
    }
}
