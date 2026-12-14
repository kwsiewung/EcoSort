package com.ecosort.app

import android.content.Context
import androidx.room.*
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.util.UUID

internal val basicUnits = listOf("pieces", "g", "kg")
internal fun unitsFor(category: String) = when (category) {
    "Paper" -> basicUnits + "bundles"
    "Plastic", "Textiles" -> basicUnits + "bags"
    else -> basicUnits
}

internal fun recommendedUnit(category: String) = if (category == "Paper") "kg" else "pieces"
internal fun isWeight(unit: String) = unit == "kg" || unit == "g"
internal fun changeWeight(raw: String, from: String, to: String): String {
    if (from == to || !isWeight(from) || !isWeight(to) || !decimalInput.matches(raw.trim())) return raw
    return raw.trim().toBigDecimal().movePointRight(if (to == "g") 3 else -3).stripTrailingZeros().toPlainString()
}

internal fun displayDate(raw: String) = runCatching {
    LocalDate.parse(raw).format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.ENGLISH))
}.getOrDefault(raw)

internal fun withinPeriod(raw: String, period: String, today: LocalDate): Boolean {
    if (period == "All dates") return true
    val start = when (period) {
        "This week" -> today.with(java.time.DayOfWeek.MONDAY)
        "This month" -> today.withDayOfMonth(1)
        else -> today
    }
    return runCatching { LocalDate.parse(raw) in start..today }.getOrDefault(false)
}

private val decimalInput = Regex("""(?:[0-9]+(?:[.][0-9]*)?|[.][0-9]+)""")

internal fun quantityError(input: String, unit: String): String? {
    val text = input.trim()
    if (!decimalInput.matches(text)) return "Enter a number using digits and a decimal point only."
    val amount = text.toBigDecimalOrNull()
    if (amount == null || amount.toDouble() <= 0 || amount > java.math.BigDecimal(if (unit == "g") "1000000000" else "1000000")) {
        return if (unit == "g") "Enter a weight above 0 and up to 1,000,000,000 g." else "Enter a quantity above 0 and up to 1,000,000."
    }
    if (!isWeight(unit) && amount.stripTrailingZeros().scale() > 0) return "${unit.replaceFirstChar { it.uppercase() }} must be a whole number."
    return null
}

internal fun dateError(input: String): String? {
    val day = runCatching { LocalDate.parse(input.trim()) }.getOrNull()
    return if (day == null || day.year !in 1900..9999 || day > LocalDate.now())
        "Enter a valid date up to today in YYYY-MM-DD format." else null
}

internal fun recordCount(count: Int, prefix: String = "") =
    "$count $prefix" + if (count == 1) "record" else "records"

internal fun amountLabel(amount: Double, unit: String): String {
    val label = if (!isWeight(unit) && amount == 1.0) unit.removeSuffix("s") else unit
    return "${java.math.BigDecimal.valueOf(amount).stripTrailingZeros().toPlainString()} $label"
}

@Entity
data class RecyclingRecord(
    @PrimaryKey val id: String,
    val itemName: String,
    val category: String,
    val quantity: Double,
    val unit: String,
    val date: String,
    val centre: String = "",
    val photo: String? = null
)

@Dao
interface RecordDao {
    @Query("SELECT * FROM RecyclingRecord ORDER BY date DESC, rowid DESC")
    fun observe(): Flow<List<RecyclingRecord>>

    @Query("SELECT * FROM RecyclingRecord WHERE id = :id")
    suspend fun get(id: String): RecyclingRecord?

    @Query("SELECT EXISTS(SELECT 1 FROM RecyclingRecord WHERE photo = :name)")
    suspend fun usesPhoto(name: String): Boolean

    @Upsert
    suspend fun save(record: RecyclingRecord)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(records: List<RecyclingRecord>): List<Long>

    @Delete
    suspend fun delete(record: RecyclingRecord)
}

@Database(entities = [RecyclingRecord::class], version = 1, exportSchema = false)
abstract class EcoDatabase : RoomDatabase() {
    abstract fun records(): RecordDao

    companion object {
        private val instances = mutableMapOf<String, EcoDatabase>()

        fun open(context: Context, key: String = AccountSession.key(context)): EcoDatabase = synchronized(this) {
            instances.getOrPut(key) {
                Room.databaseBuilder(context.applicationContext, EcoDatabase::class.java, "ecosort$key.db").build()
            }
        }

        internal fun removeAccount(context: Context, key: String) = synchronized(this) {
            require(key.startsWith("_") && key.length > 1)
            instances.remove(key)?.close()
            context.deleteDatabase("ecosort$key.db")
        }
    }
}

class RecyclingRecordRepository(context: Context) {
    private val app = context.applicationContext
    private val key = AccountSession.key(context)
    private val dao = EcoDatabase.open(app, key).records()
    val records = dao.observe()

