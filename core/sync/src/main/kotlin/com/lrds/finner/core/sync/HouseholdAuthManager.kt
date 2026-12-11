package com.lrds.finner.core.sync

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.lrds.finner.core.domain.repository.HouseholdSessionRepository
import com.lrds.finner.core.model.AuthFailureReason
import com.lrds.finner.core.model.GoogleIdTokenPayload
import com.lrds.finner.core.model.HouseholdAuthException
import com.lrds.finner.core.model.HouseholdSession
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

@Singleton
@Suppress("TooGenericExceptionCaught")
class HouseholdAuthManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:FirebaseConfigured private val isFirebaseBuildConfigured: Boolean,
) : HouseholdSessionRepository {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _session = MutableStateFlow(loadInitialSession())
    override val session: StateFlow<HouseholdSession> = _session.asStateFlow()

    override val isFirebaseConfigured: Boolean
        get() = isFirebaseBuildConfigured && runCatching {
            FirebaseApp.getApps(context).isNotEmpty()
        }.getOrDefault(false)

    private val firebaseAuthOrNull: FirebaseAuth?
        get() {
            if (!isFirebaseConfigured) return null
            return try {
                FirebaseAuth.getInstance()
            } catch (e: Exception) {
                Log.w(TAG, "FirebaseAuth unavailable; using local profile session: ${e.message}")
                null
            }
        }

    private val firestoreOrNull: FirebaseFirestore?
        get() {
            if (!isFirebaseConfigured) return null
            return try {
                FirebaseFirestore.getInstance()
            } catch (_: Exception) {
                null
            }
        }

    private fun loadInitialSession(): HouseholdSession {
        val authUser = if (isFirebaseConfigured) {
            runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
        } else {
            null
        }

        val savedLocalUserId = prefs.getString(KEY_USER_ID, null) ?: run {
            val generated = "user_${UUID.randomUUID().toString().take(SHORT_USER_ID_LENGTH)}"
            prefs.edit().putString(KEY_USER_ID, generated).apply()
            generated
        }

        val savedDisplayName = prefs.getString(KEY_DISPLAY_NAME, null)
            ?: authUser?.displayName?.takeIf { it.isNotBlank() }
            ?: "Member 1"
        val savedHouseholdId = prefs.getString(KEY_HOUSEHOLD_ID, HouseholdSession.DEFAULT_HOUSEHOLD_ID)
            ?: HouseholdSession.DEFAULT_HOUSEHOLD_ID
        val savedHouseholdName = prefs.getString(KEY_HOUSEHOLD_NAME, HouseholdSession.DEFAULT_HOUSEHOLD_NAME)
            ?: HouseholdSession.DEFAULT_HOUSEHOLD_NAME

        return HouseholdSession(
            userId = authUser?.uid ?: savedLocalUserId,
            userDisplayName = savedDisplayName,
            userEmail = authUser?.email,
            householdId = savedHouseholdId,
            householdName = savedHouseholdName,
            isFirebaseAuthenticated = authUser != null,
        )
    }

    override fun getConfiguredWebClientId(): String? {
        val resId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName,
        )
        if (resId != 0) {
            val fromRes = context.getString(resId).trim()
            if (fromRes.isNotEmpty()) return fromRes
        }
        return prefs.getString(KEY_WEB_CLIENT_ID, null)?.takeIf { it.isNotBlank() }
    }

    override fun updateProfileAndWorkspace(
        displayName: String,
        householdId: String,
        householdName: String,
    ) {
        val cleanName = displayName.trim().ifEmpty { "Member" }
        val cleanHouseholdId = householdId.trim().lowercase().replace(" ", "_")
            .ifEmpty { HouseholdSession.DEFAULT_HOUSEHOLD_ID }
        val cleanHouseholdName = householdName.trim().ifEmpty { HouseholdSession.DEFAULT_HOUSEHOLD_NAME }

        prefs.edit()
            .putString(KEY_DISPLAY_NAME, cleanName)
            .putString(KEY_HOUSEHOLD_ID, cleanHouseholdId)
            .putString(KEY_HOUSEHOLD_NAME, cleanHouseholdName)
            .apply()

        _session.value = _session.value.copy(
            userDisplayName = cleanName,
            householdId = cleanHouseholdId,
            householdName = cleanHouseholdName,
        )
    }

    override suspend fun signInOrRegisterWithEmail(
        email: String,
        password: String,
        displayName: String,
        householdId: String,
    ): Result<HouseholdSession> {
        val auth = firebaseAuthOrNull
            ?: return Result.failure(HouseholdAuthException(AuthFailureReason.FIREBASE_NOT_CONFIGURED))

        return try {
            val authResult = try {
                auth.signInWithEmailAndPassword(email.trim(), password).await()
            } catch (_: Exception) {
                auth.createUserWithEmailAndPassword(email.trim(), password).await()
            }
            val user = authResult.user
            val uid = user?.uid ?: _session.value.userId
            val resolvedName = displayName.trim().ifEmpty {
                user?.displayName?.takeIf { it.isNotBlank() } ?: email.substringBefore("@")
            }

            updateProfileAndWorkspace(
                displayName = resolvedName,
                householdId = householdId,
                householdName = _session.value.householdName,
            )
            ensureHouseholdMembershipInFirestore(
                uid = uid,
                householdId = _session.value.householdId,
                householdName = _session.value.householdName,
            )

            val updated = _session.value.copy(
                userId = uid,
                userDisplayName = resolvedName,
                userEmail = user?.email ?: email.trim(),
                isFirebaseAuthenticated = true,
            )
            _session.value = updated
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun signInWithGoogle(
        customWebClientId: String?,
        displayName: String,
        householdId: String,
        fetchGoogleIdToken: suspend (webClientId: String) -> Result<GoogleIdTokenPayload>,
    ): Result<HouseholdSession> {
        val auth = firebaseAuthOrNull
            ?: return Result.failure(HouseholdAuthException(AuthFailureReason.FIREBASE_NOT_CONFIGURED))

        val resolvedWebClientId = customWebClientId?.trim()?.takeIf { it.isNotEmpty() }
            ?: getConfiguredWebClientId()
            ?: return Result.failure(HouseholdAuthException(AuthFailureReason.MISSING_WEB_CLIENT_ID))

        prefs.edit().putString(KEY_WEB_CLIENT_ID, resolvedWebClientId).apply()

        val tokenPayload = fetchGoogleIdToken(resolvedWebClientId).getOrElse { error ->
            return Result.failure(error)
        }

        return try {
            val firebaseCredential = GoogleAuthProvider.getCredential(tokenPayload.idToken, null)
            val authResult = auth.signInWithCredential(firebaseCredential).await()
            val user = authResult.user
            val uid = user?.uid ?: _session.value.userId
            val resolvedName = user?.displayName?.takeIf { it.isNotBlank() }
                ?: tokenPayload.displayName?.takeIf { it.isNotBlank() }
                ?: displayName.trim().ifEmpty { "Member" }

            updateProfileAndWorkspace(
                displayName = resolvedName,
                householdId = householdId,
                householdName = _session.value.householdName,
            )
            ensureHouseholdMembershipInFirestore(
                uid = uid,
                householdId = _session.value.householdId,
                householdName = _session.value.householdName,
            )

            val updated = _session.value.copy(
                userId = uid,
                userDisplayName = resolvedName,
                userEmail = user?.email,
                isFirebaseAuthenticated = true,
            )
            _session.value = updated
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun ensureHouseholdMembershipInFirestore(
        uid: String,
        householdId: String,
        householdName: String,
    ) {
        val db = firestoreOrNull ?: return
        try {
            val docRef = db.collection("households").document(householdId)
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) {
                val newHousehold = mapOf(
                    "name" to householdName,
                    "ownerUid" to uid,
                    "memberUids" to listOf(uid),
                    "updatedAtEpochMillis" to System.currentTimeMillis(),
                )
                docRef.set(newHousehold).await()
            } else {
                docRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "updatedAtEpochMillis" to System.currentTimeMillis(),
                    ),
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Deferred household document registration for $householdId", e)
        }
    }

    override fun signOut() {
        firebaseAuthOrNull?.signOut()
        _session.value = loadInitialSession().copy(isFirebaseAuthenticated = false, userEmail = null)
    }

    override fun loadAvailableYears(): List<Int> {
        val currentYear = LocalDate.now().year
        val raw = prefs.getString(KEY_AVAILABLE_YEARS, null)
        if (raw.isNullOrBlank()) {
            return listOf(currentYear)
        }
        val parsed = raw.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .distinct()
            .sorted()
        return if (parsed.isEmpty()) listOf(currentYear) else parsed
    }

    override fun saveAvailableYears(years: List<Int>) {
        val clean = years.distinct().sorted()
        prefs.edit().putString(KEY_AVAILABLE_YEARS, clean.joinToString(",")).apply()
    }

    override fun getStartMonthForYear(year: Int): Int {
        val now = LocalDate.now()
        val initialYear = prefs.getInt(KEY_INITIAL_YEAR, -1).let { saved ->
            if (saved == -1) {
                prefs.edit()
                    .putInt(KEY_INITIAL_YEAR, now.year)
                    .putInt(KEY_INITIAL_START_MONTH, now.monthValue)
                    .apply()
                now.year
            } else {
                saved
            }
        }
        val initialStartMonth = prefs.getInt(KEY_INITIAL_START_MONTH, now.monthValue).coerceIn(1, DECEMBER_MONTH)
        return if (year == initialYear) initialStartMonth else 1
    }

    companion object {
        private const val TAG = "HouseholdAuthManager"
        private const val PREFS_NAME = "finner_household_prefs"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_DISPLAY_NAME = "display_name"
        private const val KEY_HOUSEHOLD_ID = "household_id"
        private const val KEY_HOUSEHOLD_NAME = "household_name"
        private const val KEY_WEB_CLIENT_ID = "web_client_id"
        private const val KEY_AVAILABLE_YEARS = "available_years"
        private const val KEY_INITIAL_YEAR = "initial_year"
        private const val KEY_INITIAL_START_MONTH = "initial_start_month"
        private const val SHORT_USER_ID_LENGTH = 8
        private const val DECEMBER_MONTH = 12
    }
}
