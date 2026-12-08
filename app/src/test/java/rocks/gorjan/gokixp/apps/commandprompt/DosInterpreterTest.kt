package rocks.gorjan.gokixp.apps.commandprompt

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files

class DosInterpreterTest {

    @get:Rule val tmp = TemporaryFolder()

    private lateinit var root: File
    private val launched = mutableListOf<String>()

    @Before
    fun setUp() {
        root = tmp.newFolder("c")
        File(root, "Docs").mkdir()
        File(root, "Docs/readme.txt").writeText("hello\nworld")
        File(root, "a.txt").writeText("aaa")
        File(root, "b.txt").writeText("bbbb")
        File(root, "My Stuff").mkdir()
    }

    private fun shell(era: DosEra = DosEra.XP, base: File = root) =
        DosInterpreter(base, era, mapOf("notepad" to "system.notepad", "cmd" to "system.command_prompt"), { launched.add(it) }, { 0L })

    @Test
    fun `commands and paths ignore case`() {
        val sh = shell()
        sh.execute("CD dOcS")
        assertEquals("C:\\Docs>", sh.prompt())
        assertTrue(sh.execute("TYPE README.TXT").output.startsWith("hello"))
    }

    @Test
    fun `cd handles relative absolute spaces and bare forms`() {
        val sh = shell()
        sh.execute("cd my stuff")
        assertEquals("C:\\My Stuff>", sh.prompt())
        sh.execute("cd..")
        assertEquals("C:\\>", sh.prompt())
        sh.execute("cd docs")
        sh.execute("cd \\")
        assertEquals("C:\\>", sh.prompt())
        sh.execute("cd C:\\Docs")
        assertEquals("C:\\Docs>", sh.prompt())
        assertEquals("C:\\Docs\n", sh.execute("cd").output)
    }

    @Test
    fun `cd to a missing folder is refused in the words of the era`() {
        assertEquals("Invalid directory\n", shell(DosEra.WIN98).execute("cd nope").output)
        assertEquals("The system cannot find the path specified.\n", shell(DosEra.XP).execute("cd nope").output)
    }

    @Test
    fun `cd cannot climb out of the root`() {
        val outer = tmp.newFolder("outer")
        val inner = File(outer, "root").also { it.mkdir() }
        File(outer, "secret.txt").writeText("secret")
        File(inner, "keep.txt").writeText("k")
        val sh = shell(base = inner)
        sh.execute("cd ..\\..\\..")
        assertEquals("C:\\>", sh.prompt())
        sh.execute("cd C:\\..\\..")
        assertEquals("C:\\>", sh.prompt())
        assertTrue(sh.execute("type ..\\secret.txt").output.contains("cannot find"))
        assertTrue(sh.execute("dir ..\\..").output.contains("Directory of C:\\"))
        assertTrue(sh.execute("copy ..\\secret.txt x.txt").output.contains("cannot find"))
        assertFalse(File(inner, "x.txt").exists())
    }

    @Test
    fun `a symlink leading out of the root is not followed`() {
        val outer = tmp.newFolder("outer2")
        val inner = File(outer, "root").also { it.mkdir() }
        File(outer, "secret.txt").writeText("secret")
        try {
            Files.createSymbolicLink(File(inner, "link").toPath(), outer.toPath())
        } catch (e: Exception) {
            assumeTrue("symlinks unavailable here", false)
        }
        val sh = shell(base = inner)
        assertEquals("The system cannot find the path specified.\n", sh.execute("cd link").output)
        assertEquals("C:\\>", sh.prompt())
        assertFalse(sh.execute("type link\\secret.txt").output.contains("secret\n"))
    }

    @Test
    fun `dir lists folders first with totals`() {
        val out = shell().execute("dir").output
        assertTrue(out.contains(" Directory of C:\\"))
        assertTrue(out.indexOf("Docs") < out.indexOf("a.txt"))
        assertTrue(out.contains("<DIR>          Docs"))
        assertTrue(out.contains("2 File(s)"))
        assertTrue(out.contains("7 bytes"))
        assertTrue(out.contains("2 Dir(s)"))
    }

    @Test
    fun `dir takes patterns and a missing match fails`() {
        val sh = shell()
        val out = sh.execute("dir *.TXT").output
        assertTrue(out.contains("a.txt") && out.contains("b.txt") && !out.contains("Docs"))
        assertEquals("File Not Found\n", sh.execute("dir *.zzz").output)
        assertEquals("File not found\n", shell(DosEra.WIN98).execute("dir *.zzz").output)
    }

    @Test
    fun `dir in a subfolder shows the dot entries and wide format brackets folders`() {
        val sh = shell()
        sh.execute("cd docs")
        assertTrue(sh.execute("dir").output.contains(" ..\n"))
        assertTrue(shell().execute("dir /w").output.contains("[Docs]"))
    }

    @Test
    fun `dir in the DOS era uses the short layout`() {
        val out = shell(DosEra.WIN98).execute("dir").output
        assertTrue(out.contains(" Volume in drive C is ANDROID"))
        assertTrue(out.contains("<DIR>  "))
        assertTrue(out.contains("file(s)"))
    }

