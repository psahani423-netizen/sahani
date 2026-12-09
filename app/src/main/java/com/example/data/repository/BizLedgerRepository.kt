package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.R
import com.example.data.model.Business
import com.example.data.model.BusinessType
import com.example.data.model.ClientRecord
import com.example.data.model.ParlourAppointment
import com.example.data.model.ParlourBooking
import com.example.data.model.ParlourStudent
import com.example.data.model.PaymentDirection
import com.example.data.model.PaymentMode
import com.example.data.model.PaymentPartyType
import com.example.data.model.PaymentRecord
import com.example.data.model.UserProfile
import com.example.data.model.VendorProject
import com.example.data.model.VendorRecord
import com.example.data.model.WorkStatus
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.data.util.Formatters
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private val Context.bizPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "bizledger_prefs")

class BizLedgerRepository(
    private val db: FirebaseFirestore,
    private val dataStore: DataStore<Preferences>,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ).apply {
            try {
                firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                }
            } catch (_: IllegalStateException) {
                // Settings already applied
            }
        },
        dataStore = context.applicationContext.bizPrefsDataStore
    )

    companion object {
        const val SAHANI_INTERIORS_ID = "sahani_interiors"
        const val PRIYANSHI_PARLOUR_ID = "priyanshi_parlour"
        private val KEY_LAST_BUSINESS_ID = stringPreferencesKey("last_business_id")
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeLastBusinessId(): Flow<String?> =
        dataStore.data.map { it[KEY_LAST_BUSINESS_ID] }

    suspend fun saveLastBusinessId(businessId: String) {
        dataStore.edit { it[KEY_LAST_BUSINESS_ID] = businessId }
    }

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, op: OperationType, path: String): Flow<T> =
        this.catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    private fun appendExtraSummary(existingSummary: String, itemTitle: String, amount: Double): String {
        val entry = "${itemTitle.trim()} (+${Formatters.formatInr(amount)})"
        val combined = if (existingSummary.isBlank()) entry else "$existingSummary; $entry"
        return combined.take(600)
    }

    // --- User Profile ---
    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId).snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logFirestoreErrors(userId, OperationType.GET, path)
        )
    }

    suspend fun createUserProfile(
        phoneNumber: String,
        recoveryEmail: String,
        pinSalt: String,
        pinHash: String,
        pinLength: Int
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            userDoc(uid).set(
                mapOf(
                    "userId" to uid,
                    "phoneNumber" to phoneNumber.trim(),
                    "recoveryEmail" to recoveryEmail.trim().lowercase(),
                    "pinSalt" to pinSalt,
                    "pinHash" to pinHash,
                    "pinLength" to pinLength.toLong(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserPinAndRecovery(
        phoneNumber: String? = null,
        recoveryEmail: String? = null,
        pinSalt: String? = null,
        pinHash: String? = null,
        pinLength: Int? = null
    ): Result<Unit> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (phoneNumber != null) updates["phoneNumber"] = phoneNumber.trim()
            if (recoveryEmail != null) updates["recoveryEmail"] = recoveryEmail.trim().lowercase()
            if (pinSalt != null) updates["pinSalt"] = pinSalt
            if (pinHash != null) updates["pinHash"] = pinHash
            if (pinLength != null) updates["pinLength"] = pinLength.toLong()
            userDoc(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- Businesses ---
    fun observeBusinesses(userId: String): Flow<List<Business>> = flow {
        val path = "users/$userId/businesses"
        emitAll(
            userDoc(userId).collection("businesses")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Business::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<Business> { it.id == SAHANI_INTERIORS_ID }
                                .thenByDescending { it.id == PRIYANSHI_PARLOUR_ID }
                                .thenBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                        )
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun ensureDefaultBusinesses(): Result<Unit> {
        var docPath = "users/unauthenticated/businesses"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/businesses"
            val existingSnap = userDoc(uid).collection("businesses").get().await()
            if (!existingSnap.isEmpty) return Result.success(Unit)

            val batch = db.batch()
            batch.set(
                userDoc(uid).collection("businesses").document(SAHANI_INTERIORS_ID),
                mapOf(
                    "userId" to uid,
                    "name" to "Sahani Interiors",
                    "type" to BusinessType.INTERIOR.name,
                    "address" to "300, Thanisandra Main Road, Ashwath Nagar, Sinthan Nagar, Bengaluru, Karnataka 560077",
                    "phone" to "7080074493",
                    "email" to "psahani423@gmail.com",
                    "tagline" to "Interior Contractor & Turnkey Works",
                    "preset" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                userDoc(uid).collection("businesses").document(PRIYANSHI_PARLOUR_ID),
                mapOf(
                    "userId" to uid,
                    "name" to "Priyanshi Beauty Parlour & Training Center",
                    "type" to BusinessType.PARLOUR.name,
                    "address" to "Pathanpur, Uska Raja, Uska Bazar, Naugarh, Siddharth Nagar, Uttar Pradesh 272208",
                    "phone" to "9170434959",
                    "email" to "psahani423@gmail.com",
                    "tagline" to "Bridal Studio & Beauty Academy",
                    "preset" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addBusiness(
        name: String,
        type: BusinessType,
        address: String,
        phone: String,
        email: String,
        tagline: String
    ): Result<String> {
        var docPath = "users/unauthenticated/businesses"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("businesses").document()
            docPath = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "name" to name.trim().take(120),
                    "type" to type.name,
                    "address" to address.trim().take(300),
                    "phone" to phone.trim().take(25),
                    "email" to email.trim().take(160),
                    "tagline" to tagline.trim().take(160),
                    "preset" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBusiness(
        businessId: String,
        name: String,
        type: BusinessType,
        address: String,
        phone: String,
        email: String,
        tagline: String
    ): Result<Unit> {
        var docPath = "users/unauthenticated/businesses/$businessId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("businesses").document(businessId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "name" to name.trim().take(120),
                    "type" to type.name,
                    "address" to address.trim().take(300),
                    "phone" to phone.trim().take(25),
                    "email" to email.trim().take(160),
                    "tagline" to tagline.trim().take(160),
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

    // --- Clients (Interior / Custom) ---
    fun observeClients(userId: String, businessId: String): Flow<List<ClientRecord>> = flow {
        val path = "users/$userId/clients"
        emitAll(
            userDoc(userId).collection("clients")
                .whereEqualTo("businessId", businessId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ClientRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.workDate }
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun saveClient(
        businessId: String,
        existingId: String?,
        name: String,
        phone: String,
        workType: String,
        workDescription: String,
        workDate: String,
        totalAmount: Double,
        extraAmount: Double,
        extraItemsSummary: String,
        receivedAmount: Double,
        status: WorkStatus
    ): Result<Unit> {
        var docPath = "users/unauthenticated/clients"
        return try {
            val uid = requireUserId()
            if (existingId.isNullOrBlank()) {
                val ref = userDoc(uid).collection("clients").document()
                docPath = ref.path
                val batch = db.batch()
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "businessId" to businessId,
                        "name" to name.trim().take(120),
                        "phone" to phone.trim().take(25),
                        "workType" to workType.trim().ifBlank { "Interior Contracting" }.take(100),
                        "workDescription" to workDescription.trim().take(400),
                        "workDate" to workDate,
                        "totalAmount" to totalAmount.coerceAtLeast(0.0),
                        "extraAmount" to extraAmount.coerceAtLeast(0.0),
                        "extraItemsSummary" to extraItemsSummary.trim().take(600),
                        "receivedAmount" to receivedAmount.coerceAtLeast(0.0),
                        "status" to status.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (receivedAmount > 0.0) {
                    val payRef = userDoc(uid).collection("payments").document()
                    batch.set(
                        payRef,
                        mapOf(
                            "userId" to uid,
                            "businessId" to businessId,
                            "direction" to PaymentDirection.INCOMING.name,
                            "partyType" to PaymentPartyType.CLIENT.name,
                            "partyId" to ref.id,
                            "partyName" to name.trim().take(120),
                            "projectRef" to "${workType.trim()} — ${workDescription.trim().ifBlank { "Client Work" }}".take(200),
                            "paymentDate" to workDate,
                            "amount" to receivedAmount,
                            "paymentMode" to PaymentMode.UPI.name,
                            "notes" to "Initial client receipt",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            } else {
                val ref = userDoc(uid).collection("clients").document(existingId)
                docPath = ref.path
                ref.update(
                    mapOf(
                        "name" to name.trim().take(120),
                        "phone" to phone.trim().take(25),
                        "workType" to workType.trim().ifBlank { "Interior Contracting" }.take(100),
                        "workDescription" to workDescription.trim().take(400),
                        "workDate" to workDate,
                        "totalAmount" to totalAmount.coerceAtLeast(0.0),
                        "extraAmount" to extraAmount.coerceAtLeast(0.0),
                        "extraItemsSummary" to extraItemsSummary.trim().take(600),
                        "receivedAmount" to receivedAmount.coerceAtLeast(0.0),
                        "status" to status.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addExtraToClient(client: ClientRecord, itemTitle: String, extraAmount: Double): Result<Unit> {
        var docPath = "users/unauthenticated/clients/${client.id}"
        return try {
            val uid = requireUserId()
            require(extraAmount > 0.0) { "Extra work amount must be greater than ₹0." }
            val ref = userDoc(uid).collection("clients").document(client.id)
            docPath = ref.path
            ref.update(
                mapOf(
                    "extraAmount" to (client.extraAmount + extraAmount).coerceAtLeast(0.0),
                    "extraItemsSummary" to appendExtraSummary(client.extraItemsSummary, itemTitle, extraAmount),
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

    suspend fun updateClientStatus(clientId: String, status: WorkStatus): Result<Unit> {
        var docPath = "users/unauthenticated/clients/$clientId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("clients").document(clientId)
            docPath = ref.path
            ref.update(mapOf("status" to status.name, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteClientCascade(clientId: String): Result<Unit> {
        var docPath = "users/unauthenticated/clients/$clientId"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/clients/$clientId"
            val linkedPayments = userDoc(uid).collection("payments")
                .whereEqualTo("partyId", clientId).get().await()
            val linkedVendorProjects = userDoc(uid).collection("vendor_projects")
                .whereEqualTo("clientId", clientId).get().await()

            val batch = db.batch()
            batch.delete(userDoc(uid).collection("clients").document(clientId))
            linkedPayments.documents.forEach { batch.delete(it.reference) }
            for (vpDoc in linkedVendorProjects.documents) {
                batch.delete(vpDoc.reference)
                val vpPayments = userDoc(uid).collection("payments")
                    .whereEqualTo("partyId", vpDoc.id).get().await()
                vpPayments.documents.forEach { batch.delete(it.reference) }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Vendors & Vendor Projects ---
    fun observeVendors(userId: String, businessId: String): Flow<List<VendorRecord>> = flow {
        val path = "users/$userId/vendors"
        emitAll(
            userDoc(userId).collection("vendors")
                .whereEqualTo("businessId", businessId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VendorRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.name.lowercase() }
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    fun observeVendorProjects(userId: String, businessId: String): Flow<List<VendorProject>> = flow {
        val path = "users/$userId/vendor_projects"
        emitAll(
            userDoc(userId).collection("vendor_projects")
                .whereEqualTo("businessId", businessId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(VendorProject::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.assignedDate }
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun saveVendor(
        businessId: String,
        existingId: String?,
        name: String,
        phone: String,
        specialty: String
    ): Result<String> {
        var docPath = "users/unauthenticated/vendors"
        return try {
            val uid = requireUserId()
            if (existingId.isNullOrBlank()) {
                val ref = userDoc(uid).collection("vendors").document()
                docPath = ref.path
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "businessId" to businessId,
                        "name" to name.trim().take(120),
                        "phone" to phone.trim().take(25),
                        "specialty" to specialty.trim().ifBlank { "Interior Contracting" }.take(120),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(ref.id)
            } else {
                val ref = userDoc(uid).collection("vendors").document(existingId)
                docPath = ref.path
                ref.update(
                    mapOf(
                        "name" to name.trim().take(120),
                        "phone" to phone.trim().take(25),
                        "specialty" to specialty.trim().ifBlank { "Interior Contracting" }.take(120),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(existingId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteVendorCascade(vendorId: String): Result<Unit> {
        var docPath = "users/unauthenticated/vendors/$vendorId"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/vendors/$vendorId"
            val vProjects = userDoc(uid).collection("vendor_projects")
                .whereEqualTo("vendorId", vendorId).get().await()
            val batch = db.batch()
            batch.delete(userDoc(uid).collection("vendors").document(vendorId))
            for (vpDoc in vProjects.documents) {
                batch.delete(vpDoc.reference)
                val vpPays = userDoc(uid).collection("payments")
                    .whereEqualTo("partyId", vpDoc.id).get().await()
                vpPays.documents.forEach { batch.delete(it.reference) }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveVendorProject(
        businessId: String,
        existingId: String?,
        vendor: VendorRecord,
        clientId: String,
        clientName: String,
        workType: String,
        workNote: String,
        assignedDate: String,
        assignedValue: Double,
        paidAmount: Double,
        status: WorkStatus
    ): Result<Unit> {
        var docPath = "users/unauthenticated/vendor_projects"
        return try {
            val uid = requireUserId()
            if (existingId.isNullOrBlank()) {
                val ref = userDoc(uid).collection("vendor_projects").document()
                docPath = ref.path
                val batch = db.batch()
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "businessId" to businessId,
                        "vendorId" to vendor.id,
                        "vendorName" to vendor.name.take(120),
                        "vendorPhone" to vendor.phone.take(25),
                        "clientId" to clientId.take(128),
                        "clientName" to clientName.trim().take(120),
                        "workType" to workType.trim().ifBlank { vendor.specialty }.take(100),
                        "workNote" to workNote.trim().take(400),
                        "assignedDate" to assignedDate,
                        "assignedValue" to assignedValue.coerceAtLeast(0.0),
                        "paidAmount" to paidAmount.coerceAtLeast(0.0),
                        "status" to status.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (paidAmount > 0.0) {
                    val payRef = userDoc(uid).collection("payments").document()
                    batch.set(
                        payRef,
                        mapOf(
                            "userId" to uid,
                            "businessId" to businessId,
                            "direction" to PaymentDirection.OUTGOING.name,
                            "partyType" to PaymentPartyType.VENDOR.name,
                            "partyId" to ref.id,
                            "partyName" to vendor.name.take(120),
                            "projectRef" to "${clientName.trim()} (${workType.trim()})".take(200),
                            "paymentDate" to assignedDate,
                            "amount" to paidAmount,
                            "paymentMode" to PaymentMode.UPI.name,
                            "notes" to "Initial vendor payout",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            } else {
                val ref = userDoc(uid).collection("vendor_projects").document(existingId)
                docPath = ref.path
                ref.update(
                    mapOf(
                        "vendorName" to vendor.name.take(120),
                        "vendorPhone" to vendor.phone.take(25),
                        "clientId" to clientId.take(128),
                        "clientName" to clientName.trim().take(120),
                        "workType" to workType.trim().ifBlank { vendor.specialty }.take(100),
                        "workNote" to workNote.trim().take(400),
                        "assignedDate" to assignedDate,
                        "assignedValue" to assignedValue.coerceAtLeast(0.0),
                        "paidAmount" to paidAmount.coerceAtLeast(0.0),
                        "status" to status.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateVendorProjectStatus(projectId: String, status: WorkStatus): Result<Unit> {
        var docPath = "users/unauthenticated/vendor_projects/$projectId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("vendor_projects").document(projectId)
            docPath = ref.path
            ref.update(mapOf("status" to status.name, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteVendorProjectCascade(projectId: String): Result<Unit> {
        var docPath = "users/unauthenticated/vendor_projects/$projectId"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/vendor_projects/$projectId"
            val linkedPays = userDoc(uid).collection("payments")
                .whereEqualTo("partyId", projectId).get().await()
            val batch = db.batch()
            batch.delete(userDoc(uid).collection("vendor_projects").document(projectId))
            linkedPays.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Unified Payments Ledger ---
    fun observePayments(userId: String, businessId: String): Flow<List<PaymentRecord>> = flow {
        val path = "users/$userId/payments"
        emitAll(
            userDoc(userId).collection("payments")
                .whereEqualTo("businessId", businessId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<PaymentRecord> { it.paymentDate }
                                .thenByDescending { it.createdAt?.seconds ?: 0L }
                        )
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun addPaymentWithBalanceSync(
        businessId: String,
        direction: PaymentDirection,
        partyType: PaymentPartyType,
        partyId: String,
        partyName: String,
        projectRef: String,
        paymentDate: String,
        amount: Double,
        paymentMode: PaymentMode,
        notes: String
    ): Result<Unit> {
        var docPath = "users/unauthenticated/payments"
        return try {
            val uid = requireUserId()
            require(amount > 0.0) { "Payment amount must be greater than ₹0." }
            val payRef = userDoc(uid).collection("payments").document()
            docPath = payRef.path

            val linkedRef = resolveLinkedDocRef(uid, partyType, partyId)
            val linkedSnap = linkedRef?.get()?.await()

            val batch = db.batch()
            batch.set(
                payRef,
                mapOf(
                    "userId" to uid,
                    "businessId" to businessId,
                    "direction" to direction.name,
                    "partyType" to partyType.name,
                    "partyId" to partyId.take(128),
                    "partyName" to partyName.trim().take(120),
                    "projectRef" to projectRef.trim().take(200),
                    "paymentDate" to paymentDate,
                    "amount" to amount,
                    "paymentMode" to paymentMode.name,
                    "notes" to notes.trim().take(400),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (linkedRef != null && linkedSnap != null && linkedSnap.exists()) {
                val field = balanceFieldFor(partyType)
                val currentVal = linkedSnap.getDouble(field) ?: 0.0
                batch.update(
                    linkedRef,
                    mapOf(field to (currentVal + amount).coerceAtLeast(0.0), "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePaymentWithBalanceSync(
        original: PaymentRecord,
        direction: PaymentDirection,
        partyType: PaymentPartyType,
        partyId: String,
        partyName: String,
        projectRef: String,
        paymentDate: String,
        amount: Double,
        paymentMode: PaymentMode,
        notes: String
    ): Result<Unit> {
        var docPath = "users/unauthenticated/payments/${original.id}"
        return try {
            val uid = requireUserId()
            require(amount > 0.0) { "Payment amount must be greater than ₹0." }
            val payRef = userDoc(uid).collection("payments").document(original.id)
            docPath = payRef.path

            val oldLinkedRef = resolveLinkedDocRef(uid, original.paymentPartyType, original.partyId)
            val newLinkedRef = resolveLinkedDocRef(uid, partyType, partyId)
            val sameTarget = oldLinkedRef?.path == newLinkedRef?.path

            val batch = db.batch()
            batch.update(
                payRef,
                mapOf(
                    "direction" to direction.name,
                    "partyType" to partyType.name,
                    "partyId" to partyId.take(128),
                    "partyName" to partyName.trim().take(120),
                    "projectRef" to projectRef.trim().take(200),
                    "paymentDate" to paymentDate,
                    "amount" to amount,
                    "paymentMode" to paymentMode.name,
                    "notes" to notes.trim().take(400),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            if (sameTarget && newLinkedRef != null) {
                val snap = newLinkedRef.get().await()
                if (snap.exists()) {
                    val field = balanceFieldFor(partyType)
                    val cur = snap.getDouble(field) ?: 0.0
                    batch.update(newLinkedRef, mapOf(field to (cur - original.amount + amount).coerceAtLeast(0.0), "updatedAt" to FieldValue.serverTimestamp()))
                }
            } else {
                if (oldLinkedRef != null) {
                    val oldSnap = oldLinkedRef.get().await()
                    if (oldSnap.exists()) {
                        val field = balanceFieldFor(original.paymentPartyType)
                        val cur = oldSnap.getDouble(field) ?: 0.0
                        batch.update(oldLinkedRef, mapOf(field to (cur - original.amount).coerceAtLeast(0.0), "updatedAt" to FieldValue.serverTimestamp()))
                    }
                }
                if (newLinkedRef != null) {
                    val newSnap = newLinkedRef.get().await()
                    if (newSnap.exists()) {
                        val field = balanceFieldFor(partyType)
                        val cur = newSnap.getDouble(field) ?: 0.0
                        batch.update(newLinkedRef, mapOf(field to (cur + amount).coerceAtLeast(0.0), "updatedAt" to FieldValue.serverTimestamp()))
                    }
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePaymentWithBalanceSync(payment: PaymentRecord): Result<Unit> {
        var docPath = "users/unauthenticated/payments/${payment.id}"
        return try {
            val uid = requireUserId()
            val payRef = userDoc(uid).collection("payments").document(payment.id)
            docPath = payRef.path

            val linkedRef = resolveLinkedDocRef(uid, payment.paymentPartyType, payment.partyId)
            val linkedSnap = linkedRef?.get()?.await()

            val batch = db.batch()
            batch.delete(payRef)
            if (linkedRef != null && linkedSnap != null && linkedSnap.exists()) {
                val field = balanceFieldFor(payment.paymentPartyType)
                val cur = linkedSnap.getDouble(field) ?: 0.0
                batch.update(linkedRef, mapOf(field to (cur - payment.amount).coerceAtLeast(0.0), "updatedAt" to FieldValue.serverTimestamp()))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun resolveLinkedDocRef(uid: String, partyType: PaymentPartyType, partyId: String) =
        if (partyId.isBlank()) null
        else when (partyType) {
            PaymentPartyType.CLIENT -> userDoc(uid).collection("clients").document(partyId)
            PaymentPartyType.VENDOR -> userDoc(uid).collection("vendor_projects").document(partyId)
            PaymentPartyType.BOOKING -> userDoc(uid).collection("parlour_bookings").document(partyId)
            PaymentPartyType.APPOINTMENT -> userDoc(uid).collection("parlour_appointments").document(partyId)
            PaymentPartyType.STUDENT -> userDoc(uid).collection("parlour_students").document(partyId)
            PaymentPartyType.STAFF, PaymentPartyType.EXPENSE -> null
        }

    private fun balanceFieldFor(partyType: PaymentPartyType): String = when (partyType) {
        PaymentPartyType.CLIENT -> "receivedAmount"
        else -> "paidAmount"
    }

    // --- Beauty Parlour Bookings ---
    fun observeParlourBookings(userId: String, businessId: String): Flow<List<ParlourBooking>> = flow {
        val path = "users/$userId/parlour_bookings"
        emitAll(
            userDoc(userId).collection("parlour_bookings")
                .whereEqualTo("businessId", businessId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ParlourBooking::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.bookingDate }
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun saveParlourBooking(
        businessId: String,
        existingId: String?,
        clientName: String,
        phone: String,
        serviceType: String,
        service: String,
        bookingDate: String,
        totalAmount: Double,
        extraAmount: Double,
        extraItemsSummary: String,
        paidAmount: Double,
        status: WorkStatus
    ): Result<Unit> {
        var docPath = "users/unauthenticated/parlour_bookings"
        return try {
            val uid = requireUserId()
            if (existingId.isNullOrBlank()) {
                val ref = userDoc(uid).collection("parlour_bookings").document()
                docPath = ref.path
                val batch = db.batch()
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "businessId" to businessId,
                        "clientName" to clientName.trim().take(120),
                        "phone" to phone.trim().take(25),
                        "serviceType" to serviceType.trim().ifBlank { "Bridal Makeup" }.take(100),
                        "service" to service.trim().take(200),
                        "bookingDate" to bookingDate,
                        "totalAmount" to totalAmount.coerceAtLeast(0.0),
                        "extraAmount" to extraAmount.coerceAtLeast(0.0),
                        "extraItemsSummary" to extraItemsSummary.trim().take(600),
                        "paidAmount" to paidAmount.coerceAtLeast(0.0),
                        "status" to status.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (paidAmount > 0.0) {
                    val payRef = userDoc(uid).collection("payments").document()
                    batch.set(
                        payRef,
                        mapOf(
                            "userId" to uid,
                            "businessId" to businessId,
                            "direction" to PaymentDirection.INCOMING.name,
                            "partyType" to PaymentPartyType.BOOKING.name,
                            "partyId" to ref.id,
                            "partyName" to clientName.trim().take(120),
                            "projectRef" to "${serviceType.trim()} — ${service.trim()}".take(200),
                            "paymentDate" to bookingDate,
                            "amount" to paidAmount,
                            "paymentMode" to PaymentMode.UPI.name,
                            "notes" to "Booking advance / payment",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            } else {
                val ref = userDoc(uid).collection("parlour_bookings").document(existingId)
                docPath = ref.path
                ref.update(
                    mapOf(
                        "clientName" to clientName.trim().take(120),
                        "phone" to phone.trim().take(25),
                        "serviceType" to serviceType.trim().ifBlank { "Bridal Makeup" }.take(100),
                        "service" to service.trim().take(200),
                        "bookingDate" to bookingDate,
                        "totalAmount" to totalAmount.coerceAtLeast(0.0),
                        "extraAmount" to extraAmount.coerceAtLeast(0.0),
                        "extraItemsSummary" to extraItemsSummary.trim().take(600),
                        "paidAmount" to paidAmount.coerceAtLeast(0.0),
                        "status" to status.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addExtraToBooking(booking: ParlourBooking, itemTitle: String, extraAmount: Double): Result<Unit> {
        var docPath = "users/unauthenticated/parlour_bookings/${booking.id}"
        return try {
            val uid = requireUserId()
            require(extraAmount > 0.0) { "Extra service amount must be greater than ₹0." }
            val ref = userDoc(uid).collection("parlour_bookings").document(booking.id)
            docPath = ref.path
            ref.update(
                mapOf(
                    "extraAmount" to (booking.extraAmount + extraAmount).coerceAtLeast(0.0),
                    "extraItemsSummary" to appendExtraSummary(booking.extraItemsSummary, itemTitle, extraAmount),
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

    suspend fun updateBookingStatus(bookingId: String, status: WorkStatus): Result<Unit> {
        var docPath = "users/unauthenticated/parlour_bookings/$bookingId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("parlour_bookings").document(bookingId)
            docPath = ref.path
            ref.update(mapOf("status" to status.name, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteParlourBookingCascade(bookingId: String): Result<Unit> {
        var docPath = "users/unauthenticated/parlour_bookings/$bookingId"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/parlour_bookings/$bookingId"
            val linkedPays = userDoc(uid).collection("payments")
                .whereEqualTo("partyId", bookingId).get().await()
            val batch = db.batch()
            batch.delete(userDoc(uid).collection("parlour_bookings").document(bookingId))
            linkedPays.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Beauty Parlour Appointments (Day, Date, Time Slot) ---
    fun observeParlourAppointments(userId: String, businessId: String): Flow<List<ParlourAppointment>> = flow {
        val path = "users/$userId/parlour_appointments"
        emitAll(
            userDoc(userId).collection("parlour_appointments")
                .whereEqualTo("businessId", businessId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ParlourAppointment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareByDescending<ParlourAppointment> { it.appointmentDate }.thenBy { it.timeSlot })
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun saveParlourAppointment(
        businessId: String,
        existingId: String?,
        clientName: String,
        phone: String,
        serviceType: String,
        service: String,
        appointmentDate: String,
        appointmentDay: String,
        timeSlot: String,
        totalAmount: Double,
        extraAmount: Double,
        extraItemsSummary: String,
        paidAmount: Double,
        status: WorkStatus,
        notes: String
    ): Result<Unit> {
        var docPath = "users/unauthenticated/parlour_appointments"
        return try {
            val uid = requireUserId()
            val dayName = appointmentDay.trim().ifBlank { Formatters.dayOfWeekFromIsoDate(appointmentDate) }
            if (existingId.isNullOrBlank()) {
                val ref = userDoc(uid).collection("parlour_appointments").document()
                docPath = ref.path
                val batch = db.batch()
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "businessId" to businessId,
                        "clientName" to clientName.trim().take(120),
                        "phone" to phone.trim().take(25),
                        "serviceType" to serviceType.trim().ifBlank { "Skin / Facial" }.take(100),
                        "service" to service.trim().take(200),
                        "appointmentDate" to appointmentDate,
                        "appointmentDay" to dayName.take(24),
                        "timeSlot" to timeSlot.trim().ifBlank { "11:30 AM" }.take(40),
                        "totalAmount" to totalAmount.coerceAtLeast(0.0),
                        "extraAmount" to extraAmount.coerceAtLeast(0.0),
                        "extraItemsSummary" to extraItemsSummary.trim().take(600),
                        "paidAmount" to paidAmount.coerceAtLeast(0.0),
                        "status" to status.name,
                        "notes" to notes.trim().take(400),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (paidAmount > 0.0) {
                    val payRef = userDoc(uid).collection("payments").document()
                    batch.set(
                        payRef,
                        mapOf(
                            "userId" to uid,
                            "businessId" to businessId,
                            "direction" to PaymentDirection.INCOMING.name,
                            "partyType" to PaymentPartyType.APPOINTMENT.name,
                            "partyId" to ref.id,
                            "partyName" to clientName.trim().take(120),
                            "projectRef" to "${serviceType.trim()} ($dayName $timeSlot)".take(200),
                            "paymentDate" to appointmentDate,
                            "amount" to paidAmount,
                            "paymentMode" to PaymentMode.UPI.name,
                            "notes" to "Appointment payment",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            } else {
                val ref = userDoc(uid).collection("parlour_appointments").document(existingId)
                docPath = ref.path
                ref.update(
                    mapOf(
                        "clientName" to clientName.trim().take(120),
                        "phone" to phone.trim().take(25),
                        "serviceType" to serviceType.trim().ifBlank { "Skin / Facial" }.take(100),
                        "service" to service.trim().take(200),
                        "appointmentDate" to appointmentDate,
                        "appointmentDay" to dayName.take(24),
                        "timeSlot" to timeSlot.trim().ifBlank { "11:30 AM" }.take(40),
                        "totalAmount" to totalAmount.coerceAtLeast(0.0),
                        "extraAmount" to extraAmount.coerceAtLeast(0.0),
                        "extraItemsSummary" to extraItemsSummary.trim().take(600),
                        "paidAmount" to paidAmount.coerceAtLeast(0.0),
                        "status" to status.name,
                        "notes" to notes.trim().take(400),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addExtraToAppointment(appt: ParlourAppointment, itemTitle: String, extraAmount: Double): Result<Unit> {
        var docPath = "users/unauthenticated/parlour_appointments/${appt.id}"
        return try {
            val uid = requireUserId()
            require(extraAmount > 0.0) { "Extra service amount must be greater than ₹0." }
            val ref = userDoc(uid).collection("parlour_appointments").document(appt.id)
            docPath = ref.path
            ref.update(
                mapOf(
                    "extraAmount" to (appt.extraAmount + extraAmount).coerceAtLeast(0.0),
                    "extraItemsSummary" to appendExtraSummary(appt.extraItemsSummary, itemTitle, extraAmount),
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

    suspend fun updateAppointmentStatus(appointmentId: String, status: WorkStatus): Result<Unit> {
        var docPath = "users/unauthenticated/parlour_appointments/$appointmentId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("parlour_appointments").document(appointmentId)
            docPath = ref.path
            ref.update(mapOf("status" to status.name, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteParlourAppointmentCascade(appointmentId: String): Result<Unit> {
        var docPath = "users/unauthenticated/parlour_appointments/$appointmentId"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/parlour_appointments/$appointmentId"
            val linkedPays = userDoc(uid).collection("payments")
                .whereEqualTo("partyId", appointmentId).get().await()
            val batch = db.batch()
            batch.delete(userDoc(uid).collection("parlour_appointments").document(appointmentId))
            linkedPays.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Beauty Parlour Training Students ---
    fun observeParlourStudents(userId: String, businessId: String): Flow<List<ParlourStudent>> = flow {
        val path = "users/$userId/parlour_students"
        emitAll(
            userDoc(userId).collection("parlour_students")
                .whereEqualTo("businessId", businessId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ParlourStudent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.enrollmentDate }
                }
                .logFirestoreErrors(userId, OperationType.LIST, path)
        )
    }

    suspend fun saveParlourStudent(
        businessId: String,
        existingId: String?,
        studentName: String,
        phone: String,
        courseType: String,
        course: String,
        enrollmentDate: String,
        totalFee: Double,
        extraAmount: Double,
        extraItemsSummary: String,
        paidAmount: Double,
        status: WorkStatus
    ): Result<Unit> {
        var docPath = "users/unauthenticated/parlour_students"
        return try {
            val uid = requireUserId()
            if (existingId.isNullOrBlank()) {
                val ref = userDoc(uid).collection("parlour_students").document()
                docPath = ref.path
                val batch = db.batch()
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "businessId" to businessId,
                        "studentName" to studentName.trim().take(120),
                        "phone" to phone.trim().take(25),
                        "courseType" to courseType.trim().ifBlank { "Beauty Training Course" }.take(100),
                        "course" to course.trim().take(200),
                        "enrollmentDate" to enrollmentDate,
                        "totalFee" to totalFee.coerceAtLeast(0.0),
                        "extraAmount" to extraAmount.coerceAtLeast(0.0),
                        "extraItemsSummary" to extraItemsSummary.trim().take(600),
                        "paidAmount" to paidAmount.coerceAtLeast(0.0),
                        "status" to status.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (paidAmount > 0.0) {
                    val payRef = userDoc(uid).collection("payments").document()
                    batch.set(
                        payRef,
                        mapOf(
                            "userId" to uid,
                            "businessId" to businessId,
                            "direction" to PaymentDirection.INCOMING.name,
                            "partyType" to PaymentPartyType.STUDENT.name,
                            "partyId" to ref.id,
                            "partyName" to studentName.trim().take(120),
                            "projectRef" to "${courseType.trim()} — ${course.trim()}".take(200),
                            "paymentDate" to enrollmentDate,
                            "amount" to paidAmount,
                            "paymentMode" to PaymentMode.UPI.name,
                            "notes" to "Course fee payment",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            } else {
                val ref = userDoc(uid).collection("parlour_students").document(existingId)
                docPath = ref.path
                ref.update(
                    mapOf(
                        "studentName" to studentName.trim().take(120),
                        "phone" to phone.trim().take(25),
                        "courseType" to courseType.trim().ifBlank { "Beauty Training Course" }.take(100),
                        "course" to course.trim().take(200),
                        "enrollmentDate" to enrollmentDate,
                        "totalFee" to totalFee.coerceAtLeast(0.0),
                        "extraAmount" to extraAmount.coerceAtLeast(0.0),
                        "extraItemsSummary" to extraItemsSummary.trim().take(600),
                        "paidAmount" to paidAmount.coerceAtLeast(0.0),
                        "status" to status.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addExtraToStudent(student: ParlourStudent, itemTitle: String, extraAmount: Double): Result<Unit> {
        var docPath = "users/unauthenticated/parlour_students/${student.id}"
        return try {
            val uid = requireUserId()
            require(extraAmount > 0.0) { "Extra course fee must be greater than ₹0." }
            val ref = userDoc(uid).collection("parlour_students").document(student.id)
            docPath = ref.path
            ref.update(
                mapOf(
                    "extraAmount" to (student.extraAmount + extraAmount).coerceAtLeast(0.0),
                    "extraItemsSummary" to appendExtraSummary(student.extraItemsSummary, itemTitle, extraAmount),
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

    suspend fun updateStudentStatus(studentId: String, status: WorkStatus): Result<Unit> {
        var docPath = "users/unauthenticated/parlour_students/$studentId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("parlour_students").document(studentId)
            docPath = ref.path
            ref.update(mapOf("status" to status.name, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteParlourStudentCascade(studentId: String): Result<Unit> {
        var docPath = "users/unauthenticated/parlour_students/$studentId"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/parlour_students/$studentId"
            val linkedPays = userDoc(uid).collection("payments")
                .whereEqualTo("partyId", studentId).get().await()
            val batch = db.batch()
            batch.delete(userDoc(uid).collection("parlour_students").document(studentId))
            linkedPays.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
