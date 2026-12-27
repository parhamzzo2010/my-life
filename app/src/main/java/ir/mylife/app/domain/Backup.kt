package ir.mylife.app.domain

/** Small strict JSON reader/writer so backups can be unit-tested on a plain JVM. */
object Json {
    fun write(value: Any?): String = StringBuilder().also { write(it, value) }.toString()

    private fun write(out: StringBuilder, v: Any?) {
        when (v) {
            null -> out.append("null")
            is String -> {
                out.append('"')
                for (c in v) when {
                    c == '"' -> out.append("\\\"")
                    c == '\\' -> out.append("\\\\")
                    c < ' ' -> out.append("\\u").append(c.code.toString(16).padStart(4, '0'))
                    else -> out.append(c)
                }
                out.append('"')
            }
            is Number, is Boolean -> out.append(v.toString())
            is Map<*, *> -> {
                out.append('{')
                v.entries.forEachIndexed { i, e ->
                    if (i > 0) out.append(',')
                    write(out, e.key.toString())
                    out.append(':')
                    write(out, e.value)
                }
                out.append('}')
            }
            is List<*> -> {
                out.append('[')
                v.forEachIndexed { i, e ->
                    if (i > 0) out.append(',')
                    write(out, e)
                }
                out.append(']')
            }
            else -> error("unsupported")
        }
    }

    fun read(text: String): Any? {
        val p = Parser(text)
        val v = p.value(0)
        p.space()
        require(p.i == text.length) { "trailing data" }
        return v
    }

    private class Parser(val s: String) {
        var i = 0
        fun space() { while (i < s.length && s[i].isWhitespace()) i++ }
        fun peek(): Char { space(); require(i < s.length) { "unexpected end" }; return s[i] }
        fun expect(c: Char) { require(peek() == c) { "expected $c" }; i++ }

        fun value(depth: Int): Any? {
            require(depth < 16) { "too deep" }
            return when (peek()) {
                '{' -> {
                    i++
                    val map = LinkedHashMap<String, Any?>()
                    if (peek() == '}') { i++; return map }
                    while (true) {
                        require(peek() == '"') { "key expected" }
                        val k = string()
                        expect(':')
                        map[k] = value(depth + 1)
                        if (peek() == ',') { i++; continue }
                        expect('}')
                        return map
                    }
                    @Suppress("UNREACHABLE_CODE") map
                }
                '[' -> {
                    i++
                    val list = ArrayList<Any?>()
                    if (peek() == ']') { i++; return list }
                    while (true) {
                        list.add(value(depth + 1))
                        if (peek() == ',') { i++; continue }
                        expect(']')
                        return list
                    }
                    @Suppress("UNREACHABLE_CODE") list
                }
                '"' -> string()
                else -> {
                    val start = i
                    while (i < s.length && s[i] !in ",]}" && !s[i].isWhitespace()) i++
                    when (val word = s.substring(start, i)) {
                        "true" -> true
                        "false" -> false
                        "null" -> null
                        else -> requireNotNull(word.toLongOrNull()) { "bad value" }
                    }
                }
            }
        }

        fun string(): String {
            expect('"')
            val out = StringBuilder()
            while (true) {
                require(i < s.length) { "unterminated string" }
                val c = s[i++]
                if (c == '"') return out.toString()
                if (c != '\\') { out.append(c); continue }
                require(i < s.length) { "bad escape" }
                when (val e = s[i++]) {
                    '"', '\\', '/' -> out.append(e)
                    'n' -> out.append('\n')
                    't' -> out.append('\t')
                    'r' -> out.append('\r')
                    'b' -> out.append('\b')
                    'f' -> out.append('\u000c')
                    'u' -> {
                        require(i + 4 <= s.length) { "bad escape" }
                        out.append(s.substring(i, i + 4).toInt(16).toChar())
                        i += 4
                    }
                    else -> error("bad escape")
                }
            }
        }
    }
}

