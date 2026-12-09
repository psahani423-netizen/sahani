package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Business
import com.example.data.model.BusinessType
import com.example.data.model.ClientRecord
import com.example.data.model.DashboardMetrics
import com.example.data.model.MonthlyBreakdown
import com.example.data.model.ParlourAppointment
import com.example.data.model.ParlourBooking
import com.example.data.model.ParlourStudent
import com.example.data.model.PaymentDirection
import com.example.data.model.PaymentMode
import com.example.data.model.PaymentPartyType
import com.example.data.model.PaymentRecord
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.VendorProject
import com.example.data.model.VendorRecord
import com.example.data.model.WorkStatus
import com.example.data.repository.BizLedgerRepository
import com.example.data.util.Formatters
import com.example.data.util.PinHasher
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppStage {
    WORKSPACE_SELECTOR,
    PIN_GATE,
    MAIN_APP
}

@OptIn(ExperimentalCoroutinesApi::class)
class BizLedgerViewModel(
    private val repository: BizLedgerRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _appStage = MutableStateFlow(AppStage.WORKSPACE_SELECTOR)
    val appStage: StateFlow<AppStage> = _appStage.asStateFlow()

    private val _pinUnlocked = MutableStateFlow(false)
    val pinUnlocked: StateFlow<Boolean> = _pinUnlocked.asStateFlow()

    private val _selectedBusinessId = MutableStateFlow<String?>(null)
    val selectedBusinessId: StateFlow<String?> = _selectedBusinessId.asStateFlow()

    private val _selectedYear = MutableStateFlow(Formatters.currentYearClamped())
    val selectedYear: StateFlow<Int> = _selectedYear.asStateFlow()

    private val _selectedMonth = MutableStateFlow(0)
    val selectedMonth: StateFlow<Int> = _selectedMonth.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private fun <T> Flow<T>.toSafeUiState(tag: String, fallbackMsg: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Stream error ($tag)", rootError)
                emit(UiState.Error(rootError.message ?: fallbackMsg))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .toSafeUiState("userProfile", "Failed to load security profile")

    val businessesState: StateFlow<UiState<List<Business>>> =
        repository.observeBusinesses(currentUserId)
            .toSafeUiState("businesses", "Failed to load businesses")

    val selectedBusiness: StateFlow<Business?> =
        combine(businessesState, _selectedBusinessId) { bizUi, selectedId ->
            val list = (bizUi as? UiState.Success)?.data ?: return@combine null
            list.firstOrNull { it.id == selectedId } ?: list.firstOrNull()
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

    val clientsState: StateFlow<UiState<List<ClientRecord>>> =
        _selectedBusinessId.flatMapLatest { bizId ->
            if (bizId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeClients(currentUserId, bizId)
        }.toSafeUiState("clients", "Failed to load clients")

    val vendorsState: StateFlow<UiState<List<VendorRecord>>> =
        _selectedBusinessId.flatMapLatest { bizId ->
            if (bizId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeVendors(currentUserId, bizId)
        }.toSafeUiState("vendors", "Failed to load vendors")

    val vendorProjectsState: StateFlow<UiState<List<VendorProject>>> =
        _selectedBusinessId.flatMapLatest { bizId ->
            if (bizId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeVendorProjects(currentUserId, bizId)
        }.toSafeUiState("vendorProjects", "Failed to load vendor projects")

    val paymentsState: StateFlow<UiState<List<PaymentRecord>>> =
        _selectedBusinessId.flatMapLatest { bizId ->
            if (bizId.isNullOrBlank()) flowOf(emptyList())
            else repository.observePayments(currentUserId, bizId)
        }.toSafeUiState("payments", "Failed to load payments")

    val parlourBookingsState: StateFlow<UiState<List<ParlourBooking>>> =
        _selectedBusinessId.flatMapLatest { bizId ->
            if (bizId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeParlourBookings(currentUserId, bizId)
        }.toSafeUiState("parlourBookings", "Failed to load bookings")

    val parlourAppointmentsState: StateFlow<UiState<List<ParlourAppointment>>> =
        _selectedBusinessId.flatMapLatest { bizId ->
            if (bizId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeParlourAppointments(currentUserId, bizId)
        }.toSafeUiState("parlourAppointments", "Failed to load appointments")

    val parlourStudentsState: StateFlow<UiState<List<ParlourStudent>>> =
        _selectedBusinessId.flatMapLatest { bizId ->
            if (bizId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeParlourStudents(currentUserId, bizId)
        }.toSafeUiState("parlourStudents", "Failed to load students")

    private val interiorDataFlow = combine(
        clientsState,
        vendorProjectsState,
        paymentsState
    ) { c, vp, p ->
        Triple(
            (c as? UiState.Success)?.data ?: emptyList(),
            (vp as? UiState.Success)?.data ?: emptyList(),
            (p as? UiState.Success)?.data ?: emptyList()
        )
    }

    private val parlourDataFlow = combine(
        parlourBookingsState,
        parlourAppointmentsState,
        parlourStudentsState
    ) { b, a, s ->
        Triple(
            (b as? UiState.Success)?.data ?: emptyList(),
            (a as? UiState.Success)?.data ?: emptyList(),
            (s as? UiState.Success)?.data ?: emptyList()
        )
    }

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        selectedBusiness,
        _selectedYear,
        _selectedMonth,
        interiorDataFlow,
        parlourDataFlow
    ) { business, year, month, interiorTriple, parlourTriple ->
        val (allClients, allVendorProjects, allPayments) = interiorTriple
        val (allBookings, allAppointments, allStudents) = parlourTriple
        val isParlour = business?.businessType == BusinessType.PARLOUR

        // Strictly EXCLUDE Cancelled and Hold items (and any payments linked to them) from Dashboard!
        val confirmedClients = allClients.filter { it.workStatus == WorkStatus.CONFIRMED }
        val confirmedVendorProjects = allVendorProjects.filter { it.workStatus == WorkStatus.CONFIRMED }
        val confirmedBookings = allBookings.filter { it.workStatus == WorkStatus.CONFIRMED }
        val confirmedAppointments = allAppointments.filter { it.workStatus == WorkStatus.CONFIRMED }
        val confirmedStudents = allStudents.filter { it.workStatus == WorkStatus.CONFIRMED }

        val excludedPartyIds = buildSet {
            allClients.filter { it.workStatus != WorkStatus.CONFIRMED }.forEach { add(it.id) }
            allVendorProjects.filter { it.workStatus != WorkStatus.CONFIRMED }.forEach { add(it.id) }
            allBookings.filter { it.workStatus != WorkStatus.CONFIRMED }.forEach { add(it.id) }
            allAppointments.filter { it.workStatus != WorkStatus.CONFIRMED }.forEach { add(it.id) }
            allStudents.filter { it.workStatus != WorkStatus.CONFIRMED }.forEach { add(it.id) }
        }

        val activePayments = allPayments.filter { p ->
            p.partyId.isBlank() || p.partyId !in excludedPartyIds
        }

        val excludedCount = if (isParlour) {
            allBookings.count { it.workStatus != WorkStatus.CONFIRMED } +
                allAppointments.count { it.workStatus != WorkStatus.CONFIRMED } +
                allStudents.count { it.workStatus != WorkStatus.CONFIRMED }
        } else {
            allClients.count { it.workStatus != WorkStatus.CONFIRMED } +
                allVendorProjects.count { it.workStatus != WorkStatus.CONFIRMED }
        }

        fun matchesPeriod(isoDate: String, mFilter: Int): Boolean {
            val y = Formatters.parseYear(isoDate) ?: return false
            if (y != year) return false
            if (mFilter == 0) return true
            val m = Formatters.parseMonth(isoDate) ?: return false
            return m == mFilter
        }

        val monthlyBreakdown = (1..12).map { m ->
            val workVal = if (isParlour) {
                confirmedBookings.filter { matchesPeriod(it.bookingDate, m) }.sumOf { it.grandTotal } +
                    confirmedAppointments.filter { matchesPeriod(it.appointmentDate, m) }.sumOf { it.grandTotal } +
                    confirmedStudents.filter { matchesPeriod(it.enrollmentDate, m) }.sumOf { it.grandTotal }
            } else {
                confirmedClients.filter { matchesPeriod(it.workDate, m) }.sumOf { it.grandTotal }
            }

            val incomingPay = activePayments
                .filter { it.paymentDirection == PaymentDirection.INCOMING && matchesPeriod(it.paymentDate, m) }
                .sumOf { it.amount }
            val outgoingPay = activePayments
                .filter { it.paymentDirection == PaymentDirection.OUTGOING && matchesPeriod(it.paymentDate, m) }
                .sumOf { it.amount }

            MonthlyBreakdown(
                monthNumber = m,
                shortName = Formatters.MONTH_SHORT_NAMES[m - 1],
                fullName = Formatters.MONTH_NAMES[m],
                workValue = workVal,
                receivedAmount = incomingPay,
                paidOutAmount = outgoingPay,
                netProfit = incomingPay - outgoingPay
            )
        }

        val yearTotalWorkValue = monthlyBreakdown.sumOf { it.workValue }
        val selectedMonthIncome = if (month == 0) {
            monthlyBreakdown.sumOf { it.receivedAmount }
        } else {
            monthlyBreakdown[month - 1].receivedAmount
        }

        val totalReceived = activePayments
            .filter { it.paymentDirection == PaymentDirection.INCOMING && matchesPeriod(it.paymentDate, month) }
            .sumOf { it.amount }

        val totalPaidOut = activePayments
            .filter { it.paymentDirection == PaymentDirection.OUTGOING && matchesPeriod(it.paymentDate, month) }
            .sumOf { it.amount }

        val clientPending = if (isParlour) {
            confirmedBookings.filter { matchesPeriod(it.bookingDate, month) }.sumOf { it.balanceDue } +
                confirmedAppointments.filter { matchesPeriod(it.appointmentDate, month) }.sumOf { it.balanceDue } +
                confirmedStudents.filter { matchesPeriod(it.enrollmentDate, month) }.sumOf { it.balanceDue }
        } else {
            confirmedClients.filter { matchesPeriod(it.workDate, month) }.sumOf { it.balanceDue }
        }

        val vendorDue = if (isParlour) {
            0.0
        } else {
            confirmedVendorProjects.filter { matchesPeriod(it.assignedDate, month) }.sumOf { it.balanceRemaining }
        }

        DashboardMetrics(
            selectedYear = year,
            selectedMonth = month,
            yearTotalWorkValue = yearTotalWorkValue,
            selectedMonthIncome = selectedMonthIncome,
            totalReceivedFromClients = totalReceived,
            totalClientPendingBalance = clientPending,
            totalPaidToVendors = totalPaidOut,
            totalVendorBalanceDue = vendorDue,
            netProfit = totalReceived - totalPaidOut,
            excludedHoldOrCancelledCount = excludedCount,
            monthlyBreakdown = monthlyBreakdown
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = DashboardMetrics(
            selectedYear = Formatters.currentYearClamped(),
            selectedMonth = 0
        )
    )

    init {
        viewModelScope.launch {
            repository.ensureDefaultBusinesses()
        }
    }

    // --- Workspace & Filter Controls ---
    fun selectWorkspaceFromWelcome(businessId: String) {
        _selectedBusinessId.value = businessId
        viewModelScope.launch { repository.saveLastBusinessId(businessId) }
        _appStage.value = if (_pinUnlocked.value) AppStage.MAIN_APP else AppStage.PIN_GATE
    }

    fun switchBusiness(businessId: String) {
        _selectedBusinessId.value = businessId
        viewModelScope.launch { repository.saveLastBusinessId(businessId) }
        _messages.tryEmit("Switched business workspace")
    }

    fun openWorkspaceSelector() {
        _appStage.value = AppStage.WORKSPACE_SELECTOR
    }

    fun lockWorkspace() {
        _pinUnlocked.value = false
        _appStage.value = AppStage.PIN_GATE
    }

    fun setSelectedYear(year: Int) {
        _selectedYear.value = year.coerceIn(2026, 2035)
    }

    fun setSelectedMonth(month: Int) {
        _selectedMonth.value = month.coerceIn(0, 12)
    }

    // --- PIN Setup, Verify & Reset ---
    fun setupFirstTimePin(
        phoneNumber: String,
        recoveryEmail: String,
        pin: String,
        onError: (String) -> Unit
    ) {
        val cleanPhone = Formatters.normalizePhoneDigits(phoneNumber)
        val cleanEmail = recoveryEmail.trim().lowercase()
        val cleanPin = pin.filter { it.isDigit() }
        when {
            cleanPhone.length !in 10..15 -> { onError("Enter a valid 10-digit mobile number."); return }
            !cleanEmail.contains("@") || !cleanEmail.contains(".") -> { onError("Enter a valid recovery email address."); return }
            cleanPin.length != 4 && cleanPin.length != 6 -> { onError("PIN must be exactly 4 or 6 digits."); return }
        }
        viewModelScope.launch {
            _isBusy.value = true
            val salt = PinHasher.generateSaltHex()
            val hash = PinHasher.hashPin(cleanPin, salt)
            val result = repository.createUserProfile(cleanPhone, cleanEmail, salt, hash, cleanPin.length)
            _isBusy.value = false
            result.onSuccess {
                _pinUnlocked.value = true
                _appStage.value = AppStage.MAIN_APP
                _messages.tryEmit("Cloud PIN backup created & synced!")
            }.onFailure {
                onError(it.localizedMessage ?: "Failed to save PIN.")
            }
        }
    }

    fun verifyMobileAndPin(
        profile: UserProfile,
        phoneNumber: String,
        pin: String,
        onError: (String) -> Unit
    ) {
        if (Formatters.normalizePhoneDigits(phoneNumber) != Formatters.normalizePhoneDigits(profile.phoneNumber)) {
            onError("Mobile number does not match the registered account.")
            return
        }
        if (!PinHasher.verifyPin(pin.filter { it.isDigit() }, profile.pinSalt, profile.pinHash)) {
            onError("Incorrect PIN. Use Forgot PIN if you need to reset it.")
            return
        }
        _pinUnlocked.value = true
        _appStage.value = AppStage.MAIN_APP
        _messages.tryEmit("Welcome back! Cloud data synced.")
    }

    fun resetPinWithRecoveryEmail(
        profile: UserProfile,
        phoneNumber: String,
        recoveryEmail: String,
        newPin: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val cleanPin = newPin.filter { it.isDigit() }
        when {
            Formatters.normalizePhoneDigits(phoneNumber) != Formatters.normalizePhoneDigits(profile.phoneNumber) -> {
                onError("Mobile number does not match our cloud backup record."); return
            }
            recoveryEmail.trim().lowercase() != profile.recoveryEmail.trim().lowercase() -> {
                onError("Recovery email does not match your registered email."); return
            }
            cleanPin.length != 4 && cleanPin.length != 6 -> {
                onError("New PIN must be exactly 4 or 6 digits."); return
            }
        }
        viewModelScope.launch {
            _isBusy.value = true
            val salt = PinHasher.generateSaltHex()
            val hash = PinHasher.hashPin(cleanPin, salt)
            val res = repository.updateUserPinAndRecovery(pinSalt = salt, pinHash = hash, pinLength = cleanPin.length)
            _isBusy.value = false
            res.onSuccess {
                _pinUnlocked.value = true
                _appStage.value = AppStage.MAIN_APP
                _messages.tryEmit("PIN reset successfully & backed up to cloud!")
                onSuccess()
            }.onFailure {
                onError(it.localizedMessage ?: "Unable to reset PIN right now.")
            }
        }
    }

    fun updateSecuritySettings(phoneNumber: String, recoveryEmail: String, newPin: String?, onDone: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            val cleanPhone = Formatters.normalizePhoneDigits(phoneNumber)
            val cleanEmail = recoveryEmail.trim().lowercase()
            val salt = if (!newPin.isNullOrBlank()) PinHasher.generateSaltHex() else null
            val hash = if (!newPin.isNullOrBlank() && salt != null) PinHasher.hashPin(newPin, salt) else null
            val len = newPin?.length?.takeIf { it == 4 || it == 6 }
            val res = repository.updateUserPinAndRecovery(
                phoneNumber = cleanPhone.takeIf { it.length in 7..20 },
                recoveryEmail = cleanEmail.takeIf { it.contains("@") },
                pinSalt = salt,
                pinHash = hash,
                pinLength = len
            )
            _isBusy.value = false
            res.onSuccess { _messages.tryEmit("Security settings updated"); onDone() }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to update security") }
        }
    }

    // --- Business CRUD ---
    fun addBusiness(
        name: String, type: BusinessType, address: String, phone: String, email: String, tagline: String,
        selectImmediately: Boolean = true, onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addBusiness(name, type, address, phone, email, tagline)
            _isBusy.value = false
            res.onSuccess { newId ->
                _messages.tryEmit("Created workspace: $name")
                if (selectImmediately) selectWorkspaceFromWelcome(newId)
                onDone()
            }.onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to create business") }
        }
    }

    fun updateBusiness(
        businessId: String, name: String, type: BusinessType, address: String, phone: String, email: String, tagline: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateBusiness(businessId, name, type, address, phone, email, tagline)
            _isBusy.value = false
            res.onSuccess { _messages.tryEmit("Business profile updated"); onDone() }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to update business") }
        }
    }

    // --- Interior Clients ---
    fun saveClient(
        existingId: String?, name: String, phone: String, workType: String, workDescription: String,
        workDate: String, totalAmount: Double, extraAmount: Double, extraItemsSummary: String,
        receivedAmount: Double, status: WorkStatus, onDone: () -> Unit = {}
    ) {
        val bizId = _selectedBusinessId.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveClient(
                bizId, existingId, name, phone, workType, workDescription, workDate,
                totalAmount, extraAmount, extraItemsSummary, receivedAmount, status
            )
            _isBusy.value = false
            res.onSuccess { _messages.tryEmit(if (existingId == null) "Client added" else "Client updated"); onDone() }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to save client") }
        }
    }

    fun addExtraWorkToClient(client: ClientRecord, itemTitle: String, extraAmount: Double, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addExtraToClient(client, itemTitle, extraAmount)
            _isBusy.value = false
            res.onSuccess { _messages.tryEmit("Extra work added to ${client.name}"); onDone() }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to add extra work") }
        }
    }

    fun updateClientStatus(clientId: String, status: WorkStatus) {
        viewModelScope.launch {
            repository.updateClientStatus(clientId, status)
                .onSuccess { _messages.tryEmit("Client status set to ${status.label}") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to update status") }
        }
    }

    fun deleteClientCascade(clientId: String) {
        viewModelScope.launch {
            repository.deleteClientCascade(clientId)
                .onSuccess { _messages.tryEmit("Client & related allocations/payments deleted") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to delete client") }
        }
    }

    // --- Vendors & Vendor Projects ---
    fun saveVendor(existingId: String?, name: String, phone: String, specialty: String, onDone: () -> Unit = {}) {
        val bizId = _selectedBusinessId.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveVendor(bizId, existingId, name, phone, specialty)
            _isBusy.value = false
            res.onSuccess { _messages.tryEmit(if (existingId == null) "Vendor added" else "Vendor updated"); onDone() }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to save vendor") }
        }
    }

    fun deleteVendorCascade(vendorId: String) {
        viewModelScope.launch {
            repository.deleteVendorCascade(vendorId)
                .onSuccess { _messages.tryEmit("Vendor, projects & related payouts deleted") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to delete vendor") }
        }
    }

    fun saveVendorProject(
        existingId: String?, vendor: VendorRecord, clientId: String, clientName: String,
        workType: String, workNote: String, assignedDate: String, assignedValue: Double,
        paidAmount: Double, status: WorkStatus, onDone: () -> Unit = {}
    ) {
        val bizId = _selectedBusinessId.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveVendorProject(
                bizId, existingId, vendor, clientId, clientName, workType, workNote,
                assignedDate, assignedValue, paidAmount, status
            )
            _isBusy.value = false
            res.onSuccess { _messages.tryEmit(if (existingId == null) "Client work assigned" else "Vendor work updated"); onDone() }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to save vendor work") }
        }
    }

    fun updateVendorProjectStatus(projectId: String, status: WorkStatus) {
        viewModelScope.launch {
            repository.updateVendorProjectStatus(projectId, status)
                .onSuccess { _messages.tryEmit("Work status set to ${status.label}") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to update status") }
        }
    }

    fun deleteVendorProjectCascade(projectId: String) {
        viewModelScope.launch {
            repository.deleteVendorProjectCascade(projectId)
                .onSuccess { _messages.tryEmit("Assigned work & related payouts deleted") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to delete project") }
        }
    }

    // --- Unified Payments ---
    fun addPayment(
        direction: PaymentDirection, partyType: PaymentPartyType, partyId: String,
        partyName: String, projectRef: String, paymentDate: String, amount: Double,
        paymentMode: PaymentMode, notes: String, onDone: () -> Unit = {}
    ) {
        val bizId = _selectedBusinessId.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addPaymentWithBalanceSync(
                bizId, direction, partyType, partyId, partyName, projectRef, paymentDate, amount, paymentMode, notes
            )
            _isBusy.value = false
            res.onSuccess { _messages.tryEmit("Payment recorded & balance synced"); onDone() }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to record payment") }
        }
    }

    fun updatePayment(
        original: PaymentRecord, direction: PaymentDirection, partyType: PaymentPartyType,
        partyId: String, partyName: String, projectRef: String, paymentDate: String,
        amount: Double, paymentMode: PaymentMode, notes: String, onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updatePaymentWithBalanceSync(
                original, direction, partyType, partyId, partyName, projectRef, paymentDate, amount, paymentMode, notes
            )
            _isBusy.value = false
            res.onSuccess { _messages.tryEmit("Payment updated & balance synced"); onDone() }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to update payment") }
        }
    }

    fun deletePayment(payment: PaymentRecord) {
        viewModelScope.launch {
            repository.deletePaymentWithBalanceSync(payment)
                .onSuccess { _messages.tryEmit("Payment deleted & balance adjusted") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to delete payment") }
        }
    }

    // --- Beauty Parlour Bookings ---
    fun saveParlourBooking(
        existingId: String?, clientName: String, phone: String, serviceType: String, service: String,
        bookingDate: String, totalAmount: Double, extraAmount: Double, extraItemsSummary: String,
        paidAmount: Double, status: WorkStatus, onDone: () -> Unit = {}
    ) {
        val bizId = _selectedBusinessId.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveParlourBooking(
                bizId, existingId, clientName, phone, serviceType, service, bookingDate,
                totalAmount, extraAmount, extraItemsSummary, paidAmount, status
            )
            _isBusy.value = false
            res.onSuccess { _messages.tryEmit(if (existingId == null) "Booking saved" else "Booking updated"); onDone() }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to save booking") }
        }
    }

    fun addExtraServiceToBooking(booking: ParlourBooking, itemTitle: String, extraAmount: Double, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addExtraToBooking(booking, itemTitle, extraAmount)
            _isBusy.value = false
            res.onSuccess { _messages.tryEmit("Extra service added to ${booking.clientName}"); onDone() }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to add extra service") }
        }
    }

    fun updateBookingStatus(bookingId: String, status: WorkStatus) {
        viewModelScope.launch {
            repository.updateBookingStatus(bookingId, status)
                .onSuccess { _messages.tryEmit("Booking status set to ${status.label}") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to update status") }
        }
    }

    fun deleteParlourBookingCascade(bookingId: String) {
        viewModelScope.launch {
            repository.deleteParlourBookingCascade(bookingId)
                .onSuccess { _messages.tryEmit("Booking & related payments deleted") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to delete booking") }
        }
    }

    // --- Beauty Parlour Appointments ---
    fun saveParlourAppointment(
        existingId: String?, clientName: String, phone: String, serviceType: String, service: String,
        appointmentDate: String, appointmentDay: String, timeSlot: String, totalAmount: Double,
        extraAmount: Double, extraItemsSummary: String, paidAmount: Double, status: WorkStatus,
        notes: String, onDone: () -> Unit = {}
    ) {
        val bizId = _selectedBusinessId.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveParlourAppointment(
                bizId, existingId, clientName, phone, serviceType, service, appointmentDate,
                appointmentDay, timeSlot, totalAmount, extraAmount, extraItemsSummary, paidAmount, status, notes
            )
            _isBusy.value = false
            res.onSuccess { _messages.tryEmit(if (existingId == null) "Appointment scheduled" else "Appointment updated"); onDone() }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to save appointment") }
        }
    }

    fun addExtraServiceToAppointment(appt: ParlourAppointment, itemTitle: String, extraAmount: Double, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addExtraToAppointment(appt, itemTitle, extraAmount)
            _isBusy.value = false
            res.onSuccess { _messages.tryEmit("Extra service added to appointment"); onDone() }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to add extra service") }
        }
    }

    fun updateAppointmentStatus(appointmentId: String, status: WorkStatus) {
        viewModelScope.launch {
            repository.updateAppointmentStatus(appointmentId, status)
                .onSuccess { _messages.tryEmit("Appointment status set to ${status.label}") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to update status") }
        }
    }

    fun deleteParlourAppointmentCascade(appointmentId: String) {
        viewModelScope.launch {
            repository.deleteParlourAppointmentCascade(appointmentId)
                .onSuccess { _messages.tryEmit("Appointment & related payments deleted") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to delete appointment") }
        }
    }

    // --- Beauty Parlour Students ---
    fun saveParlourStudent(
        existingId: String?, studentName: String, phone: String, courseType: String, course: String,
        enrollmentDate: String, totalFee: Double, extraAmount: Double, extraItemsSummary: String,
        paidAmount: Double, status: WorkStatus, onDone: () -> Unit = {}
    ) {
        val bizId = _selectedBusinessId.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.saveParlourStudent(
                bizId, existingId, studentName, phone, courseType, course, enrollmentDate,
                totalFee, extraAmount, extraItemsSummary, paidAmount, status
            )
            _isBusy.value = false
            res.onSuccess { _messages.tryEmit(if (existingId == null) "Student enrolled" else "Student updated"); onDone() }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to save student") }
        }
    }

    fun addExtraCourseFeeToStudent(student: ParlourStudent, itemTitle: String, extraAmount: Double, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addExtraToStudent(student, itemTitle, extraAmount)
            _isBusy.value = false
            res.onSuccess { _messages.tryEmit("Extra course fee added to ${student.studentName}"); onDone() }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to add extra fee") }
        }
    }

    fun updateStudentStatus(studentId: String, status: WorkStatus) {
        viewModelScope.launch {
            repository.updateStudentStatus(studentId, status)
                .onSuccess { _messages.tryEmit("Student status set to ${status.label}") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to update status") }
        }
    }

    fun deleteParlourStudentCascade(studentId: String) {
        viewModelScope.launch {
            repository.deleteParlourStudentCascade(studentId)
                .onSuccess { _messages.tryEmit("Student & related fee payments deleted") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to delete student") }
        }
    }

    private companion object {
        const val TAG = "BizLedgerVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
