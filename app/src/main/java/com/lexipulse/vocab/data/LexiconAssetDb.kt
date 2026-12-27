package com.lexipulse.vocab.data

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.lexipulse.vocab.domain.BookChapter
import com.lexipulse.vocab.domain.ConfusableCandidate
import com.lexipulse.vocab.domain.ExamBook
import com.lexipulse.vocab.domain.PresentationStrategy
import com.lexipulse.vocab.domain.SynonymGroup
import com.lexipulse.vocab.domain.SynonymMember
import com.lexipulse.vocab.domain.WordEntry
import com.lexipulse.vocab.domain.WordRoot
import java.io.File

class LexiconAssetDb(private val context: Context) {

    private val dbLock = Any()
    private var dbInstance: SQLiteDatabase? = null

    @Volatile
    private var cachedRootLabels: Map<Long, String>? = null

    @Volatile
    private var cachedIdToWordLower: Map<Long, String>? = null

    @Volatile
    private var cachedWordLowerToId: Map<String, Long>? = null

    private fun ensureDatabase(): SQLiteDatabase {
        dbInstance?.let { if (it.isOpen) return it }
        synchronized(dbLock) {
            dbInstance?.let { if (it.isOpen) return it }
            val dbFile = context.getDatabasePath(SEED_DB_NAME)
            dbFile.parentFile?.mkdirs()

            val markerFile = File(dbFile.parentFile, "$SEED_DB_NAME.sig")
            val assetLength = runCatching {
                context.assets.openFd(SEED_DB_NAME).use { it.length }
            }.getOrDefault(-1L)
            val expectedSig = "v1:$assetLength"
            val currentSig = if (markerFile.exists()) markerFile.readText().trim() else ""

            if (!dbFile.exists() || dbFile.length() == 0L || currentSig != expectedSig) {
                val tmpFile = File(dbFile.parentFile, "$SEED_DB_NAME.tmp")
                context.assets.open(SEED_DB_NAME).use { input ->
                    tmpFile.outputStream().use { output ->
                        input.copyTo(output, bufferSize = 64 * 1024)
                    }
                }
                if (dbFile.exists()) dbFile.delete()
                tmpFile.renameTo(dbFile)
                markerFile.writeText(expectedSig)
            }

            val opened = SQLiteDatabase.openDatabase(
                dbFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY
            )
            dbInstance = opened
            return opened
        }
    }

    fun warmup() {
        ensureDatabase()
        getAllRootLabels()
        ensureWordLowerMaps()
    }