private typealias Obj = Map<*, *>

private fun Obj.str(k: String) = this[k] as? String ?: error("missing $k")
private fun Obj.num(k: String) = this[k] as? Long ?: error("missing $k")
private fun Obj.bool(k: String) = this[k] as? Boolean ?: error("missing $k")
private fun <T> Obj.items(k: String, f: (Obj) -> T): List<T> =
    (this[k] as? List<*> ?: error("missing $k")).map { f(it as Obj) }

object BackupCodec {
    private const val VERSION = 1L

    fun encode(s: Snapshot): String = Json.write(
        mapOf(
            "app" to "MyLife", "version" to VERSION,
            "activities" to s.activities.map {
                mapOf("id" to it.id, "title" to it.title, "description" to it.description, "date" to it.date,
                    "period" to it.period.name, "type" to it.type.name, "pattern" to it.pattern.name,
                    "done" to it.done, "createdAt" to it.createdAt)
            },
            "patterns" to s.patterns.map { mapOf("date" to it.key, "pattern" to it.value.name) },
            "transactions" to s.transactions.map {
                mapOf("id" to it.id, "title" to it.title, "amount" to it.amount, "type" to it.type.name,
                    "date" to it.date, "category" to it.category, "description" to it.description, "createdAt" to it.createdAt)
            },
            "purchases" to s.purchases.map {
                mapOf("id" to it.id, "name" to it.name, "price" to it.price, "date" to it.date, "category" to it.category,
                    "description" to it.description, "transactionId" to it.transactionId,
                    "ownsTransaction" to it.ownsTransaction, "createdAt" to it.createdAt)
            },
            "learnings" to s.learnings.map {
                mapOf("id" to it.id, "title" to it.title, "category" to it.category, "description" to it.description,
                    "related" to it.related, "createdAt" to it.createdAt)
            },
            "sleeps" to s.sleeps.map {
                mapOf("id" to it.id, "date" to it.date, "sleep" to it.sleepMinute, "wake" to it.wakeMinute)
            },
            "reviews" to s.reviews.map { mapOf("weekStart" to it.weekStart, "notes" to it.notes, "goals" to it.goals) },
            "checklist" to s.checklist.map {
                mapOf("id" to it.id, "weekStart" to it.weekStart, "title" to it.title, "done" to it.done, "createdAt" to it.createdAt)
            },
        ),
    )

    /** Throws when the file is not a complete, consistent MyLife backup. */
    fun decode(text: String): Snapshot {
        val root = Json.read(text.removePrefix("\uFEFF")) as? Obj ?: error("not a backup")
        require(root["app"] == "MyLife" && root.num("version") == VERSION) { "unsupported backup" }
        val s = Snapshot(
            activities = root.items("activities") {
                Activity(it.num("id"), it.str("title"), it.str("description"), it.num("date"), Period.valueOf(it.str("period")),
                    ActivityType.valueOf(it.str("type")), DayPattern.valueOf(it.str("pattern")), it.bool("done"), it.num("createdAt"))
            },
            patterns = root.items("patterns") { it.num("date") to DayPattern.valueOf(it.str("pattern")) }.toMap(),
            transactions = root.items("transactions") {
                Transaction(it.num("id"), it.str("title"), it.num("amount"), TxType.valueOf(it.str("type")), it.num("date"),
                    it.str("category"), it.str("description"), it.num("createdAt"))
            },
            purchases = root.items("purchases") {
                Purchase(it.num("id"), it.str("name"), it.num("price"), it.num("date"), it.str("category"), it.str("description"),
                    it["transactionId"] as? Long, it.bool("ownsTransaction"), it.num("createdAt"))
            },
            learnings = root.items("learnings") {
                Learning(it.num("id"), it.str("title"), it.str("category"), it.str("description"), it.str("related"), it.num("createdAt"))
            },
            sleeps = root.items("sleeps") {
                Sleep(it.num("id"), it.num("date"), it.num("sleep").toInt(), it.num("wake").toInt())
            },
            reviews = root.items("reviews") { Review(it.num("weekStart"), it.str("notes"), it.str("goals")) },
            checklist = root.items("checklist") {
                ChecklistItem(it.num("id"), it.num("weekStart"), it.str("title"), it.bool("done"), it.num("createdAt"))
            },
        )
        fun unique(ids: List<Long>) = require(ids.all { it > 0 } && ids.toSet().size == ids.size) { "bad ids" }
        unique(s.activities.map { it.id })
        unique(s.transactions.map { it.id })
        unique(s.purchases.map { it.id })
        unique(s.learnings.map { it.id })
        unique(s.sleeps.map { it.id })
        unique(s.checklist.map { it.id })
        require(s.transactions.all { it.amount in 1..MAX_AMOUNT } && s.purchases.all { it.price in 1..MAX_AMOUNT }) { "bad amount" }
        require(s.sleeps.all { it.sleepMinute in 0..1439 && it.wakeMinute in 0..1439 }) { "bad time" }
        val links = s.purchases.mapNotNull { it.transactionId }
        val expenses = s.transactions.filter { it.type == TxType.EXPENSE }.map { it.id }.toSet()
        require(links.toSet().size == links.size && links.all { it in expenses }) { "bad link" }
        return s
    }

