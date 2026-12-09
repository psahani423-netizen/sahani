package com.example.data.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.model.Business
import com.example.data.model.ClientRecord
import com.example.data.model.ParlourAppointment
import com.example.data.model.ParlourBooking
import com.example.data.model.ParlourStudent
import com.example.data.model.PaymentRecord
import com.example.data.model.VendorProject
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object PinHasher {
    private const val ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256

    fun generateSaltHex(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPin(pin: String, saltHex: String): String {
        val spec = PBEKeySpec(
            pin.toCharArray(),
            saltHex.toByteArray(Charsets.UTF_8),
            ITERATIONS,
            KEY_LENGTH_BITS
        )
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val derived = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return derived.joinToString("") { "%02x".format(it) }
    }

    fun verifyPin(pin: String, saltHex: String, expectedHashHex: String): Boolean {
        if (pin.isBlank() || saltHex.isBlank() || expectedHashHex.isBlank()) return false
        val actual = hashPin(pin, saltHex).toByteArray(Charsets.UTF_8)
        val expected = expectedHashHex.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(actual, expected)
    }
}

object Formatters {
    val SUPPORTED_YEARS: List<Int> = (2026..2035).toList()

    val MONTH_NAMES: List<String> = listOf(
        "All Months (Full Year)",
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    val MONTH_SHORT_NAMES: List<String> = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    private val DAY_NAMES = listOf(
        "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"
    )

    private val inrFormat: NumberFormat by lazy {
        NumberFormat.getCurrencyInstance(Locale("en", "IN")).apply {
            maximumFractionDigits = 0
            minimumFractionDigits = 0
        }
    }

    fun formatInr(amount: Double): String {
        val rounded = kotlin.math.round(amount)
        return if (rounded < 0) {
            "-₹${inrFormat.format(kotlin.math.abs(rounded)).replace("₹", "").trim()}"
        } else {
            "₹${inrFormat.format(rounded).replace("₹", "").trim()}"
        }
    }

    fun formatCompactInr(amount: Double): String {
        val abs = kotlin.math.abs(amount)
        val prefix = if (amount < 0) "-₹" else "₹"
        return when {
            abs >= 1_00_00_000 -> String.format(Locale.US, "%s%.2fCr", prefix, abs / 1_00_00_000.0)
            abs >= 1_00_000 -> String.format(Locale.US, "%s%.2fL", prefix, abs / 1_00_000.0)
            abs >= 1_000 -> String.format(Locale.US, "%s%.1fK", prefix, abs / 1_000.0)
            else -> formatInr(amount)
        }
    }

    fun todayIsoDate(): String {
        val cal = Calendar.getInstance()
        val year = cal.get(Calendar.YEAR).coerceIn(2026, 2035)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
    }

    fun currentYearClamped(): Int {
        val y = Calendar.getInstance().get(Calendar.YEAR)
        return y.coerceIn(2026, 2035)
    }

    fun parseYear(isoDate: String): Int? = isoDate.take(4).toIntOrNull()

    fun parseMonth(isoDate: String): Int? =
        if (isoDate.length >= 7) isoDate.substring(5, 7).toIntOrNull() else null

    fun dayOfWeekFromIsoDate(isoDate: String): String {
        val parts = isoDate.split("-")
        if (parts.size != 3) return "Monday"
        val y = parts[0].toIntOrNull() ?: return "Monday"
        val m = (parts[1].toIntOrNull() ?: 1).coerceIn(1, 12) - 1
        val d = (parts[2].toIntOrNull() ?: 1).coerceIn(1, 31)
        val cal = Calendar.getInstance().apply { set(y, m, d) }
        val dowIdx = (cal.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)
        return DAY_NAMES[dowIdx]
    }

    fun formatDisplayDate(isoDate: String): String {
        val parts = isoDate.split("-")
        if (parts.size != 3) return isoDate
        val y = parts[0]
        val mIdx = (parts[1].toIntOrNull() ?: 1).coerceIn(1, 12) - 1
        val d = parts[2].toIntOrNull() ?: 1
        return "$d ${MONTH_SHORT_NAMES[mIdx]} $y"
    }

    fun shortDisplayId(prefix: String, docId: String): String {
        val code = docId.filter { it.isLetterOrDigit() }.take(5).uppercase()
        return if (code.isBlank()) prefix else "$prefix-$code"
    }

    fun normalizePhoneDigits(phone: String): String = phone.filter { it.isDigit() }

    fun toWhatsAppIndiaNumber(phone: String): String {
        val digits = normalizePhoneDigits(phone)
        return when {
            digits.length == 10 -> "91$digits"
            digits.length == 12 && digits.startsWith("91") -> digits
            digits.length == 11 && digits.startsWith("0") -> "91${digits.drop(1)}"
            else -> digits
        }
    }
}

object WhatsAppHelper {
    private fun launchWhatsApp(context: Context, phone: String, message: String) {
        val targetPhone = Formatters.toWhatsAppIndiaNumber(phone)
        if (targetPhone.length < 10) {
            Toast.makeText(context, "Please enter a valid 10-digit phone number first.", Toast.LENGTH_SHORT).show()
            return
        }
        val encoded = URLEncoder.encode(message, "UTF-8")
        val uri = Uri.parse("https://wa.me/$targetPhone?text=$encoded")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to open WhatsApp or browser.", Toast.LENGTH_SHORT).show()
        }
    }

    fun sendClientPaymentReminder(context: Context, business: Business, client: ClientRecord) {
        val msg = buildString {
            append("Namaste ${client.name} ji 🙏,\n\n")
            append("This is a polite payment reminder from *${business.name}*.\n")
            append("यह *${business.name}* की ओर से विनम्र पेमेंट रिमाइंडर है।\n\n")
            if (client.workType.isNotBlank()) {
                append("🛠️ Work Type: ${client.workType}\n")
            }
            if (client.workDescription.isNotBlank()) {
                append("📌 Work Details: ${client.workDescription}\n")
            }
            append("📅 Date: ${Formatters.formatDisplayDate(client.workDate)}\n")
            append("📋 Status: ${client.workStatus.label}\n")
            append("💰 Base Work Amount: ${Formatters.formatInr(client.totalAmount)}\n")
            if (client.extraAmount > 0.0) {
                append("➕ Extra Work: ${Formatters.formatInr(client.extraAmount)}")
                if (client.extraItemsSummary.isNotBlank()) append(" (${client.extraItemsSummary})")
                append("\n")
            }
            append("🧾 *Total Work Amount (कुल राशि): ${Formatters.formatInr(client.grandTotal)}*\n")
            append("✅ Paid Amount (प्राप्त राशि): ${Formatters.formatInr(client.receivedAmount)}\n")
            append("⏳ *Pending Balance (बकाया राशि): ${Formatters.formatInr(client.balanceDue)}*\n\n")
            append("Kindly arrange the balance payment at your earliest convenience. धन्यवाद!\n")
            if (business.phone.isNotBlank()) {
                append("📞 Contact: ${business.phone}")
            }
        }
        launchWhatsApp(context, client.phone, msg)
    }

    fun sendVendorPaymentReceipt(context: Context, business: Business, project: VendorProject) {
        val msg = buildString {
            append("*PAYMENT RECEIPT — ${business.name}* 🧾\n\n")
            append("🆔 Vendor ID: ${Formatters.shortDisplayId("VND", project.vendorId)}\n")
            append("👤 Vendor Name: ${project.vendorName}\n")
            append("📞 Vendor Number: ${project.vendorPhone}\n")
            append("🏠 Client / Site Name: ${project.clientName}\n")
            if (project.workType.isNotBlank()) {
                append("🛠️ Work Type: ${project.workType}\n")
            }
            if (project.workNote.isNotBlank()) {
                append("📌 Work Details: ${project.workNote}\n")
            }
            append("📅 Date: ${Formatters.formatDisplayDate(project.assignedDate)}\n\n")
            append("💼 Assigned Work Value: ${Formatters.formatInr(project.assignedValue)}\n")
            append("✅ *Paid Amount: ${Formatters.formatInr(project.paidAmount)}*\n")
            append("⏳ *Remaining Balance: ${Formatters.formatInr(project.balanceRemaining)}*\n\n")
            append("Thank you for your work with ${business.name}!")
        }
        launchWhatsApp(context, project.vendorPhone, msg)
    }

    fun sendParlourBookingReminder(context: Context, business: Business, booking: ParlourBooking) {
        val msg = buildString {
            append("Namaste ${booking.clientName} ji ✨,\n\n")
            append("Greetings from *${business.name}*.\n")
            append("यह *${business.name}* की ओर से आपकी बुकिंग का पेमेंट विवरण है।\n\n")
            append("💄 Service Type: ${booking.serviceType}\n")
            append("✨ Service: ${booking.service}\n")
            append("📅 Booking Date: ${Formatters.formatDisplayDate(booking.bookingDate)}\n")
            append("📋 Status: ${booking.workStatus.label}\n")
            if (booking.extraAmount > 0.0) {
                append("💰 Base Amount: ${Formatters.formatInr(booking.totalAmount)}\n")
                append("➕ Extra Services: ${Formatters.formatInr(booking.extraAmount)}")
                if (booking.extraItemsSummary.isNotBlank()) append(" (${booking.extraItemsSummary})")
                append("\n")
            }
            append("🧾 *Total Amount (कुल राशि): ${Formatters.formatInr(booking.grandTotal)}*\n")
            append("✅ Paid Amount (जमा राशि): ${Formatters.formatInr(booking.paidAmount)}\n")
            append("⏳ *Pending Balance (बकाया राशि): ${Formatters.formatInr(booking.balanceDue)}*\n\n")
            append("We look forward to serving you! धन्यवाद 🌸\n")
            if (business.phone.isNotBlank()) {
                append("📞 Contact: ${business.phone}")
            }
        }
        launchWhatsApp(context, booking.phone, msg)
    }

    fun sendParlourAppointmentReminder(context: Context, business: Business, appt: ParlourAppointment) {
        val msg = buildString {
            append("Namaste ${appt.clientName} ji 🌸,\n\n")
            append("Appointment & payment reminder from *${business.name}*.\n")
            append("यह *${business.name}* की ओर से आपके अपॉइंटमेंट का विवरण है।\n\n")
            append("🗓️ Day & Date: ${appt.appointmentDay}, ${Formatters.formatDisplayDate(appt.appointmentDate)}\n")
            append("⏰ Time Slot: ${appt.timeSlot}\n")
            append("💄 Service Type: ${appt.serviceType}\n")
            append("✨ Service: ${appt.service}\n")
            append("📋 Status: ${appt.workStatus.label}\n")
            if (appt.extraAmount > 0.0) {
                append("➕ Extra Services: ${Formatters.formatInr(appt.extraAmount)}")
                if (appt.extraItemsSummary.isNotBlank()) append(" (${appt.extraItemsSummary})")
                append("\n")
            }
            append("💰 Total Amount (कुल राशि): ${Formatters.formatInr(appt.grandTotal)}\n")
            append("✅ Paid Amount (जमा राशि): ${Formatters.formatInr(appt.paidAmount)}\n")
            append("⏳ *Pending Balance (बकाया राशि): ${Formatters.formatInr(appt.balanceDue)}*\n\n")
            append("See you on time! धन्यवाद ✨\n")
            if (business.phone.isNotBlank()) {
                append("📞 Contact: ${business.phone}")
            }
        }
        launchWhatsApp(context, appt.phone, msg)
    }

    fun sendParlourStudentReminder(context: Context, business: Business, student: ParlourStudent) {
        val msg = buildString {
            append("Namaste ${student.studentName} ji 🎓,\n\n")
            append("Course fee reminder from *${business.name}*.\n")
            append("यह *${business.name}* की ओर से कोर्स फीस का विवरण है।\n\n")
            append("🎓 Category: ${student.courseType}\n")
            append("📚 Course: ${student.course}\n")
            append("📅 Enrollment Date: ${Formatters.formatDisplayDate(student.enrollmentDate)}\n")
            append("📋 Status: ${student.workStatus.label}\n")
            if (student.extraAmount > 0.0) {
                append("💰 Base Fee: ${Formatters.formatInr(student.totalFee)}\n")
                append("➕ Extra Fee / Kit: ${Formatters.formatInr(student.extraAmount)}")
                if (student.extraItemsSummary.isNotBlank()) append(" (${student.extraItemsSummary})")
                append("\n")
            }
            append("🧾 *Total Course Fee (कुल फीस): ${Formatters.formatInr(student.grandTotal)}*\n")
            append("✅ Paid Fee (जमा फीस): ${Formatters.formatInr(student.paidAmount)}\n")
            append("⏳ *Balance Fee Due (बकाया फीस): ${Formatters.formatInr(student.balanceDue)}*\n\n")
            append("Please submit the pending course fee on time. धन्यवाद!\n")
            if (business.phone.isNotBlank()) {
                append("📞 Contact: ${business.phone}")
            }
        }
        launchWhatsApp(context, student.phone, msg)
    }

    fun sendPaymentReceipt(context: Context, business: Business, payment: PaymentRecord, phone: String) {
        val msg = buildString {
            append("*PAYMENT RECEIPT — ${business.name}* 🧾\n\n")
            append("👤 Party: ${payment.partyName} (${payment.paymentPartyType.label})\n")
            if (payment.projectRef.isNotBlank()) {
                append("📌 Reference: ${payment.projectRef}\n")
            }
            append("📅 Date: ${Formatters.formatDisplayDate(payment.paymentDate)}\n")
            append("💳 Mode: ${payment.mode.label}\n")
            append("💰 *Amount: ${Formatters.formatInr(payment.amount)}* (${payment.paymentDirection.label})\n")
            if (payment.notes.isNotBlank()) {
                append("📝 Notes: ${payment.notes}\n")
            }
            append("\nThank you! — ${business.name}")
        }
        launchWhatsApp(context, phone, msg)
    }
}

object SupabaseSchemaReference {
    val SUPABASE_CLIENT_SNIPPET: String = """
        // supabaseClient.js (Optional External SQL Export Reference)
        import { createClient } from '@supabase/supabase-js';

        const SUPABASE_URL = process.env.SUPABASE_URL;
        const SUPABASE_ANON_KEY = process.env.SUPABASE_ANON_KEY;

        export const supabase = createClient(SUPABASE_URL, SUPABASE_ANON_KEY, {
          auth: { persistSession: true, autoRefreshToken: true }
        });
    """.trimIndent()

    val COMPLETE_SQL_SCHEMA: String = """
        -- BizLedger Multi-Business SQL Schema with Work Types, Extra Work/Services, Status, Appointments & RLS
        CREATE EXTENSION IF NOT EXISTS pgcrypto;

        CREATE TABLE IF NOT EXISTS app_users (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          auth_uid UUID UNIQUE NOT NULL,
          phone_number VARCHAR(20) UNIQUE NOT NULL,
          recovery_email VARCHAR(160) NOT NULL,
          pin_salt TEXT NOT NULL,
          pin_hash TEXT NOT NULL,
          pin_length SMALLINT NOT NULL CHECK (pin_length IN (4, 6)),
          created_at TIMESTAMPTZ DEFAULT now(),
          updated_at TIMESTAMPTZ DEFAULT now()
        );

        CREATE TABLE IF NOT EXISTS businesses (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
          name VARCHAR(120) NOT NULL,
          type VARCHAR(20) NOT NULL CHECK (type IN ('INTERIOR', 'PARLOUR', 'CUSTOM')),
          address TEXT DEFAULT '',
          phone VARCHAR(25) DEFAULT '',
          email VARCHAR(160) DEFAULT '',
          tagline VARCHAR(160) DEFAULT '',
          is_preset BOOLEAN DEFAULT FALSE,
          created_at TIMESTAMPTZ DEFAULT now(),
          updated_at TIMESTAMPTZ DEFAULT now()
        );

        CREATE TABLE IF NOT EXISTS clients (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
          business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
          name VARCHAR(120) NOT NULL,
          phone VARCHAR(25) NOT NULL,
          work_type VARCHAR(100) DEFAULT 'Interior Contracting',
          work_description TEXT DEFAULT '',
          work_date DATE NOT NULL,
          total_amount NUMERIC(14,2) NOT NULL DEFAULT 0,
          extra_amount NUMERIC(14,2) NOT NULL DEFAULT 0,
          extra_items_summary TEXT DEFAULT '',
          received_amount NUMERIC(14,2) NOT NULL DEFAULT 0,
          status VARCHAR(20) NOT NULL DEFAULT 'CONFIRMED' CHECK (status IN ('CONFIRMED','HOLD','CANCELLED')),
          created_at TIMESTAMPTZ DEFAULT now(),
          updated_at TIMESTAMPTZ DEFAULT now()
        );

        CREATE TABLE IF NOT EXISTS vendor_projects (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
          business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
          vendor_name VARCHAR(120) NOT NULL,
          vendor_phone VARCHAR(25) NOT NULL,
          client_id UUID REFERENCES clients(id) ON DELETE CASCADE,
          client_name VARCHAR(120) NOT NULL,
          work_type VARCHAR(100) DEFAULT 'Interior Contracting',
          work_note TEXT DEFAULT '',
          assigned_date DATE NOT NULL,
          assigned_value NUMERIC(14,2) NOT NULL DEFAULT 0,
          paid_amount NUMERIC(14,2) NOT NULL DEFAULT 0,
          status VARCHAR(20) NOT NULL DEFAULT 'CONFIRMED' CHECK (status IN ('CONFIRMED','HOLD','CANCELLED')),
          created_at TIMESTAMPTZ DEFAULT now(),
          updated_at TIMESTAMPTZ DEFAULT now()
        );

        CREATE TABLE IF NOT EXISTS payments (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
          business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
          direction VARCHAR(12) NOT NULL CHECK (direction IN ('INCOMING', 'OUTGOING')),
          party_type VARCHAR(20) NOT NULL CHECK (party_type IN ('CLIENT','VENDOR','BOOKING','APPOINTMENT','STUDENT','STAFF','EXPENSE')),
          party_id UUID,
          party_name VARCHAR(120) NOT NULL,
          project_ref VARCHAR(200) DEFAULT '',
          payment_date DATE NOT NULL,
          amount NUMERIC(14,2) NOT NULL CHECK (amount > 0),
          payment_mode VARCHAR(10) NOT NULL CHECK (payment_mode IN ('CASH','UPI','BANK')),
          notes TEXT DEFAULT '',
          created_at TIMESTAMPTZ DEFAULT now(),
          updated_at TIMESTAMPTZ DEFAULT now()
        );

        CREATE TABLE IF NOT EXISTS parlour_bookings (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
          business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
          client_name VARCHAR(120) NOT NULL,
          phone VARCHAR(25) NOT NULL,
          service_type VARCHAR(100) DEFAULT 'Bridal Makeup',
          service VARCHAR(200) NOT NULL,
          booking_date DATE NOT NULL,
          total_amount NUMERIC(14,2) NOT NULL DEFAULT 0,
          extra_amount NUMERIC(14,2) NOT NULL DEFAULT 0,
          extra_items_summary TEXT DEFAULT '',
          paid_amount NUMERIC(14,2) NOT NULL DEFAULT 0,
          status VARCHAR(20) NOT NULL DEFAULT 'CONFIRMED' CHECK (status IN ('CONFIRMED','HOLD','CANCELLED')),
          created_at TIMESTAMPTZ DEFAULT now(),
          updated_at TIMESTAMPTZ DEFAULT now()
        );

        CREATE TABLE IF NOT EXISTS parlour_appointments (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
          business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
          client_name VARCHAR(120) NOT NULL,
          phone VARCHAR(25) NOT NULL,
          service_type VARCHAR(100) DEFAULT 'Skin / Facial',
          service VARCHAR(200) NOT NULL,
          appointment_date DATE NOT NULL,
          appointment_day VARCHAR(24) NOT NULL,
          time_slot VARCHAR(40) NOT NULL,
          total_amount NUMERIC(14,2) NOT NULL DEFAULT 0,
          extra_amount NUMERIC(14,2) NOT NULL DEFAULT 0,
          extra_items_summary TEXT DEFAULT '',
          paid_amount NUMERIC(14,2) NOT NULL DEFAULT 0,
          status VARCHAR(20) NOT NULL DEFAULT 'CONFIRMED' CHECK (status IN ('CONFIRMED','HOLD','CANCELLED')),
          notes TEXT DEFAULT '',
          created_at TIMESTAMPTZ DEFAULT now(),
          updated_at TIMESTAMPTZ DEFAULT now()
        );

        CREATE TABLE IF NOT EXISTS parlour_students (
          id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
          user_id UUID NOT NULL REFERENCES app_users(id) ON DELETE CASCADE,
          business_id UUID NOT NULL REFERENCES businesses(id) ON DELETE CASCADE,
          student_name VARCHAR(120) NOT NULL,
          phone VARCHAR(25) NOT NULL,
          course_type VARCHAR(100) DEFAULT 'Beauty Training Course',
          course VARCHAR(200) NOT NULL,
          enrollment_date DATE NOT NULL,
          total_fee NUMERIC(14,2) NOT NULL DEFAULT 0,
          extra_amount NUMERIC(14,2) NOT NULL DEFAULT 0,
          extra_items_summary TEXT DEFAULT '',
          paid_amount NUMERIC(14,2) NOT NULL DEFAULT 0,
          status VARCHAR(20) NOT NULL DEFAULT 'CONFIRMED' CHECK (status IN ('CONFIRMED','HOLD','CANCELLED')),
          created_at TIMESTAMPTZ DEFAULT now(),
          updated_at TIMESTAMPTZ DEFAULT now()
        );

        CREATE INDEX IF NOT EXISTS idx_clients_biz_date ON clients(business_id, work_date, status);
        CREATE INDEX IF NOT EXISTS idx_vp_biz_vendor ON vendor_projects(business_id, vendor_phone, assigned_date);
        CREATE INDEX IF NOT EXISTS idx_payments_biz_date ON payments(business_id, payment_date);
        CREATE INDEX IF NOT EXISTS idx_bookings_biz_date ON parlour_bookings(business_id, booking_date, status);
        CREATE INDEX IF NOT EXISTS idx_appts_biz_date ON parlour_appointments(business_id, appointment_date, status);
        CREATE INDEX IF NOT EXISTS idx_students_biz_date ON parlour_students(business_id, enrollment_date, status);

        ALTER TABLE app_users ENABLE ROW LEVEL SECURITY;
        ALTER TABLE businesses ENABLE ROW LEVEL SECURITY;
        ALTER TABLE clients ENABLE ROW LEVEL SECURITY;
        ALTER TABLE vendor_projects ENABLE ROW LEVEL SECURITY;
        ALTER TABLE payments ENABLE ROW LEVEL SECURITY;
        ALTER TABLE parlour_bookings ENABLE ROW LEVEL SECURITY;
        ALTER TABLE parlour_appointments ENABLE ROW LEVEL SECURITY;
        ALTER TABLE parlour_students ENABLE ROW LEVEL SECURITY;

        CREATE POLICY owner_users ON app_users USING (auth.uid() = auth_uid);
        CREATE POLICY owner_businesses ON businesses USING (user_id IN (SELECT id FROM app_users WHERE auth_uid = auth.uid()));
        CREATE POLICY owner_clients ON clients USING (user_id IN (SELECT id FROM app_users WHERE auth_uid = auth.uid()));
        CREATE POLICY owner_vendor_projects ON vendor_projects USING (user_id IN (SELECT id FROM app_users WHERE auth_uid = auth.uid()));
        CREATE POLICY owner_payments ON payments USING (user_id IN (SELECT id FROM app_users WHERE auth_uid = auth.uid()));
        CREATE POLICY owner_bookings ON parlour_bookings USING (user_id IN (SELECT id FROM app_users WHERE auth_uid = auth.uid()));
        CREATE POLICY owner_appointments ON parlour_appointments USING (user_id IN (SELECT id FROM app_users WHERE auth_uid = auth.uid()));
        CREATE POLICY owner_students ON parlour_students USING (user_id IN (SELECT id FROM app_users WHERE auth_uid = auth.uid()));
    """.trimIndent()
}
