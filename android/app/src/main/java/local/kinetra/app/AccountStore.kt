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
    val busy: Boolean = false, val error: Int? = null, val providers: Set<String> = emptySet(),
    val pendingSwitch: Boolean = false, val switchingToGuest: Boolean = false, val changingDiary: Boolean = false, val canAdoptGuest: Boolean = false, val reauthenticated: Boolean = false)

internal class AccountStore(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutable = MutableStateFlow(AccountState())
    val state = mutable.asStateFlow()
    private val commerceMutex = Mutex()
    private val accessMutex = Mutex()
    private var pendingUid: String? = null
    private enum class Purpose { SIGN_IN, LINK, REAUTHENTICATE }
    private var purpose = Purpose.SIGN_IN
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
        handleUser()
        auth?.addAuthStateListener { handleUser() }
    }
    private fun handleUser() {
        val user = auth?.currentUser
        if (user == null) {
            pendingUid = null
            mutable.value = AccountState(pendingSwitch = !AccountRouting.isGuest(context), switchingToGuest = true)
        } else if (!AccountRouting.matches(context, user.uid)) {
            pendingUid = user.uid
            mutable.value = AccountState(pendingSwitch = true, busy = state.value.busy, name = user.displayName,
                canAdoptGuest = AccountRouting.isGuest(context) && !AccountRouting.hasAccount(context, user.uid))
        } else {
            val changed = state.value.uid != user.uid
            mutable.value = mutable.value.copy(uid = user.uid, name = user.displayName,
                providers = user.providerData.map { it.providerId }.toSet(), pendingSwitch = false)
            if (changed) refreshAccess()
        }
    }
    fun clearError() { mutable.value = mutable.value.copy(error = null) }
    private suspend fun accept(credential: com.google.firebase.auth.AuthCredential) {
        val firebase = auth ?: error("Not configured")
        when (purpose) {
            Purpose.SIGN_IN -> firebase.signInWithCredential(credential).await()
            Purpose.LINK -> {
                check(firebase.currentUser?.uid == state.value.uid)
                firebase.currentUser!!.linkWithCredential(credential).await()
                firebase.currentUser!!.getIdToken(true).await()
            }
            Purpose.REAUTHENTICATE -> {
                check(firebase.currentUser?.uid == state.value.uid)
                firebase.currentUser!!.reauthenticate(credential).await()
                firebase.currentUser!!.getIdToken(true).await()
            }
        }
        val reauthenticated = purpose == Purpose.REAUTHENTICATE
        purpose = Purpose.SIGN_IN
        handleUser()
        mutable.value = mutable.value.copy(reauthenticated = reauthenticated, busy = false)
        if (state.value.uid != null) refreshAccess()
    }
    fun google(activity: ComponentActivity, link: Boolean = false, reauthenticate: Boolean = false) {
        if (state.value.busy) return
        if (auth == null || context.getString(R.string.google_web_client_id).isBlank()) { unavailable(); return }
        purpose = if (link) Purpose.LINK else if (reauthenticate) Purpose.REAUTHENTICATE else Purpose.SIGN_IN
        mutable.value = mutable.value.copy(busy = true, error = null)
        scope.launch {
            try {
                val option = GetGoogleIdOption.Builder().setServerClientId(context.getString(R.string.google_web_client_id))
                    .setFilterByAuthorizedAccounts(false).setAutoSelectEnabled(false).build()
                val result = CredentialManager.create(activity).getCredential(activity,
                    GetCredentialRequest.Builder().addCredentialOption(option).build())
                val credential = result.credential
                check(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL)
                accept(GoogleAuthProvider.getCredential(GoogleIdTokenCredential.createFrom(credential.data).idToken, null))
            } catch (_: GetCredentialCancellationException) { cancelled() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { failed(e) }
        }
    }
    @Suppress("DEPRECATION")
    fun facebook(activity: ComponentActivity, link: Boolean = false, reauthenticate: Boolean = false) {
        if (state.value.busy) return
        val appId = context.getString(R.string.facebook_app_id)
        val client = context.getString(R.string.facebook_client_token)
        if (auth == null || appId.isBlank() || client.isBlank()) { unavailable(); return }
        purpose = if (link) Purpose.LINK else if (reauthenticate) Purpose.REAUTHENTICATE else Purpose.SIGN_IN
        mutable.value = mutable.value.copy(busy = true, error = null)
        runCatching {
            FacebookSdk.setApplicationId(appId); FacebookSdk.setClientToken(client)
            FacebookSdk.setAutoLogAppEventsEnabled(false); FacebookSdk.setAdvertiserIDCollectionEnabled(false)
            FacebookSdk.sdkInitialize(context.applicationContext)
            LoginManager.getInstance().registerCallback(callbackManager, object : FacebookCallback<LoginResult> {
                override fun onSuccess(result: LoginResult) { scope.launch {
                    try { accept(FacebookAuthProvider.getCredential(result.accessToken.token)) }
                    catch (e: CancellationException) { throw e }
                    catch (e: Exception) { failed(e) }
                } }
                override fun onCancel() = cancelled()
                override fun onError(error: FacebookException) = failed(error)
            })
            LoginManager.getInstance().logOut() // Force an explicit identity choice, including reauthentication.
            LoginManager.getInstance().logInWithReadPermissions(activity, listOf("public_profile", "email"))
        }.onFailure { failed(it) }
    }
    suspend fun call(name: String, data: Map<String, Any> = emptyMap()): Map<*, *> {
        val uid = state.value.uid ?: error("Sign in required")
        return commerceMutex.withLock {
            check(auth?.currentUser?.uid == uid && state.value.uid == uid && AccountRouting.matches(context, uid))
            com.google.firebase.functions.FirebaseFunctions.getInstance("asia-southeast1")
                .getHttpsCallable(name).call(data).await().data as Map<*, *>
        }
    }
    fun refreshAccess() {
        val uid = state.value.uid ?: return
        scope.launch { accessMutex.withLock {
            try {
                val repo = (context.applicationContext as KinetraApp).repository
                repo.state.first { it.ready }
                val started = repo.state.value.journalAccess?.trialStartedUtcMs
                val data = if (started != null) call("startTrial", mapOf("firstWorkoutUtcMs" to started)) else call("getAccess")
                if (state.value.uid == uid) repo.submit { if (this@AccountStore.state.value.uid == uid) applyServerAccess(data) }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* Keep the bounded verified grant. GPS never waits for commerce. */ }
        } }
    }
    fun confirmSwitch(activity: ComponentActivity, adoptGuest: Boolean) {
        val target = pendingUid
        transition(activity) {
            AccountRouting.select(context, target, adoptGuest)
        }
    }
    fun cancelSwitch() {
        auth?.signOut(); pendingUid = null
        mutable.value = AccountState(pendingSwitch = !AccountRouting.isGuest(context), switchingToGuest = true)
    }
    fun signOut(activity: ComponentActivity) {
        transition(activity) {
            auth?.signOut()
            clearProviderSession(activity)
            AccountRouting.select(context, null)
        }
    }
    private fun transition(activity: ComponentActivity, action: suspend () -> Unit) {
        if (state.value.busy) return
        mutable.value = mutable.value.copy(busy = true, changingDiary = true, error = null)
        scope.launch {
            try {
                val repo = (context.applicationContext as KinetraApp).repository
                repo.state.first { it.ready }
                check(repo.state.value.current == null && !WorkoutGpsOwnership.active)
                AccountRouting.transitioning = true
                local.kinetra.app.sharing.ShareExports.cancelAndClear(context)
                withContext(Dispatchers.IO) { androidx.work.WorkManager.getInstance(context).cancelAllWork().result.get() }
                context.getSystemService(android.app.NotificationManager::class.java).cancelAll()
                KinetraWidgets.clear(context)
                action()
                AccountRouting.restart(activity)
            } catch (e: CancellationException) { AccountRouting.transitioning = false; throw e }
            catch (e: Exception) { AccountRouting.transitioning = false; failed(e) }
        }
    }
    fun deleteAccount(activity: ComponentActivity) {
        val uid = state.value.uid ?: return
        if (!state.value.reauthenticated) { mutable.value = mutable.value.copy(error = R.string.account_reauth_required); return }
        transition(activity) {
            val response = call("deleteAccount", mapOf("confirm" to true))
            check(response["deleted"] == true)
            AccountRouting.scheduleErase(context)
            auth?.signOut()
            clearProviderSession(activity)
            AccountRouting.forget(context, uid)
            AccountRouting.select(context, null)
        }
    }
    private suspend fun clearProviderSession(activity: ComponentActivity) {
        if (FacebookSdk.isInitialized()) LoginManager.getInstance().logOut()
        try { CredentialManager.create(activity).clearCredentialState(androidx.credentials.ClearCredentialStateRequest()) }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { /* Explicit account selection remains required on next sign-in. */ }
    }
    private fun cancelled() { purpose = Purpose.SIGN_IN; mutable.value = mutable.value.copy(busy = false) }
    private fun unavailable() { mutable.value = mutable.value.copy(error = R.string.auth_unavailable_body) }
    private fun failed(error: Throwable) {
        purpose = Purpose.SIGN_IN
        val message = when (error) {
            is com.google.firebase.auth.FirebaseAuthUserCollisionException -> R.string.account_link_collision
            is com.google.firebase.functions.FirebaseFunctionsException -> when ((error.details as? Map<*, *>)?.get("reason")) {
                "reauthenticate" -> R.string.account_reauth_required
                "deleting" -> R.string.account_delete_pending
                else -> if (error.code == com.google.firebase.functions.FirebaseFunctionsException.Code.UNAUTHENTICATED) R.string.account_reauth_required else R.string.membership_error
            }
            else -> R.string.account_action_failed
        }
        mutable.value = mutable.value.copy(busy = false, changingDiary = false, error = message)
    }
}
