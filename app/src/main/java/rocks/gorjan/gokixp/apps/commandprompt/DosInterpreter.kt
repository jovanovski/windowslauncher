package rocks.gorjan.gokixp.apps.commandprompt

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The shells the prompt can pretend to be. Windows 3.1 and 98 answer in DOS's words, XP and
 * later in cmd.exe's; [nt] is the line between the two.
 */
enum class DosEra(val windowTitle: String, val nt: Boolean) {
    DOS31("MS-DOS Prompt", false),
    WIN98("MS-DOS Prompt", false),
    XP("Command Prompt", true),
    VISTA("Command Prompt", true),
    WIN7("Command Prompt", true)
}

/**
 * What one line did. [output] is appended to the screen as is, so a question that is waiting
 * for an answer simply has no trailing newline. [color] is a DOS attribute byte (background
 * nibble, foreground nibble).
 */
data class DosResult(
    val output: String = "",
    val clear: Boolean = false,
    val exit: Boolean = false,
    val color: Int? = null
)

/**
 * A small MS-DOS / cmd.exe look-alike over a real directory, which is C:.
 *
 * It never starts a process: every command is implemented here, and a bare program name only
 * asks [launch] to open one of the launcher's own apps. No path can leave [rootDir]; paths are
 * checked on their resolved form so a symlink inside the tree cannot lead out either, and so is
 * every file a wildcard finds. Nothing is deleted or overwritten without a yes.
 *
 * Not thread-safe by design. The window calls it from one background thread so that copying
 * or listing a big folder never blocks the UI, and reads [prompt] and [awaitingAnswer] from
 * the main thread, which is why those two fields are volatile.
 *
 * @throws IOException if [rootDir] cannot be reached, for example while the storage is unmounted
 */
