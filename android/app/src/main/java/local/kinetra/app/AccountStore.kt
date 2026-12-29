package local.kinetra.app

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FacebookAuthProvider
import com.google.firebase.auth.GoogleAuthProvider
import com.facebook.*
import com.facebook.login.LoginManager
import com.facebook.login.LoginResult
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

internal data class AccountState(val uid: String? = null, val name: String? = null,
    val busy: Boolean = false, val error: Int? = null)

/** Identity is separate from the existing device diary. Never change its DB/media owner silently. */
internal class AccountStore(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = context.getSharedPreferences("account_binding", Context.MODE_PRIVATE)
    private val mutable = MutableStateFlow(AccountState())
    val state = mutable.asStateFlow()
    private val accessMutex = Mutex()
    private val commerceMutex = Mutex()
    val callbackManager: CallbackManager = CallbackManager.Factory.create()
    private val auth: FirebaseAuth? = runCatching {
        val appId = context.getString(R.string.firebase_app_id)
        val key = context.getString(R.string.firebase_api_key)
        val project = context.getString(R.string.firebase_project_id)
        if (appId.isBlank() || key.isBlank() || project.isBlank()) null else {
            val app = FirebaseApp.getApps(context).firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
                ?: FirebaseApp.initializeApp(context, FirebaseOptions.Builder().setApplicationId(appId)
                    .setApiKey(key).setProjectId(project).build())
            installCommerceAppCheck(app)
            FirebaseAuth.getInstance(app)
        }
    }.getOrNull()
    init {
        auth?.addAuthStateListener { firebase ->
            val user = firebase.currentUser
            val bound = prefs.getString("diaryAccount", null)
            if (user != null && bound != null && bound != user.uid) {
                firebase.signOut()
                mutable.value = AccountState(error = R.string.account_bound_error)
            } else {
                // Pin this local diary to its first signed-in identity. No destructive migration.
                if (user != null && bound == null) prefs.edit().putString("diaryAccount", user.uid).apply()
                val changed = mutable.value.uid != user?.uid
                mutable.value = mutable.value.copy(uid = user?.uid, name = user?.displayName, busy = false)
                if (user != null && changed) refreshAccess()
            }
        }
    }
    fun clearError() { mutable.value = mutable.value.copy(error = null) }
    fun google(activity: ComponentActivity) {
        if (mutable.value.busy) return
        if (auth == null || context.getString(R.string.google_web_client_id).isBlank()) { unavailable(); return }
        mutable.value = mutable.value.copy(busy = true, error = null)
        scope.launch {
            try {
                val option = GetGoogleIdOption.Builder().setServerClientId(context.getString(R.string.google_web_client_id))
                    .setFilterByAuthorizedAccounts(false).setAutoSelectEnabled(false).build()
                val result = CredentialManager.create(activity).getCredential(activity,
                    GetCredentialRequest.Builder().addCredentialOption(option).build())
                val credential = result.credential
                check(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)
                val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
            } catch (_: GetCredentialCancellationException) { mutable.value = mutable.value.copy(busy = false) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { failed() }
        }
    }
    @Suppress("DEPRECATION")
    fun facebook(activity: ComponentActivity) {
        if (mutable.value.busy) return
        val appId = context.getString(R.string.facebook_app_id)
        val client = context.getString(R.string.facebook_client_token)
        if (auth == null || appId.isBlank() || client.isBlank()) { unavailable(); return }
        mutable.value = mutable.value.copy(busy = true, error = null)
        runCatching {
            FacebookSdk.setApplicationId(appId)
            FacebookSdk.setClientToken(client)
            FacebookSdk.setAutoLogAppEventsEnabled(false)
            FacebookSdk.setAdvertiserIDCollectionEnabled(false)
            FacebookSdk.sdkInitialize(context.applicationContext)
            LoginManager.getInstance().registerCallback(callbackManager, object : FacebookCallback<LoginResult> {
                override fun onSuccess(result: LoginResult) {
                    scope.launch {
                        try { auth.signInWithCredential(FacebookAuthProvider.getCredential(result.accessToken.token)).await() }
                        catch (e: CancellationException) { throw e }
                        catch (_: Exception) { failed() }
                    }
                }
                override fun onCancel() { mutable.value = mutable.value.copy(busy = false) }
                override fun onError(error: FacebookException) { failed() }
            })
            LoginManager.getInstance().logInWithReadPermissions(activity, listOf("public_profile", "email"))
        }.onFailure { failed() }
    }
    suspend fun call(name: String, data: Map<String, Any> = emptyMap()): Map<*, *> {
        val uid = state.value.uid ?: error("Sign in required")
        return commerceMutex.withLock {
            check(auth?.currentUser?.uid == uid && state.value.uid == uid)
            com.google.firebase.functions.FirebaseFunctions.getInstance("asia-southeast1")
                .getHttpsCallable(name).call(data).await().data as Map<*, *>
        }
    }
    fun refreshAccess() {
        val uid = state.value.uid ?: return
        scope.launch {
            accessMutex.withLock {
                try {
                    val data = call("getAccess")
                    if (state.value.uid != uid) return@withLock
                    val serverNow = (data["serverNow"] as? Number)?.toLong() ?: return@withLock
                    val until = (data["leaseUntil"] as? Number)?.toLong() ?: 0L
                    val repo = (context.applicationContext as KinetraApp).repository
                    repo.state.first { it.ready }
                    repo.submit {
                        if (state.value.ready && this@AccountStore.state.value.uid == uid)
                            applyVerifiedMembership(if (data["active"] == true) until else 0L, serverNow)
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { /* Keep the existing bounded offline lease; tracking is unaffected. */ }
            }
        }
    }
    fun signOut() {
        auth?.signOut()
        if (FacebookSdk.isInitialized()) LoginManager.getInstance().logOut()
        // The diary stays on this device and retains its original account binding.
        mutable.value = AccountState()
        (context.applicationContext as KinetraApp).repository.submit { applyVerifiedMembership(0, System.currentTimeMillis()) }
    }
    private fun unavailable() { mutable.value = mutable.value.copy(error = R.string.auth_unavailable_body) }
    private fun failed() { mutable.value = mutable.value.copy(busy = false, error = R.string.account_signin_failed) }
}