    @Test
    fun `del of everything asks first and only files go`() {
        val sh = shell()
        sh.execute("cd docs")
        File(root, "Docs/x.txt").writeText("x")
        File(root, "Docs/Sub").mkdir()
        val asked = sh.execute("del *.*")
        assertTrue(asked.output.contains("All files in directory will be deleted!"))
        assertTrue(asked.output.endsWith("Are you sure (Y/N)? "))
        assertTrue(sh.awaitingAnswer)
        assertEquals("", sh.prompt())
        assertTrue(File(root, "Docs/x.txt").exists())
        sh.execute("n")
        assertTrue(File(root, "Docs/x.txt").exists())
        assertFalse(sh.awaitingAnswer)
        sh.execute("del *")
        sh.execute("Y")
        assertFalse(File(root, "Docs/x.txt").exists())
        assertFalse(File(root, "Docs/readme.txt").exists())
        assertTrue(File(root, "Docs/Sub").isDirectory)
    }

    @Test
    fun `del of one file asks first`() {
        val sh = shell()
        assertEquals("C:\\a.txt, Delete (Y/N)? ", sh.execute("del a.txt").output)
        assertTrue(sh.awaitingAnswer)
        assertTrue(File(root, "a.txt").exists())
        sh.execute("n")
        assertTrue(File(root, "a.txt").exists())
        sh.execute("del a.txt")
        sh.execute("y")
        assertFalse(File(root, "a.txt").exists())
        assertFalse(sh.awaitingAnswer)
    }

    @Test
    fun `del of a narrow pattern asks first and says how many files go`() {
        val sh = shell()
        File(root, "Docs/one.jpg").writeText("1")
        File(root, "Docs/two.JPG").writeText("2")
        val asked = sh.execute("del docs\\*.jpg")
        assertEquals("2 file(s) matching *.jpg in C:\\Docs will be deleted!\nAre you sure (Y/N)? ", asked.output)
        assertTrue(File(root, "Docs/one.jpg").exists())
        // Anything but a yes keeps the files, an empty line included
        sh.execute("")
        assertFalse(sh.awaitingAnswer)
        assertTrue(File(root, "Docs/one.jpg").exists())
        assertTrue(File(root, "Docs/two.JPG").exists())
        sh.execute("del docs\\*.jpg")
        sh.execute("yes")
        assertFalse(File(root, "Docs/one.jpg").exists())
        assertFalse(File(root, "Docs/two.JPG").exists())
        assertTrue(File(root, "Docs/readme.txt").exists())
    }

    @Test
    fun `del of several names asks for each of them`() {
        val sh = shell()
        sh.execute("del a.txt b.txt")
        assertTrue(sh.awaitingAnswer)
        val second = sh.execute("n")
        assertEquals("C:\\b.txt, Delete (Y/N)? ", second.output)
        sh.execute("y")
        assertFalse(sh.awaitingAnswer)
        assertTrue(File(root, "a.txt").exists())
        assertFalse(File(root, "b.txt").exists())
    }

    @Test
    fun `del refuses a folder and reports a missing file without asking`() {
        val sh = shell()
        assertEquals("Access is denied.\n", sh.execute("del docs").output)
        assertFalse(sh.awaitingAnswer)
        assertTrue(File(root, "Docs/readme.txt").exists())
        assertEquals("File not found\n", shell(DosEra.WIN98).execute("del nothing.txt").output)
    }

    @Test
    fun `a wildcard does not pick up a file that is a link out of the root`() {
        val outer = tmp.newFile("secret.txt").apply { writeText("secret") }
        try {
            Files.createSymbolicLink(File(root, "leak.txt").toPath(), outer.toPath())
        } catch (e: Exception) {
            assumeTrue("symlinks unavailable here", false)
        }
        val sh = shell()
        sh.execute("copy *.txt docs")
        assertTrue(File(root, "Docs/a.txt").exists())
        assertFalse(File(root, "Docs/leak.txt").exists())
        sh.execute("del *.txt")
        sh.execute("y")
        assertFalse(File(root, "a.txt").exists())
        assertEquals("secret", outer.readText())
    }

    @Test
    fun `a root that cannot be reached is an IOException`() {
        try {
            shell(base = File(root, "gone"))
            org.junit.Assert.fail("expected an IOException")
        } catch (e: java.io.IOException) {
            // The window turns this into an error box
        }
    }

    @Test
    fun `copy never overwrites without a yes`() {
        val sh = shell()
        val asked = sh.execute("copy a.txt b.txt")
        assertEquals("Overwrite b.txt (Yes/No)? ", asked.output)
        sh.execute("no")
        assertEquals("bbbb", File(root, "b.txt").readText())
        sh.execute("copy a.txt b.txt")
        val done = sh.execute("yes")
        assertEquals("aaa", File(root, "b.txt").readText())
        assertTrue(done.output.contains("1 file(s) copied."))
    }

