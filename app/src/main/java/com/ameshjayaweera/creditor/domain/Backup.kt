package com.ameshjayaweera.creditor.domain

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class BackupData(
    val createdAt: Long,
    val businessName: String,
    val currency: String,
    val rules: ReminderRules,
    val templates: Map<MessageType, String>,
    val customers: List<Customer>,
    val loans: List<Loan>,
    val payments: List<Payment>,
    val reminderLogs: List<ReminderLog>,
)

class BackupException(val reason: Reason, cause: Throwable? = null) : Exception(reason.name, cause) {
    enum class Reason { NOT_A_BACKUP, NEWER_VERSION, PASSWORD_NEEDED, WRONG_PASSWORD, DAMAGED }
}

/** Key derived from the backup password. The salt has to travel with the file so another phone can derive it again. */
class BackupKey(val salt: ByteArray, val key: ByteArray)

object BackupCodec {
    private const val APP = "creditor-backup"
    /** 2 added the rate basis and early settlement. Version 1 files still restore. */
    private const val VERSION = 2
    private const val ITERATIONS = 210_000
    private const val MAX_ITERATIONS = 2_000_000

    fun deriveKey(password: String, salt: ByteArray = randomBytes(16), iterations: Int = ITERATIONS): BackupKey {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, 256)
        return BackupKey(salt, SecretKeyFactory.getInstance("PBKDF2WithHmacSHA512").generateSecret(spec).encoded)
    }

    fun encode(data: BackupData, key: BackupKey?): ByteArray {
        val envelope = JSONObject().put("app", APP).put("version", VERSION).put("createdAt", data.createdAt)
        val body = toJson(data)
        if (key == null) {
            envelope.put("data", body)
        } else {
            val iv = randomBytes(12)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key.key, "AES"), GCMParameterSpec(128, iv))
            envelope.put("encryption", JSONObject()
                .put("salt", b64(key.salt)).put("iv", b64(iv)).put("iterations", ITERATIONS))
            envelope.put("payload", b64(cipher.doFinal(body.toString().toByteArray(Charsets.UTF_8))))
        }
        return envelope.toString().toByteArray(Charsets.UTF_8)
    }

    fun decode(bytes: ByteArray, password: String?): BackupData {
        val envelope = try {
            JSONObject(String(bytes, Charsets.UTF_8))
        } catch (e: JSONException) {
            throw BackupException(BackupException.Reason.NOT_A_BACKUP, e)
        }
        if (envelope.optString("app") != APP) throw BackupException(BackupException.Reason.NOT_A_BACKUP)
        if (envelope.optInt("version") > VERSION) throw BackupException(BackupException.Reason.NEWER_VERSION)
        try {
            val encryption = envelope.optJSONObject("encryption")
            val body = if (encryption == null) {
                envelope.getJSONObject("data")
            } else {
                if (password.isNullOrEmpty()) throw BackupException(BackupException.Reason.PASSWORD_NEEDED)
                val iterations = encryption.getInt("iterations")
                if (iterations !in 1..MAX_ITERATIONS) throw BackupException(BackupException.Reason.DAMAGED)
                val key = deriveKey(password, unb64(encryption.getString("salt")), iterations)
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key.key, "AES"), GCMParameterSpec(128, unb64(encryption.getString("iv"))))
                val plain = try {
                    cipher.doFinal(unb64(envelope.getString("payload")))
                } catch (e: GeneralSecurityException) {
                    throw BackupException(BackupException.Reason.WRONG_PASSWORD, e)
                }
                JSONObject(String(plain, Charsets.UTF_8))
            }
            return fromJson(body, envelope.getLong("createdAt")).also(::validate)
        } catch (e: BackupException) {
            throw e
        } catch (e: Exception) { // Missing fields, bad enums, bad dates, bad Base64.
            throw BackupException(BackupException.Reason.DAMAGED, e)
        }
    }

    /** Refuse a file that would leave orphans or impossible loans, before anything on the phone is replaced. */
    private fun validate(data: BackupData) {
        val customers = data.customers.map { it.id }.toSet()
        val loans = data.loans.map { it.id }.toSet()
        val ok = customers.size == data.customers.size && loans.size == data.loans.size &&
            data.loans.all {
                it.customerId in customers && it.installments in 1..LoanCalculator.MAX_INSTALLMENTS &&
                    it.principalCents in 1..Money.MAX_CENTS && it.rateBps in 0..100_000 &&
                    (it.settlement == null || it.settlement.interestCents >= 0)
            } &&
            data.payments.all { it.loanId in loans && it.amountCents > 0 } &&
            data.reminderLogs.all { it.loanId in loans }
        if (!ok) throw BackupException(BackupException.Reason.DAMAGED)
    }

    private fun toJson(d: BackupData) = JSONObject()
        .put("businessName", d.businessName)
        .put("currency", d.currency)
        .put("daysAhead", d.rules.daysAhead)
        .put("dueToday", d.rules.dueToday)
        .put("overdueEveryDays", d.rules.overdueEveryDays)
        .put("templates", JSONObject().also { o -> d.templates.forEach { (k, v) -> o.put(k.name, v) } })
        .put("customers", d.customers.toJsonArray {
            put("id", it.id).put("name", it.name).put("phone", it.phone).put("address", it.address)
        })
        .put("loans", d.loans.toJsonArray {
            put("id", it.id).put("customerId", it.customerId).put("principalCents", it.principalCents)
                .put("rateBps", it.rateBps).put("installments", it.installments).put("period", it.period.name)
                .put("givenDate", it.givenDate.toString()).put("remindersEnabled", it.remindersEnabled)
                .put("rateBasis", it.rateBasis.name)
            it.settlement?.let { s -> put("settledOn", s.on.toString()).put("settledInterestCents", s.interestCents) }
        })
        .put("payments", d.payments.toJsonArray {
            put("id", it.id).put("loanId", it.loanId).put("amountCents", it.amountCents)
                .put("paidOn", it.paidOn.toString()).put("createdAt", it.createdAt)
        })
        .put("reminderLogs", d.reminderLogs.toJsonArray {
            put("id", it.id).put("loanId", it.loanId).put("type", it.type.name)
                .put("dueDate", it.dueDate.toString()).put("sentOn", it.sentOn.toString()).put("createdAt", it.createdAt)
        })

    private fun fromJson(o: JSONObject, createdAt: Long) = BackupData(
        createdAt = createdAt,
        businessName = o.getString("businessName"),
        currency = o.getString("currency"),
        rules = ReminderRules(o.getInt("daysAhead"), o.getBoolean("dueToday"), o.getInt("overdueEveryDays")),
        templates = o.getJSONObject("templates").let { t ->
            MessageType.entries.filter { t.has(it.name) }.associateWith { t.getString(it.name) }
        },
        customers = o.getJSONArray("customers").mapObjects {
            Customer(it.getLong("id"), it.getString("name"), it.getString("phone"), it.getString("address"))
        },
        loans = o.getJSONArray("loans").mapObjects {
            Loan(it.getLong("id"), it.getLong("customerId"), it.getLong("principalCents"), it.getInt("rateBps"),
                it.getInt("installments"), InstallmentPeriod.valueOf(it.getString("period")),
                LocalDate.parse(it.getString("givenDate")), it.getBoolean("remindersEnabled"),
                if (it.has("rateBasis")) RateBasis.valueOf(it.getString("rateBasis")) else RateBasis.WHOLE_LOAN,
                if (it.has("settledOn")) Settlement(LocalDate.parse(it.getString("settledOn")), it.getLong("settledInterestCents")) else null)
        },
        payments = o.getJSONArray("payments").mapObjects {
            Payment(it.getLong("id"), it.getLong("loanId"), it.getLong("amountCents"),
                LocalDate.parse(it.getString("paidOn")), it.getLong("createdAt"))
        },
        reminderLogs = o.getJSONArray("reminderLogs").mapObjects {
            ReminderLog(it.getLong("id"), it.getLong("loanId"), MessageType.valueOf(it.getString("type")),
                LocalDate.parse(it.getString("dueDate")), LocalDate.parse(it.getString("sentOn")), it.getLong("createdAt"))
        },
    )

    private fun <T> List<T>.toJsonArray(fill: JSONObject.(T) -> Unit) =
        JSONArray().also { array -> forEach { item -> array.put(JSONObject().apply { fill(item) }) } }

    private fun <T> JSONArray.mapObjects(read: (JSONObject) -> T): List<T> =
        (0 until length()).map { read(getJSONObject(it)) }

    private fun randomBytes(size: Int) = ByteArray(size).also { SecureRandom().nextBytes(it) }
    private fun b64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)
    private fun unb64(text: String): ByteArray = Base64.getDecoder().decode(text)
}

data class RemoteBackup(val id: String, val name: String, val createdAt: Long, val sizeBytes: Long)

object BackupRetention {
    const val KEEP_DAYS = 3L

    /**
     * Keeps the newest backup of each of the last [KEEP_DAYS] days. The newest backup of all is always kept,
     * however old it is, so a phone that was off for weeks never deletes its only copy.
     */
    fun toDelete(backups: List<RemoteBackup>, now: Long, zone: ZoneId): List<RemoteBackup> {
        fun day(millis: Long) = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
        val oldestKept = day(now).minusDays(KEEP_DAYS - 1)
        val sorted = backups.sortedByDescending { it.createdAt }
        val keep = sorted.groupBy { day(it.createdAt) }
            .filterKeys { !it.isBefore(oldestKept) }
            .map { it.value.first().id }.toSet() + listOfNotNull(sorted.firstOrNull()?.id)
        return sorted.filter { it.id !in keep }
    }
}