    suspend fun find(id: String) = dao.get(id)
    suspend fun discardUnused(name: String?) {
        if (name == null || !Regex("""[a-f0-9-]{36}[.](jpg|image)""").matches(name)) return
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            if (!dao.usesPhoto(name)) {
                val file = java.io.File(AccountSession.photos(app, key), name)
                if (file.exists() && !file.delete()) android.util.Log.w("EcoSort", "Photo cleanup deferred")
            }
        }
    }

    suspend fun delete(record: RecyclingRecord) {
        val old = dao.get(record.id)
        dao.delete(record)
        discardUnused(old?.photo)
    }

    suspend fun save(
        id: String?, category: String, quantity: String,
        unit: String, date: String, centre: String, photo: String?, itemName: String
    ) {
        val old = id?.let { checkNotNull(dao.get(it)) { "This record no longer exists." } }
        val label = itemName.trim().ifBlank { category }
        dao.save(validated(id ?: UUID.randomUUID().toString(), label,
            category, quantity, unit, date, centre, photo))
        if (old?.photo != photo) discardUnused(old?.photo)
    }

    private fun validated(
        id: String, item: String, category: String, quantity: String,
        unit: String, date: String, centre: String, photo: String?
    ): RecyclingRecord {
        require(category in categories) { "Choose a category." }
        require(item.isNotBlank() && item.trim().length <= 80) { "Invalid record label." }
        require(unit in unitsFor(category)) { "Choose a unit." }
        val name = recordLabel(category, item, centre)
        quantityError(quantity, unit)?.let { throw IllegalArgumentException(it) }
        dateError(date)?.let { throw IllegalArgumentException(it) }
        return RecyclingRecord(id, name, category, quantity.trim().toDouble(), unit, date.trim(), centre, photo)
    }

    // Copy only missing IDs. Each imported photo gets a separate file in the member directory.
    suspend fun copyGuestRecords(): Int = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        check(key.isNotEmpty() && AccountSession.active(app) == key)
        val source = EcoDatabase.open(app, "").records().observe().first()
        var added = 0
        for (record in source.asReversed()) {
            check(AccountSession.active(app) == key)
            if (dao.get(record.id) != null) continue
            val photo = record.photo?.takeIf { Regex("[a-f0-9-]{36}[.](jpg|image)").matches(it) }
            val file = photo?.let { java.io.File(AccountSession.photos(app, ""), it) }
            val copy = if (file != null && file.isFile) {
                val dir = AccountSession.photos(app, key)
                dir.mkdirs()
                val target = java.io.File(dir, "${UUID.randomUUID()}.${file.extension}")
                file.copyTo(target)
                target.name
            } else null
            if (dao.insertMissing(listOf(record.copy(photo = copy))).single() != -1L) added++
            else discardUnused(copy)
        }
        added
    }

    private suspend fun backup() = let {
        check(AccountSession.active(app) == key) { "Please sign in again." }
        if (key.isNotEmpty()) {
            val member = checkNotNull(AccountSession.user(app))
            check(AccountSession.owner(member) == key && member.isEmailVerified)
            return@let AccountSession.cloud(app).collection("backups").document(member.uid)
        }
        check(FirebaseApp.getApps(app).isNotEmpty()) { "Firebase is not configured." }
        val auth = FirebaseAuth.getInstance()
        val uid = auth.currentUser?.takeIf { it.isAnonymous }?.uid
        checkNotNull(uid) { "Log in to use cloud backups." }
        FirebaseFirestore.getInstance().collection("backups").document(uid)
    }

    suspend fun upload(snapshot: List<RecyclingRecord>) {
        require(snapshot.size <= 200) { "This demo supports up to 200 records per backup." }
        val rows = snapshot.map {
            mapOf("id" to it.id, "itemName" to it.itemName, "category" to it.category,
                "quantity" to it.quantity, "unit" to it.unit, "date" to it.date, "centre" to it.centre)
        }
        backup().set(mapOf("records" to rows)).await()
    }

    suspend fun restore(): Int {
        val document = backup().get(Source.SERVER).await()
        check(document.exists()) { "No cloud backup exists for this installation." }
        val rows = document.get("records") as? List<*> ?: error("Invalid cloud backup.")
        require(rows.size <= 200) { "Invalid cloud backup size." }
        val records = rows.map { row ->
            val data = row as? Map<*, *> ?: error("Invalid record in cloud backup.")
            val id = data["id"] as? String ?: error("Missing record ID.")
            UUID.fromString(id)
            validated(id, data["itemName"] as? String ?: "", data["category"] as? String ?: "",
                (data["quantity"] as? Number)?.toString()?.toBigDecimalOrNull()?.toPlainString().orEmpty(), data["unit"] as? String ?: "",
                data["date"] as? String ?: "", data["centre"] as? String ?: "", null)
        }
        return dao.insertMissing(records).count { it != -1L }
    }
}

class RecyclingAnalytics {
    fun totals(records: List<RecyclingRecord>) = records.groupBy { if (isWeight(it.unit)) "kg" else it.unit }
        .mapValues { (_, rows) -> rows.sumOf {
            java.math.BigDecimal.valueOf(it.quantity).movePointLeft(if (it.unit == "g") 3 else 0)
        }.toDouble() }.toSortedMap()

    fun categories(records: List<RecyclingRecord>) = records.groupingBy { it.category }
        .eachCount().toSortedMap()
}

// Only summaries are rounded. Record details keep the original quantity and unit.
internal fun summaryWeight(kg: Double): Pair<String, String> {
    val grams = kg > 0 && kg < 1
    val unit = if (grams) "g" else "kg"
    val exact = java.math.BigDecimal.valueOf(kg).movePointRight(if (grams) 3 else 0)
    val rounded = exact.setScale(3, java.math.RoundingMode.HALF_UP).stripTrailingZeros()
    val label = when {
        rounded.compareTo(exact) == 0 -> rounded.toPlainString()
        rounded.signum() == 0 -> "<0.001"
        else -> "≈" + rounded.toPlainString()
    }
    return label to unit
}

internal fun totalLabel(amount: Double, unit: String): String {
    if (unit != "kg") return amountLabel(amount, unit)
    val (value, displayUnit) = summaryWeight(amount)
    return "$value $displayUnit"
}