    /** Adds `incoming` to `current` with new ids; existing records are never overwritten. */
    fun merge(current: Snapshot, incoming: Snapshot): Snapshot {
        fun <T> append(old: List<T>, new: List<T>, id: (T) -> Long, same: (T, T) -> Boolean, copy: (T, Long) -> T): Pair<List<T>, Map<Long, Long>> {
            var next = (old.maxOfOrNull(id) ?: 0L) + 1
            val out = old.toMutableList()
            val map = HashMap<Long, Long>()
            for (item in new) {
                val match = old.firstOrNull { same(it, item) }
                if (match != null) map[id(item)] = id(match)
                else {
                    map[id(item)] = next
                    out.add(copy(item, next++))
                }
            }
            return out to map
        }
        val tx = append(current.transactions, incoming.transactions, { it.id }, { a, b -> a.copy(id = 0) == b.copy(id = 0) }, { t, id -> t.copy(id = id) })
        val used = current.purchases.mapNotNull { it.transactionId }.toSet()
        val remapped = incoming.purchases.map { p ->
            val link = p.transactionId?.let { tx.second[it] }?.takeIf { it !in used }
            p.copy(transactionId = link, ownsTransaction = p.ownsTransaction && link != null)
        }
        val purchases = append(current.purchases, remapped, { it.id },
            { a, b -> a.name == b.name && a.price == b.price && a.date == b.date && a.createdAt == b.createdAt }, { p, id -> p.copy(id = id) })
        return Snapshot(
            activities = append(current.activities, incoming.activities, { it.id }, { a, b -> a.copy(id = 0) == b.copy(id = 0) }, { a, id -> a.copy(id = id) }).first,
            patterns = incoming.patterns + current.patterns,
            transactions = tx.first,
            purchases = purchases.first,
            learnings = append(current.learnings, incoming.learnings, { it.id }, { a, b -> a.copy(id = 0) == b.copy(id = 0) }, { a, id -> a.copy(id = id) }).first,
            sleeps = append(current.sleeps, incoming.sleeps, { it.id }, { a, b -> a.copy(id = 0) == b.copy(id = 0) }, { a, id -> a.copy(id = id) }).first,
            reviews = current.reviews + incoming.reviews.filter { r -> current.reviews.none { it.weekStart == r.weekStart } },
            checklist = append(current.checklist, incoming.checklist, { it.id }, { a, b -> a.copy(id = 0) == b.copy(id = 0) }, { a, id -> a.copy(id = id) }).first,
        )
    }
}