    private fun ensureWordLowerMaps() {
        if (cachedIdToWordLower != null && cachedWordLowerToId != null) return
        val db = ensureDatabase()
        val idToLower = HashMap<Long, String>(6500)
        val lowerToId = HashMap<String, Long>(6500)
        db.rawQuery("SELECT id, word_lower FROM words", null).use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val wl = c.getString(1)
                idToLower[id] = wl
                lowerToId[wl] = id
            }
        }
        cachedIdToWordLower = idToLower
        cachedWordLowerToId = lowerToId
    }

    fun getAllWordLowerMap(): Map<Long, String> {
        cachedIdToWordLower?.let { return it }
        ensureWordLowerMaps()
        return cachedIdToWordLower.orEmpty()
    }

    fun getWordLowerToIdMap(): Map<String, Long> {
        cachedWordLowerToId?.let { return it }
        ensureWordLowerMaps()
        return cachedWordLowerToId.orEmpty()
    }

    fun getMeta(): Map<String, String> {
        val db = ensureDatabase()
        val result = mutableMapOf<String, String>()
        db.rawQuery("SELECT key, value FROM meta", null).use { c ->
            while (c.moveToNext()) {
                result[c.getString(0)] = c.getString(1)
            }
        }
        return result
    }

    fun getBookTotalCount(book: ExamBook): Int {
        val db = ensureDatabase()
        val col = bookFlagCol(book)
        db.rawQuery("SELECT COUNT(*) FROM words WHERE $col = 1", null).use { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    fun getBookWordIds(book: ExamBook): Set<Long> {
        val db = ensureDatabase()
        val col = bookFlagCol(book)
        val set = HashSet<Long>(6000)
        db.rawQuery("SELECT id FROM words WHERE $col = 1", null).use { c ->
            while (c.moveToNext()) {
                set.add(c.getLong(0))
            }
        }
        return set
    }

    fun getWordById(wordId: Long): WordEntry? {
        val db = ensureDatabase()
        db.rawQuery("SELECT $WORD_COLUMNS FROM words WHERE id = ? LIMIT 1", arrayOf(wordId.toString())).use { c ->
            return if (c.moveToFirst()) readWord(c) else null
        }
    }

    fun getWordsByIds(ids: Collection<Long>): Map<Long, WordEntry> {
        if (ids.isEmpty()) return emptyMap()
        val db = ensureDatabase()
        val map = LinkedHashMap<Long, WordEntry>(ids.size)
        for (chunk in ids.chunked(400)) {
            val placeholders = chunk.joinToString(",") { "?" }
            val args = chunk.map { it.toString() }.toTypedArray()
            db.rawQuery("SELECT $WORD_COLUMNS FROM words WHERE id IN ($placeholders)", args).use { c ->
                while (c.moveToNext()) {
                    val w = readWord(c)
                    map[w.id] = w
                }
            }
        }
        return map
    }

    fun searchWords(query: String, bookFilter: ExamBook?, limit: Int = 60): List<WordEntry> {
        val db = ensureDatabase()
        val trimmed = query.trim()
        val bookCond = bookFilter?.let { "AND ${bookFlagCol(it)} = 1" } ?: ""
        val orderExpr = bookFilter?.let { "${bookOrderCol(it)} ASC" } ?: "freq_score DESC"

        val sql: String
        val args: Array<String>
        if (trimmed.isEmpty()) {
            sql = "SELECT $WORD_COLUMNS FROM words WHERE 1=1 $bookCond ORDER BY $orderExpr LIMIT ?"
            args = arrayOf(limit.toString())
        } else {
            val lower = trimmed.lowercase()
            val prefixLike = "$lower%"
            val containsLike = "%$trimmed%"
            sql = """
                SELECT $WORD_COLUMNS FROM words
                WHERE (word_lower LIKE ? OR translation LIKE ?) $bookCond
                ORDER BY
                    CASE
                        WHEN word_lower = ? THEN 0
                        WHEN word_lower LIKE ? THEN 1
                        ELSE 2
                    END,
                    freq_score DESC
                LIMIT ?
            """.trimIndent()
            args = arrayOf(containsLike, containsLike, lower, prefixLike, limit.toString())
        }

        val list = mutableListOf<WordEntry>()
        db.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                list += readWord(c)
            }
        }
        return list
    }

    fun getChapters(book: ExamBook): List<BookChapter> {
        val db = ensureDatabase()
        val list = mutableListOf<BookChapter>()
        db.rawQuery(
            """
            SELECT book, chapter_index, title_zh, subtitle_zh, tier, dominant_root, word_count
            FROM book_chapters
            WHERE book = ?
            ORDER BY chapter_index ASC
            """.trimIndent(),
            arrayOf(book.code)
        ).use { c ->
            while (c.moveToNext()) {
                list += BookChapter(
                    book = ExamBook.fromCode(c.getString(0)),
                    chapterIndex = c.getInt(1),
                    titleZh = c.getString(2),
                    subtitleZh = c.getString(3),
                    tier = c.getInt(4),
                    dominantRoot = c.getString(5),
                    wordCount = c.getInt(6)
                )
            }
        }
        return list
    }

    fun getChapterWordIdsByChapter(book: ExamBook): Map<Int, List<Long>> {
        val db = ensureDatabase()
        val flagCol = bookFlagCol(book)
        val chapCol = bookChapterCol(book)
        val map = LinkedHashMap<Int, MutableList<Long>>()
        db.rawQuery(
            "SELECT $chapCol, id FROM words WHERE $flagCol = 1 AND $chapCol IS NOT NULL",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val chap = c.getInt(0)
                val wid = c.getLong(1)
                map.getOrPut(chap) { mutableListOf() }.add(wid)
            }
        }
        return map
    }

    fun getChapterWords(book: ExamBook, chapterIndex: Int): List<WordEntry> {
        val db = ensureDatabase()
        val flagCol = bookFlagCol(book)
        val chapCol = bookChapterCol(book)
        val orderCol = bookOrderCol(book)
        val list = mutableListOf<WordEntry>()
        db.rawQuery(
            """
            SELECT $WORD_COLUMNS FROM words
            WHERE $flagCol = 1 AND $chapCol = ?
            ORDER BY $orderCol ASC
            """.trimIndent(),
            arrayOf(chapterIndex.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list += readWord(c)
            }
        }
        return list
    }

    fun getNewWordCandidates(
        book: ExamBook,
        excludeWordIds: Set<Long>,
        strategy: PresentationStrategy,
        limit: Int
    ): List<WordEntry> {
        if (limit <= 0) return emptyList()
        val db = ensureDatabase()
        val flagCol = bookFlagCol(book)
        val orderClause = when (strategy) {
            PresentationStrategy.SCIENTIFIC_CLUSTER -> "${bookOrderCol(book)} ASC"
            PresentationStrategy.HIGH_FREQ_SPRINT -> "freq_score DESC, word_lower ASC"
            PresentationStrategy.ROOT_FAMILY_WORKSHOP ->
                "CASE WHEN primary_root_id IS NULL THEN 1 ELSE 0 END ASC, primary_root_id ASC, freq_score DESC"
        }

        val collected = mutableListOf<WordEntry>()
        db.rawQuery(
            "SELECT $WORD_COLUMNS FROM words WHERE $flagCol = 1 ORDER BY $orderClause",
            null
        ).use { c ->
            while (c.moveToNext() && collected.size < limit) {
                val id = c.getLong(0)
                if (id !in excludeWordIds) {
                    collected += readWord(c)
                }
            }
        }
        return collected
    }

    fun getAllRootLabels(): Map<Long, String> {
        cachedRootLabels?.let { return it }
        val db = ensureDatabase()
        val map = HashMap<Long, String>(1024)
        db.rawQuery("SELECT id, root_text, meaning_zh FROM word_roots", null).use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val root = c.getString(1)
                val zh = c.getString(2).split("、", "，", ";", "；").firstOrNull()?.trim().orEmpty()
                map[id] = if (zh.isNotEmpty()) "$root=$zh" else root
            }
        }
        cachedRootLabels = map
        return map
    }

    fun getRoots(query: String = "", limit: Int = 120): List<WordRoot> {
        val db = ensureDatabase()
        val trimmed = query.trim()
        val sql: String
        val args: Array<String>
        if (trimmed.isEmpty()) {
            sql = """
                SELECT id, root_key, root_text, root_class, origin, meaning_en, meaning_zh, word_count
                FROM word_roots
                ORDER BY
                    CASE root_class WHEN 'root' THEN 0 WHEN 'prefix' THEN 1 ELSE 2 END ASC,
                    word_count DESC
                LIMIT ?
            """.trimIndent()
            args = arrayOf(limit.toString())
        } else {
            val like = "%$trimmed%"
            sql = """
                SELECT id, root_key, root_text, root_class, origin, meaning_en, meaning_zh, word_count
                FROM word_roots
                WHERE root_text LIKE ? OR meaning_zh LIKE ? OR meaning_en LIKE ?
                ORDER BY word_count DESC
                LIMIT ?
            """.trimIndent()
            args = arrayOf(like, like, like, limit.toString())
        }

        val list = mutableListOf<WordRoot>()
        db.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                list += readRoot(c)
            }
        }
        return list
    }

    fun getRootById(rootId: Long): WordRoot? {
        val db = ensureDatabase()
        db.rawQuery(
            "SELECT id, root_key, root_text, root_class, origin, meaning_en, meaning_zh, word_count FROM word_roots WHERE id = ? LIMIT 1",
            arrayOf(rootId.toString())
        ).use { c ->
            return if (c.moveToFirst()) readRoot(c) else null
        }
    }

    fun getRootsForWord(wordId: Long): List<WordRoot> {
        val db = ensureDatabase()
        val list = mutableListOf<WordRoot>()
        db.rawQuery(
            """
            SELECT r.id, r.root_key, r.root_text, r.root_class, r.origin, r.meaning_en, r.meaning_zh, r.word_count
            FROM word_roots r
            INNER JOIN word_root_map m ON m.root_id = r.id
            WHERE m.word_id = ?
            ORDER BY m.is_primary DESC, r.word_count ASC
            """.trimIndent(),
            arrayOf(wordId.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list += readRoot(c)
            }
        }
        return list
    }

    fun getWordsForRoot(rootId: Long, limit: Int = 24): List<WordEntry> {
        val db = ensureDatabase()
        val list = mutableListOf<WordEntry>()
        db.rawQuery(
            """
            SELECT $WORD_COLUMNS_ALIAS FROM words w
            INNER JOIN word_root_map m ON m.word_id = w.id
            WHERE m.root_id = ?
            ORDER BY m.is_primary DESC, w.freq_score DESC
            LIMIT ?
            """.trimIndent(),
            arrayOf(rootId.toString(), limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list += readWord(c)
            }
        }
        return list
    }

    fun getSynonymGroups(bookFilter: ExamBook? = null, query: String = "", limit: Int = 80): List<SynonymGroup> {
        val db = ensureDatabase()
        val trimmed = query.trim()
        val args = mutableListOf<String>()
        val whereClauses = mutableListOf<String>("1=1")
        if (trimmed.isNotEmpty()) {
            whereClauses += "(g.title LIKE ? OR g.summary_zh LIKE ?)"
            args += "%$trimmed%"
            args += "%$trimmed%"
        }
        if (bookFilter != null) {
            val flagCol = bookFlagCol(bookFilter)
            whereClauses += "EXISTS (SELECT 1 FROM synonym_members sm INNER JOIN words w ON w.id = sm.word_id WHERE sm.group_id = g.id AND w.$flagCol = 1)"
        }
        args += limit.toString()

        val groups = mutableListOf<SynonymGroup>()
        db.rawQuery(
            """
            SELECT g.id, g.title, g.summary_zh, g.member_count
            FROM synonym_groups g
            WHERE ${whereClauses.joinToString(" AND ")}
            ORDER BY g.member_count DESC, g.id ASC
            LIMIT ?
            """.trimIndent(),
            args.toTypedArray()
        ).use { c ->
            while (c.moveToNext()) {
                groups += SynonymGroup(
                    id = c.getLong(0),
                    title = c.getString(1),
                    summaryZh = c.getString(2),
                    memberCount = c.getInt(3)
                )
            }
        }
        if (groups.isEmpty()) return emptyList()

        val memberMap = getMembersForGroups(db, groups.map { it.id })
        return groups.map { g -> g.copy(members = memberMap[g.id].orEmpty()) }
    }

    fun getSynonymGroupById(groupId: Long): SynonymGroup? {
        val db = ensureDatabase()
        var group: SynonymGroup? = null
        db.rawQuery(
            "SELECT id, title, summary_zh, member_count FROM synonym_groups WHERE id = ? LIMIT 1",
            arrayOf(groupId.toString())
        ).use { c ->
            if (c.moveToFirst()) {
                group = SynonymGroup(
                    id = c.getLong(0),
                    title = c.getString(1),
                    summaryZh = c.getString(2),
                    memberCount = c.getInt(3)
                )
            }
        }
        return group?.let { g ->
            val members = getMembersForGroups(db, listOf(g.id))[g.id].orEmpty()
            g.copy(members = members)
        }
    }

    private fun getMembersForGroups(db: SQLiteDatabase, groupIds: List<Long>): Map<Long, List<SynonymMember>> {
        if (groupIds.isEmpty()) return emptyMap()
        val map = mutableMapOf<Long, MutableList<SynonymMember>>()
        for (chunk in groupIds.chunked(300)) {
            val ph = chunk.joinToString(",") { "?" }
            val args = chunk.map { it.toString() }.toTypedArray()
            db.rawQuery(
                "SELECT group_id, word_id, word_text, nuance_zh FROM synonym_members WHERE group_id IN ($ph)",
                args
            ).use { c ->
                while (c.moveToNext()) {
                    val gid = c.getLong(0)
                    map.getOrPut(gid) { mutableListOf() }.add(
                        SynonymMember(
                            groupId = gid,
                            wordId = c.getLong(1),
                            wordText = c.getString(2),
                            nuanceZh = c.getString(3)
                        )
                    )
                }
            }
        }
        return map
    }

    fun getConfusableWords(wordId: Long, limit: Int = 6): List<ConfusableCandidate> {
        val db = ensureDatabase()
        val list = mutableListOf<ConfusableCandidate>()
        db.rawQuery(
            """
            SELECT $WORD_COLUMNS_ALIAS, cp.score, cp.reason
            FROM confusable_pairs cp
            INNER JOIN words w ON w.id = cp.confusable_word_id
            WHERE cp.word_id = ?
            ORDER BY cp.score DESC
            LIMIT ?
            """.trimIndent(),
            arrayOf(wordId.toString(), limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                val word = readWord(c)
                val score = c.getDouble(26)
                val reason = c.getString(27)
                list += ConfusableCandidate(word = word, score = score, reason = reason)
            }
        }
        return list
    }

    fun getRandomExamWords(book: ExamBook?, limit: Int = 30, minTier: Int = 1): List<WordEntry> {
        val db = ensureDatabase()
        val bookCond = book?.let { "AND ${bookFlagCol(it)} = 1" } ?: ""
        val list = mutableListOf<WordEntry>()
        db.rawQuery(
            """
            SELECT $WORD_COLUMNS FROM words
            WHERE difficulty_tier >= ? $bookCond
            ORDER BY RANDOM()
            LIMIT ?
            """.trimIndent(),
            arrayOf(minTier.toString(), limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list += readWord(c)
            }
        }
        return list
    }

    private fun bookFlagCol(book: ExamBook): String = when (book) {
        ExamBook.CET4 -> "is_cet4"
        ExamBook.CET6 -> "is_cet6"
        ExamBook.KY -> "is_ky"
    }

    private fun bookOrderCol(book: ExamBook): String = when (book) {
        ExamBook.CET4 -> "order_cet4"
        ExamBook.CET6 -> "order_cet6"
        ExamBook.KY -> "order_ky"
    }

    private fun bookChapterCol(book: ExamBook): String = when (book) {
        ExamBook.CET4 -> "chapter_cet4"
        ExamBook.CET6 -> "chapter_cet6"
        ExamBook.KY -> "chapter_ky"
    }

    private fun readWord(c: Cursor): WordEntry = WordEntry(
        id = c.getLong(0),
        word = c.getString(1),
        wordLower = c.getString(2),
        phonetic = c.getString(3),
        translation = c.getString(4),
        translationShort = c.getString(5),
        definition = c.getString(6),
        posPrimary = c.getString(7),
        collins = c.getInt(8),
        oxford = c.getInt(9),
        bnc = c.getInt(10),
        frq = c.getInt(11),
        exchange = c.getString(12),
        isCet4 = c.getInt(13) == 1,
        isCet6 = c.getInt(14) == 1,
        isKy = c.getInt(15) == 1,
        freqScore = c.getDouble(16),
        difficultyTier = c.getInt(17),
        primaryRootId = if (c.isNull(18)) null else c.getLong(18),
        synonymGroupId = if (c.isNull(19)) null else c.getLong(19),
        orderCet4 = if (c.isNull(20)) null else c.getInt(20),
        orderCet6 = if (c.isNull(21)) null else c.getInt(21),
        orderKy = if (c.isNull(22)) null else c.getInt(22),
        chapterCet4 = if (c.isNull(23)) null else c.getInt(23),
        chapterCet6 = if (c.isNull(24)) null else c.getInt(24),
        chapterKy = if (c.isNull(25)) null else c.getInt(25)
    )

    private fun readRoot(c: Cursor): WordRoot = WordRoot(
        id = c.getLong(0),
        rootKey = c.getString(1),
        rootText = c.getString(2),
        rootClass = c.getString(3),
        origin = c.getString(4),
        meaningEn = c.getString(5),
        meaningZh = c.getString(6),
        wordCount = c.getInt(7)
    )

    companion object {
        private const val SEED_DB_NAME = "vocab_seed.db"

        private const val WORD_COLUMNS =
            "id, word, word_lower, phonetic, translation, translation_short, definition, " +
                "pos_primary, collins, oxford, bnc, frq, exchange, is_cet4, is_cet6, is_ky, " +
                "freq_score, difficulty_tier, primary_root_id, synonym_group_id, " +
                "order_cet4, order_cet6, order_ky, chapter_cet4, chapter_cet6, chapter_ky"

        private const val WORD_COLUMNS_ALIAS =
            "w.id, w.word, w.word_lower, w.phonetic, w.translation, w.translation_short, w.definition, " +
                "w.pos_primary, w.collins, w.oxford, w.bnc, w.frq, w.exchange, w.is_cet4, w.is_cet6, w.is_ky, " +
                "w.freq_score, w.difficulty_tier, w.primary_root_id, w.synonym_group_id, " +
                "w.order_cet4, w.order_cet6, w.order_ky, w.chapter_cet4, w.chapter_cet6, w.chapter_ky"
    }
}