class DosInterpreter(
    rootDir: File,
    val era: DosEra,
    private val programs: Map<String, String> = emptyMap(),
    private val launch: (String) -> Unit = {},
    private val nowMillis: () -> Long = System::currentTimeMillis
) {
    private val root: File = rootDir.toPath().toRealPath().toFile()
    private val nt get() = era.nt

    @Volatile private var cwd: List<String> = emptyList()
    @Volatile private var pending: ((String) -> DosResult)? = null

    val awaitingAnswer: Boolean get() = pending != null

    fun banner(): String = when (era) {
        DosEra.DOS31 -> "Microsoft(R) MS-DOS(R) Version 6.22\n    (C)Copyright Microsoft Corp 1981-1994.\n\n"
        DosEra.WIN98 -> "Microsoft(R) Windows 98\n   (C)Copyright Microsoft Corp 1981-1999.\n\n"
        DosEra.XP -> "Microsoft Windows XP [Version 5.1.2600]\n(C) Copyright 1985-2001 Microsoft Corp.\n\n"
        DosEra.VISTA -> "Microsoft Windows [Version 6.0.6002]\nCopyright (c) 2006 Microsoft Corporation.  All rights reserved.\n\n"
        DosEra.WIN7 -> "Microsoft Windows [Version 6.1.7601]\nCopyright (c) 2009 Microsoft Corporation.  All rights reserved.\n\n"
    }

    private fun versionLine(): String = when (era) {
        DosEra.DOS31 -> "MS-DOS Version 6.22"
        DosEra.WIN98 -> "Windows 98 [Version 4.10.2222]"
        DosEra.XP -> "Microsoft Windows XP [Version 5.1.2600]"
        DosEra.VISTA -> "Microsoft Windows [Version 6.0.6002]"
        DosEra.WIN7 -> "Microsoft Windows [Version 6.1.7601]"
    }

    /** Empty while a question is open: the question itself is the last thing on the screen. */
    fun prompt(): String = if (pending != null) "" else "${displayPath(cwd)}>"

    private fun displayPath(segs: List<String>) = "C:\\" + segs.joinToString("\\")

    fun execute(line: String): DosResult {
        pending?.let {
            pending = null
            return guarded { it(line.trim()) }
        }
        val text = line.trim()
        if (text.isEmpty()) return DosResult()
        return guarded { dispatch(text) }
    }

    private fun guarded(block: () -> DosResult): DosResult = try {
        block()
    } catch (e: SecurityException) {
        err(ACCESS_DENIED)
    } catch (e: IOException) {
        err(ACCESS_DENIED)
    }

    // ------------------------------------------------------------------ messages

    private fun err(message: String) = DosResult("$message\n")
    private fun badCommand(word: String) =
        err(if (nt) "'$word' is not recognized as an internal or external command,\noperable program or batch file." else "Bad command or file name")
    private fun syntaxError() = err(if (nt) "The syntax of the command is incorrect." else "Required parameter missing")
    private fun invalidParameter() = err(if (nt) "The syntax of the command is incorrect." else "Invalid parameter")
    private fun invalidDirectory() = err(if (nt) "The system cannot find the path specified." else "Invalid directory")
    private fun fileNotFound(name: String = "") =
        err(if (nt) "The system cannot find the file specified." else if (name.isEmpty()) "File not found" else "File not found - $name")
    private fun duplicateName() =
        err(if (nt) "A duplicate file name exists, or the file\ncannot be found." else "Duplicate file name or file not found")

    // ------------------------------------------------------------------ parsing

    private fun dispatch(text: String): DosResult {
        if (text.length == 2 && text[1] == ':' && text[0].isLetter()) {
            return if (text[0].uppercaseChar() == 'C') DosResult()
            else err(if (nt) "The system cannot find the drive specified." else "Invalid drive specification")
        }
        val name = text.takeWhile { it.isLetterOrDigit() || it == '_' }
        val rest = text.substring(name.length)
        val firstWord = text.takeWhile { !it.isWhitespace() }
        if (name.isEmpty()) return badCommand(firstWord)

        val ext = EXECUTABLE_SUFFIX.find(rest)
        val args = when {
            ext != null -> rest.substring(ext.value.length)
            rest.isEmpty() || rest[0].isWhitespace() || rest[0] == '/' -> rest
            (rest[0] == '.' || rest[0] == '\\') && name.lowercase() in DOT_OR_SLASH_OK -> rest
            else -> return badCommand(firstWord)
        }
        val command = name.lowercase()
        if (ext != null) return runProgram(command, firstWord)

        val toks = tokens(args)
        val switches = toks.filter { it.startsWith("/") }.map { it.lowercase() }
        val params = toks.filterNot { it.startsWith("/") }
        if ("/?" in switches && command in USAGE) return DosResult(USAGE.getValue(command) + "\n")

        return when (command) {
            "help" -> help(params)
            "ver" -> DosResult("\n${versionLine()}\n\n")
            "cls" -> DosResult(clear = true)
            "exit" -> DosResult(exit = true)
            "dir" -> dir(params, switches)
            "cd", "chdir" -> cd(args)
            "type" -> type(params)
            "md", "mkdir" -> md(params)
            "rd", "rmdir" -> rd(params)
            "copy" -> copy(params)
            "ren", "rename" -> ren(params)
            "del", "erase" -> del(params)
            "echo" -> echo(args)
            "date" -> date(switches)
            "time" -> time(switches)
            "tree" -> tree(params)
            "color" -> color(args)
            "start" -> if (params.isEmpty()) DosResult() else runProgram(params[0].lowercase().removeSuffix(".exe"), params[0])
            else -> runProgram(command, firstWord)
        }
    }

    /** Words split on spaces, quotes keep spaces together, and a slash always starts a switch. */
    private fun tokens(args: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var quoted = false
        fun flush() { if (cur.isNotEmpty()) { out.add(cur.toString()); cur.clear() } }
        for (ch in args) {
            when {
                ch == '"' -> quoted = !quoted
                quoted -> cur.append(ch)
                ch.isWhitespace() -> flush()
                ch == '/' -> { flush(); cur.append(ch) }
                else -> cur.append(ch)
            }
        }
        flush()
        return out
    }

    private fun runProgram(command: String, shown: String): DosResult {
        val target = programs[ALIASES[command] ?: command] ?: return badCommand(shown)
        launch(target)
        return DosResult()
    }

    // ------------------------------------------------------------------ paths

    private class Target(val segs: List<String>, val file: File)
    private class Spec(val target: Target, val pattern: String?)

    /**
     * A DOS path turned into a place under the root. A name that is not there yet keeps the
     * spelling it was typed in; one that is keeps the spelling it has. Null for anything
     * malformed or leading out of the root.
     */
    private fun resolve(arg: String): Target? {
        var s = arg.trim().replace('/', '\\')
        var segs = cwd
        if (s.length >= 2 && s[1] == ':') {
            if (s[0].uppercaseChar() != 'C') return null
            s = s.substring(2)
        }
        if (s.startsWith("\\")) segs = emptyList()
        for (part in s.split('\\')) {
            when {
                part.isEmpty() || part == "." -> {}
                part == ".." -> if (segs.isNotEmpty()) segs = segs.dropLast(1)
                part.all { it == '.' } || part.any { it in ILLEGAL_NAME_CHARS } -> return null
                else -> {
                    val real = fileOf(segs).list()?.firstOrNull { it.equals(part, ignoreCase = true) } ?: part
                    segs = segs + real
                }
            }
        }
        val file = fileOf(segs)
        return if (isInsideRoot(file)) Target(segs, file) else null
    }

    private fun fileOf(segs: List<String>): File = segs.fold(root) { dir, s -> File(dir, s) }

    private fun isInsideRoot(file: File): Boolean {
        val real = realPath(file) ?: return false
        return real == root || real.path.startsWith(root.path + File.separator)
    }

    /**
     * The file with every symlink resolved, also for a name that does not exist yet (its folder
     * is resolved instead). Null for a link that points nowhere, which could be written through.
     * toRealPath rather than canonicalFile, since the latter leaves symlinks alone on Windows.
     */
    private fun realPath(file: File): File? {
        val path = file.toPath()
        return try {
            when {
                Files.exists(path) -> path.toRealPath().toFile()
                Files.isSymbolicLink(path) -> null
                else -> realPath(file.parentFile ?: return file)?.let { File(it, file.name) }
            }
        } catch (e: IOException) {
            null
        }
    }

    /** Like [resolve], but a wildcard in the last name makes the folder in front of it the target. */
    private fun resolveSpec(arg: String): Spec? {
        val sep = maxOf(arg.lastIndexOf('\\'), arg.lastIndexOf('/'), arg.lastIndexOf(':'))
        val last = arg.substring(sep + 1)
        if (last.contains('*') || last.contains('?')) {
            val dir = resolve(if (sep < 0) "." else arg.substring(0, sep + 1)) ?: return null
            return Spec(dir, last)
        }
        return Spec(resolve(arg) ?: return null, null)
    }

    private fun globMatcher(pattern: String): (String) -> Boolean {
        if (pattern == "*" || pattern == "*.*") return { true }
        val sb = StringBuilder()
        for (ch in pattern) {
            when (ch) {
                '*' -> sb.append(".*")
                '?' -> sb.append('.')
                else -> sb.append(Regex.escape(ch.toString()))
            }
        }
        val regex = Regex(sb.toString(), RegexOption.IGNORE_CASE)
        return { regex.matches(it) }
    }

    private fun matchesAll(pattern: String?) = pattern == "*" || pattern == "*.*"

    private fun byName(files: List<File>) = files.sortedBy { it.name.lowercase() }

    // ------------------------------------------------------------------ commands

    private fun help(params: List<String>): DosResult {
        val topic = params.firstOrNull()?.lowercase()
        if (topic != null) return USAGE[topic]?.let { DosResult(it + "\n") } ?: err(if (nt) "This command is not supported by the help utility." else "Bad command or file name")
        val sb = StringBuilder(if (nt) "For more information on a specific command, type HELP command-name\n" else "")
        for ((cmd, text) in USAGE) sb.append(cmd.uppercase().padEnd(10)).append(text.substringBefore('\n')).append('\n')
        sb.append("START     Opens a program, for example START NOTEPAD.\n")
        return DosResult(sb.toString())
    }

    private fun cd(rawArgs: String): DosResult {
        val a = rawArgs.trim().replace(Regex("^/d\\s*", RegexOption.IGNORE_CASE), "").trim().removeSurrounding("\"")
        if (a.isEmpty()) return DosResult(displayPath(cwd) + "\n")
        val t = resolve(a) ?: return invalidDirectory()
        if (!t.file.isDirectory) return invalidDirectory()
        cwd = t.segs
        return DosResult()
    }

    private fun dir(params: List<String>, switches: List<String>): DosResult {
        val spec = resolveSpec(params.firstOrNull() ?: ".") ?: return err(if (nt) "File Not Found" else "File not found")
        val shownSegs: List<String>
        var entries: List<File>
        var dots = false
        if (spec.pattern != null) {
            val dir = spec.target.file
            if (!dir.isDirectory) return err(if (nt) "File Not Found" else "File not found")
            val match = globMatcher(spec.pattern)
            entries = (dir.listFiles() ?: return err(ACCESS_DENIED)).filter { match(it.name) }
            shownSegs = spec.target.segs
            dots = spec.target.segs.isNotEmpty() && matchesAll(spec.pattern)
        } else if (spec.target.file.isDirectory) {
            entries = spec.target.file.listFiles()?.toList() ?: return err(ACCESS_DENIED)
            shownSegs = spec.target.segs
            dots = spec.target.segs.isNotEmpty()
        } else if (spec.target.file.exists()) {
            entries = listOf(spec.target.file)
            shownSegs = spec.target.segs.dropLast(1)
        } else {
            return err(if (nt) "File Not Found" else "File not found")
        }
        val dirs = byName(entries.filter { it.isDirectory })
        val files = byName(entries.filter { !it.isDirectory })
        if (dirs.isEmpty() && files.isEmpty() && !dots) return err(if (nt) "File Not Found" else "File not found")

        val sb = StringBuilder()
        if (nt) sb.append(" Volume in drive C has no label.\n") else sb.append(" Volume in drive C is ANDROID\n")
        sb.append(" Volume Serial Number is 4A3F-2B1C\n")
        if (nt) sb.append('\n')
        sb.append(" Directory of ${displayPath(shownSegs)}\n\n")

        val wide = "/w" in switches
        val shown = mutableListOf<Pair<String, File?>>()
        if (dots) { shown.add("." to null); shown.add(".." to null) }
        dirs.forEach { shown.add(it.name to it) }
        files.forEach { shown.add(it.name to it) }
        if (wide) {
            val cell = (shown.maxOf { it.first.length } + 4).coerceAtMost(40)
            val perRow = (80 / cell).coerceAtLeast(1)
            shown.chunked(perRow).forEach { row ->
                row.forEach { (n, f) -> sb.append((if (f == null || f.isDirectory) "[$n]" else n).padEnd(cell)) }
                sb.setLength(sb.trimEnd().length)
                sb.append('\n')
            }
        } else {
            for ((n, f) in shown) sb.append(dirLine(n, f)).append('\n')
        }

        val bytes = files.sumOf { it.length() }
        val dirCount = dirs.size + if (dots) 2 else 0
        val free = root.usableSpace
        if (nt) {
            sb.append("${fmt(files.size).padStart(16)} File(s) ${fmt(bytes).padStart(14)} bytes\n")
            sb.append("${fmt(dirCount).padStart(16)} Dir(s)  ${fmt(free).padStart(14)} bytes free\n")
        } else {
            sb.append("${fmt(files.size).padStart(10)} file(s) ${fmt(bytes).padStart(14)} bytes\n")
            sb.append("${fmt(dirCount).padStart(10)} dir(s)  ${fmt(free).padStart(14)} bytes free\n")
        }
        return DosResult(sb.toString())
    }

    private fun dirLine(name: String, file: File?): String {
        val isDir = file == null || file.isDirectory
        val stamp = Date(file?.lastModified() ?: nowMillis())
        return if (nt) {
            val date = SimpleDateFormat("MM/dd/yyyy  hh:mm a", Locale.US).format(stamp)
            val field = if (isDir) "    <DIR>          " else fmt(file!!.length()).padStart(18) + " "
            "$date$field$name"
        } else {
            val date = SimpleDateFormat("MM-dd-yy", Locale.US).format(stamp)
            val time = SimpleDateFormat("h:mm", Locale.US).format(stamp) +
                SimpleDateFormat("a", Locale.US).format(stamp).take(1).lowercase()
            "${name.padEnd(24)}${(if (isDir) "<DIR>" else fmt(file!!.length())).padStart(12)}  $date  ${time.padStart(6)}"
        }
    }

    private fun fmt(n: Number) = String.format(Locale.US, "%,d", n.toLong())

    private fun type(params: List<String>): DosResult {
        if (params.isEmpty()) return syntaxError()
        val sb = StringBuilder()
        for (p in params) {
            val t = resolve(p)
            if (t == null || !t.file.exists()) return fileNotFound(p)
            if (t.file.isDirectory) return if (nt) err(ACCESS_DENIED) else fileNotFound(p)
            val buf = ByteArray(MAX_TYPE_BYTES)
            var n = 0
            t.file.inputStream().use { s ->
                while (n < buf.size) {
                    val r = s.read(buf, n, buf.size - n)
                    if (r < 0) break
                    n += r
                }
            }
            val text = String(buf, 0, n, Charsets.UTF_8)
                .replace("\r\n", "\n")
                .map { if (it < ' ' && it != '\n' && it != '\t') ' ' else it }
                .joinToString("")
            sb.append(text)
            if (!text.endsWith("\n")) sb.append('\n')
        }
        return DosResult(sb.toString())
    }

    private fun md(params: List<String>): DosResult {
        if (params.isEmpty()) return syntaxError()
        val sb = StringBuilder()
        for (p in params) {
            val t = resolve(p) ?: return invalidDirectory()
            when {
                t.file.exists() || t.segs.isEmpty() ->
                    sb.append(if (nt) "A subdirectory or file $p already exists.\n" else "Unable to create directory\n")
                t.file.parentFile?.isDirectory != true -> sb.append(if (nt) "The system cannot find the path specified.\n" else "Unable to create directory\n")
                !t.file.mkdir() -> sb.append("$ACCESS_DENIED\n")
            }
        }
        return DosResult(sb.toString())
    }

    private fun rd(params: List<String>): DosResult {
        if (params.isEmpty()) return syntaxError()
        val sb = StringBuilder()
        val notRemovable = if (nt) "The directory is not empty." else "Invalid path, not directory,\nor directory not empty"
        for (p in params) {
            val t = resolve(p) ?: return invalidDirectory()
            val problem = when {
                !t.file.exists() -> if (nt) "The system cannot find the file specified." else notRemovable
                !t.file.isDirectory -> if (nt) "The directory name is invalid." else notRemovable
                t.segs.isEmpty() || cwd.take(t.segs.size) == t.segs ->
                    if (nt) "The process cannot access the file because it is being used by another process." else notRemovable
                (t.file.list()?.isNotEmpty() ?: true) -> notRemovable
                !t.file.delete() -> ACCESS_DENIED
                else -> null
            }
            if (problem != null) sb.append(problem).append('\n')
        }
        return DosResult(sb.toString())
    }

    private fun copy(params: List<String>): DosResult {
        if (params.size < 2) return syntaxError()
        val spec = resolveSpec(params[0]) ?: return invalidDirectory()
        val sources = sourceFiles(spec)
        if (sources.isEmpty()) return fileNotFound(params[0])
        val dest = resolve(params[1]) ?: return err(ACCESS_DENIED)
        val destIsDir = dest.file.isDirectory
        if (!destIsDir && sources.size > 1) return syntaxError()
        if (!destIsDir && dest.file.parentFile?.isDirectory != true) return invalidDirectory()
        val jobs = sources.map { it to if (destIsDir) File(dest.file, it.name) else dest.file }
        return runCopy(jobs, 0, 0, StringBuilder())
    }

    private fun sourceFiles(spec: Spec): List<File> {
        if (spec.pattern == null) return listOf(spec.target.file).filter { it.isFile }
        val match = globMatcher(spec.pattern)
        // The folder was checked by resolve; a file in it can still be a link that leads out
        return byName(spec.target.file.listFiles()?.filter { it.isFile && match(it.name) && isInsideRoot(it) } ?: emptyList())
    }

    /** Runs the copies from [start] on, stopping at the first one that needs an answer. */
    private fun runCopy(jobs: List<Pair<File, File>>, start: Int, done: Int, sb: StringBuilder): DosResult {
        var copied = done
        var i = start
        while (i < jobs.size) {
            val (src, dst) = jobs[i]
            when {
                realPath(src) == realPath(dst) -> sb.append("File cannot be copied onto itself\n")
                dst.isDirectory || !isInsideRoot(dst) -> sb.append("$ACCESS_DENIED\n")
                dst.exists() -> {
                    val index = i
                    val soFar = copied
                    pending = { answer ->
                        val out = StringBuilder()
                        var count = soFar
                        if (answer.startsWith("y", ignoreCase = true) && copyOne(src, dst, out)) count++
                        runCopy(jobs, index + 1, count, out)
                    }
                    sb.append("Overwrite ${dst.name} (Yes/No)? ")
                    return DosResult(sb.toString())
                }
                else -> if (copyOne(src, dst, sb)) copied++
            }
            i++
        }
        sb.append("${copied.toString().padStart(9)} file(s) copied.\n")
        return DosResult(sb.toString())
    }

    private fun copyOne(src: File, dst: File, sb: StringBuilder): Boolean = try {
        src.copyTo(dst, overwrite = true)
        true
    } catch (e: IOException) {
        sb.append("$ACCESS_DENIED\n"); false
    } catch (e: SecurityException) {
        sb.append("$ACCESS_DENIED\n"); false
    }

    private fun ren(params: List<String>): DosResult {
        if (params.size < 2) return syntaxError()
        val newName = params[1]
        if (newName.any { it in ILLEGAL_NAME_CHARS || it == '\\' } || newName.all { it == '.' }) return invalidParameter()
        if (params[0].any { it == '*' || it == '?' }) return invalidParameter()
        val old = resolve(params[0]) ?: return invalidDirectory()
        if (old.segs.isEmpty()) return err(ACCESS_DENIED)
        if (!old.file.exists()) return if (nt) fileNotFound() else duplicateName()
        val parent = old.file.parentFile ?: return err(ACCESS_DENIED)
        val clash = parent.list()?.any { it.equals(newName, ignoreCase = true) && !it.equals(old.file.name, ignoreCase = true) } ?: true
        if (clash) return duplicateName()
        return if (old.file.renameTo(File(parent, newName))) DosResult() else err(ACCESS_DENIED)
    }

    private fun del(params: List<String>): DosResult {
        if (params.isEmpty()) return syntaxError()
        return delFrom(params, 0, StringBuilder())
    }

    private fun delFrom(params: List<String>, start: Int, sb: StringBuilder): DosResult {
        for (i in start until params.size) {
            val spec = resolveSpec(params[i]) ?: return invalidDirectory()
            if (spec.pattern == null && spec.target.file.isDirectory) { sb.append("$ACCESS_DENIED\n"); continue }
            val files = sourceFiles(spec)
            if (files.isEmpty()) {
                sb.append(if (nt) "Could Not Find ${displayPath(spec.target.segs).trimEnd('\\')}\\${spec.pattern ?: params[i]}\n" else "File not found\n")
                continue
            }
            // C: is the user's real storage and there is no Recycle Bin behind it, so every DEL asks
            pending = { answer ->
                val out = StringBuilder()
                if (answer.startsWith("y", ignoreCase = true)) deleteAll(files, out)
                delFrom(params, i + 1, out)
            }
            sb.append(
                when {
                    spec.pattern == null -> "${displayPath(spec.target.segs)}, Delete (Y/N)? "
                    matchesAll(spec.pattern) -> "All files in directory will be deleted!\nAre you sure (Y/N)? "
                    else -> "${files.size} file(s) matching ${spec.pattern} in ${displayPath(spec.target.segs)} will be deleted!\nAre you sure (Y/N)? "
                }
            )
            return DosResult(sb.toString())
        }
        return DosResult(sb.toString())
    }

    private fun deleteAll(files: List<File>, sb: StringBuilder) {
        for (f in files) if (!f.delete()) sb.append("$ACCESS_DENIED\n")
    }

    private fun echo(args: String): DosResult {
        if (args.isBlank()) return DosResult(if (nt) "ECHO is on.\n" else "ECHO is on\n")
        // One separator character sits between the word and the message: the space, or the dot of "echo."
        val text = if (args[0] != '/') args.substring(1) else args
        if (text.equals("on", true) || text.equals("off", true)) return DosResult()
        return DosResult(text + "\n")
    }

    private fun date(switches: List<String>): DosResult {
        val now = Date(nowMillis())
        return if (nt) {
            val d = SimpleDateFormat("EEE MM/dd/yyyy", Locale.US).format(now)
            DosResult(if ("/t" in switches) "$d\n" else "The current date is: $d\n")
        } else {
            DosResult("Current date is ${SimpleDateFormat("EEE MM-dd-yyyy", Locale.US).format(now)}\n")
        }
    }

    private fun time(switches: List<String>): DosResult {
        val now = Date(nowMillis())
        return if (nt) {
            if ("/t" in switches) DosResult(SimpleDateFormat("HH:mm", Locale.US).format(now) + "\n")
            else DosResult("The current time is: " + SimpleDateFormat("H:mm:ss", Locale.US).format(now) + ".00\n")
        } else {
            val ampm = SimpleDateFormat("a", Locale.US).format(now).take(1).lowercase()
            DosResult("Current time is ${SimpleDateFormat("h:mm:ss", Locale.US).format(now)}.00$ampm\n")
        }
    }

    private fun tree(params: List<String>): DosResult {
        val t = resolve(params.firstOrNull() ?: ".") ?: return invalidDirectory()
        if (!t.file.isDirectory) return invalidDirectory()
        val sb = StringBuilder()
        sb.append(if (nt) "Folder PATH listing\n" else "Directory PATH listing\n")
        sb.append("Volume serial number is 4A3F-2B1C\n")
        sb.append(if (t.segs.isEmpty()) "C:.\n" else displayPath(t.segs).uppercase() + "\n")
        var lines = 0
        fun walk(dir: File, prefix: String, depth: Int) {
            val kids = byName(dir.listFiles()?.filter { it.isDirectory && !Files.isSymbolicLink(it.toPath()) } ?: emptyList())
            kids.forEachIndexed { index, kid ->
                if (lines >= TREE_MAX_LINES) return
                val last = index == kids.lastIndex
                sb.append(prefix).append(if (last) "\\---" else "+---").append(kid.name).append('\n')
                lines++
                if (depth < TREE_MAX_DEPTH) walk(kid, prefix + if (last) "    " else "|   ", depth + 1)
            }
        }
        walk(t.file, "", 0)
        if (lines == 0) sb.append("No subfolders exist \n")
        if (lines >= TREE_MAX_LINES) sb.append("(output truncated)\n")
        sb.append('\n')
        return DosResult(sb.toString())
    }

    private fun color(args: String): DosResult {
        val a = args.trim()
        if (a.isEmpty()) return DosResult(color = DEFAULT_ATTRIBUTE)
        val attr = a.toIntOrNull(16)
        if (a.length > 2 || attr == null || attr < 0) return syntaxError()
        // Same color for text and background is refused, as the real one does
        if (a.length == 2 && attr shr 4 == attr and 15) return DosResult()
        return DosResult(color = attr)
    }

    companion object {
        const val DEFAULT_ATTRIBUTE = 0x07
        const val MAX_TYPE_BYTES = 256 * 1024
        private const val ACCESS_DENIED = "Access is denied."
        private const val TREE_MAX_LINES = 1000
        private const val TREE_MAX_DEPTH = 32
        private const val ILLEGAL_NAME_CHARS = ":*?\"<>|"
        private val EXECUTABLE_SUFFIX = Regex("^\\.(exe|com|bat)(?=\\s|$)", RegexOption.IGNORE_CASE)
        private val DOT_OR_SLASH_OK = setOf("cd", "chdir", "echo", "dir", "tree", "type")
        private val ALIASES = mapOf("command" to "cmd")

        /** One line each, in the order HELP lists them. */
        private val USAGE = linkedMapOf(
            "cd" to "Displays the name of or changes the current directory.\nCD [drive:][path]",
            "chdir" to "Displays the name of or changes the current directory.\nCHDIR [drive:][path]",
            "cls" to "Clears the screen.\nCLS",
            "color" to "Sets the console colors, for example COLOR 0A.\nCOLOR [attr]",
            "copy" to "Copies one or more files to another location.\nCOPY source destination",
            "date" to "Displays the date.\nDATE",
            "del" to "Deletes one or more files, after asking.\nDEL names",
            "dir" to "Displays a list of files and subdirectories.\nDIR [path][pattern] [/W] [/P]",
            "echo" to "Displays messages.\nECHO [message]",
            "erase" to "Deletes one or more files, after asking.\nERASE names",
            "exit" to "Quits the command interpreter.\nEXIT",
            "help" to "Provides help information for commands.\nHELP [command]",
            "md" to "Creates a directory.\nMD directory",
            "mkdir" to "Creates a directory.\nMKDIR directory",
            "rd" to "Removes an empty directory.\nRD directory",
            "ren" to "Renames a file or directory.\nREN old new",
            "rename" to "Renames a file or directory.\nRENAME old new",
            "rmdir" to "Removes an empty directory.\nRMDIR directory",
            "time" to "Displays the time.\nTIME",
            "tree" to "Graphically displays the directory structure.\nTREE [path]",
            "type" to "Displays the contents of a text file.\nTYPE file",
            "ver" to "Displays the version.\nVER"
        )
    }
}
