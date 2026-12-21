package com.example.pocketlauncher.library

import java.io.IOException
import java.util.Locale

/**
 * Dreamcast GDI preflight. Validate files before registering them with the emulator.
 * Produce a private descriptor referencing generated aliases, not arbitrary paths.
 * Binary track bytes are never read by this planner.
 */
object GdiLayout {
    // Match the inspected Flycast GDI reader's descriptor and track limits.
    const val MAX_DESCRIPTOR_BYTES = 16 * 1024 - 1
    const val MAX_TRACKS = 99
    private val row = Regex("""^(\d+)\s+(\d+)\s+(\d+)\s+(\d+)\s+(?:"([^"]+)"|([^\s"]+))\s+(\d+)$""")
    private val count = Regex("""\d+""")
    private val trackExtensions = setOf("bin", "raw")

    /** The caller must enforce MAX_DESCRIPTOR_BYTES when reading from a provider. */
    @Throws(IOException::class)
    fun plan(entry: DiscSource, sources: List<DiscSource>, read: (DiscSource) -> String): DiscPlan {
        if (DiscLayout.extension(entry.path) != "gdi") throw IOException("Expected GDI descriptor")
        if (entry.size > MAX_DESCRIPTOR_BYTES) throw IOException("GDI descriptor too large")
        val text = read(entry)
        if (text.toByteArray(Charsets.UTF_8).size > MAX_DESCRIPTOR_BYTES) throw IOException("GDI descriptor too large")
        val lines = text.removePrefix("\uFEFF").lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        val header = lines.firstOrNull() ?: throw IOException("Empty GDI descriptor")
        val tracks = header.takeIf { count.matches(it) }?.toIntOrNull()
            ?: throw IOException("Invalid GDI track count")
        if (tracks !in 3..MAX_TRACKS || lines.size != tracks + 1) throw IOException("GDI track count mismatch")

        val index = DiscLayout.index(sources)
        val members = linkedMapOf<String, DiscMember>()
        val parent = entry.path.substringBeforeLast('/', "")
        val rewritten = mutableListOf(tracks.toString())
        var previousLba = -1L
        var totalBytes = 0L
        for ((i, line) in lines.drop(1).withIndex()) {
            val fields = row.matchEntire(line)?.groupValues ?: throw IOException("Invalid GDI track ${i + 1}")
            val number = fields[1].toIntOrNull() ?: throw IOException("Invalid GDI track number")
            val lba = fields[2].toLongOrNull() ?: throw IOException("Invalid GDI LBA")
            val type = fields[3].toIntOrNull() ?: throw IOException("Invalid GDI track type")
            val sectorSize = fields[4].toIntOrNull() ?: throw IOException("Invalid GDI sector size")
            val reference = fields[5].ifEmpty { fields[6] }
            val offset = fields[7].toLongOrNull() ?: throw IOException("Invalid GDI track offset")
            if (number != i + 1 || lba !in 0L..(0xffffffffL - 150L) || lba <= previousLba ||
                type !in setOf(0, 4) || sectorSize !in setOf(2048, 2352) ||
                (i == 0 && type != 4) || (i == 1 && type != 0) ||
                (i == 2 && (type != 4 || lba != 45000L)) ||
                offset !in 0L..Int.MAX_VALUE.toLong()) {
                throw IOException("Unsupported GDI track ${i + 1}")
            }
            previousLba = lba
            if (reference.any { it.code < 32 || it.code == 127 }) throw IOException("Unsafe GDI track name")
            val path = DiscLayout.resolve(parent, reference)
            val source = index[path.lowercase(Locale.ROOT)]?.singleOrNull()
                ?: throw IOException("Missing or ambiguous GDI track: " + reference.take(100))
            val extension = DiscLayout.extension(source.path)
            if (extension !in trackExtensions) throw IOException("GDI tracks must be BIN or RAW")
            if (source.size <= offset || (source.size - offset) % sectorSize != 0L)
                throw IOException("Invalid GDI track size: " + reference.take(100))
            val sectors = (source.size - offset) / sectorSize
            if (source.size - offset > 0xffffffffL || sectors - 1 > 0xffffffffL - 150L - lba)
                throw IOException("GDI track exceeds supported geometry")
            val member = members[source.path] ?: run {
                if (source.size > DiscLayout.MAX_BYTES - totalBytes) throw IOException("Disc collection exceeds staging limit")
                totalBytes += source.size
                DiscMember(source, "f${members.size + 1}.$extension").also { members[source.path] = it }
            }
            rewritten.add("$number $lba $type $sectorSize ${member.name} $offset")
        }
        val descriptor = rewritten.joinToString("\n", postfix = "\n")
        if (descriptor.toByteArray(Charsets.UTF_8).size > MAX_DESCRIPTOR_BYTES) throw IOException("GDI descriptor too large")
        return DiscPlan("f0.gdi", listOf(DiscMember(entry, "f0.gdi", descriptor)) + members.values)
    }
}