    @Test
    fun `copy into a folder and to a new name`() {
        val sh = shell()
        assertTrue(sh.execute("copy a.txt docs").output.contains("1 file(s) copied."))
        assertEquals("aaa", File(root, "Docs/a.txt").readText())
        sh.execute("copy b.txt c.txt")
        assertEquals("bbbb", File(root, "c.txt").readText())
        assertTrue(sh.execute("copy a.txt a.txt").output.contains("cannot be copied onto itself"))
    }

    @Test
    fun `copy with a wildcard asks per clashing file`() {
        val sh = shell()
        sh.execute("md out")
        File(root, "out/a.txt").writeText("old")
        val first = sh.execute("copy *.txt out")
        assertEquals("Overwrite a.txt (Yes/No)? ", first.output)
        val rest = sh.execute("n")
        assertEquals("bbbb", File(root, "out/b.txt").readText())
        assertEquals("old", File(root, "out/a.txt").readText())
        assertTrue(rest.output.contains("1 file(s) copied."))
    }

    @Test
    fun `ren refuses a duplicate name`() {
        assertEquals("A duplicate file name exists, or the file\ncannot be found.\n", shell().execute("ren a.txt B.TXT").output)
        assertEquals("Duplicate file name or file not found\n", shell(DosEra.WIN98).execute("ren a.txt b.txt").output)
        assertEquals("aaa", File(root, "a.txt").readText())
        shell().execute("ren a.txt z.txt")
        assertTrue(File(root, "z.txt").exists())
        assertFalse(File(root, "a.txt").exists())
    }

    @Test
    fun `md and rd work and rd keeps folders that are not empty`() {
        val sh = shell()
        sh.execute("md New")
        assertTrue(File(root, "New").isDirectory)
        assertEquals("A subdirectory or file new already exists.\n", sh.execute("md new").output)
        assertEquals("The directory is not empty.\n", sh.execute("rd docs").output)
        assertTrue(File(root, "Docs").exists())
        sh.execute("rd new")
        assertFalse(File(root, "New").exists())
        sh.execute("cd docs")
        assertTrue(sh.execute("rd \\docs").output.contains("being used"))
    }

    @Test
    fun `type prints a file and rejects a missing one`() {
        assertEquals("hello\nworld\n", shell().execute("type docs\\readme.txt").output)
        assertEquals("File not found - nope.txt\n", shell(DosEra.WIN98).execute("type nope.txt").output)
    }

    @Test
    fun `unknown commands are worded per era`() {
        assertEquals("Bad command or file name\n", shell(DosEra.DOS31).execute("frobnicate").output)
        assertEquals("Bad command or file name\n", shell(DosEra.WIN98).execute("frobnicate now").output)
        for (era in listOf(DosEra.XP, DosEra.VISTA, DosEra.WIN7)) {
            assertEquals(
                "'frobnicate' is not recognized as an internal or external command,\noperable program or batch file.\n",
                shell(era).execute("frobnicate now").output
            )
        }
    }

    @Test
    fun `banner and ver follow the era`() {
        assertTrue(shell(DosEra.DOS31).banner().startsWith("Microsoft(R) MS-DOS(R) Version 6.22"))
        assertTrue(shell(DosEra.WIN98).banner().contains("Copyright Microsoft Corp 1981-1999."))
        assertTrue(shell(DosEra.XP).banner().startsWith("Microsoft Windows XP [Version 5.1.2600]"))
        assertTrue(shell(DosEra.VISTA).banner().contains("6.0.6002"))
        assertTrue(shell(DosEra.WIN7).execute("ver").output.contains("6.1.7601"))
    }

    @Test
    fun `program names launch system apps`() {
        val sh = shell()
        sh.execute("notepad")
        sh.execute("START NOTEPAD.EXE")
        sh.execute("notepad.exe")
        sh.execute("command")
        assertEquals(listOf("system.notepad", "system.notepad", "system.notepad", "system.command_prompt"), launched)
    }

    @Test
    fun `echo cls exit color and parsing odds`() {
        val sh = shell()
        assertEquals("hi there\n", sh.execute("echo hi there").output)
        assertEquals("\n", sh.execute("echo.").output)
        assertEquals("ECHO is on.\n", sh.execute("echo").output)
        assertTrue(sh.execute("CLS").clear)
        assertTrue(sh.execute("exit").exit)
        assertEquals(0x0A, sh.execute("color 0a").color)
        assertEquals(DosInterpreter.DEFAULT_ATTRIBUTE, sh.execute("color").color)
        assertEquals("", sh.execute("   ").output)
        assertEquals("C:\\>", sh.prompt())
    }

    @Test
    fun `date and time only display`() {
        assertTrue(shell().execute("date").output.startsWith("The current date is: "))
        assertTrue(shell(DosEra.WIN98).execute("time").output.startsWith("Current time is"))
    }

    @Test
    fun `tree draws the folders`() {
        val out = shell().execute("tree").output
        assertTrue(out.contains("+---Docs") && out.contains("\\---My Stuff"))
    }
}
