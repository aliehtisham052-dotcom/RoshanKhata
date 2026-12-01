#!/usr/bin/env python3
"""Self-test of scripts/check_hudhud_no_dao_writes.py. Invented data only (the fixture DAO and names are made up).

    python3 -I scripts/test_check_hudhud_no_dao_writes.py

What it holds (the review's finding: the Kotlin test walks only read paths, so a DAO write added to AnswerBook or
HudhudDialogue could go unseen):
  a. the real tree is clean, by the library and by the command line (exit 0);
  b. a planted `dao.insertParty(...)` in a temp COPY of AnswerBook.kt is flagged (exit 1, file:line and name), and a MUTATION
     PROOF: with the detection removed from a copy of the script the same plant passes (exit 0), so test (b) fails without
     the detection and cannot pass by luck;
  c. a write method named in a comment, a KDoc, a nested block comment, a string, a raw string or a char literal is not a call;
  d. a wrapper (a @Transaction open fun that calls a write, and a wrapper of the wrapper) is a write, and so is a call of it;
  e. the exclusion list never holds a file whose name starts with AnswerBook or HudhudDialogue (and the script refuses one);
  plus: the write set is derived the same as scripts/gen_viewer_dao.py derives it, test directories are skipped, exit 2 on
  usage and internal problems, output never carries a source line.
"""
import contextlib
import importlib.util
import io
import pathlib
import shutil
import subprocess
import sys
import tempfile
import unittest

HERE = pathlib.Path(__file__).resolve().parent
SCRIPT = HERE / "check_hudhud_no_dao_writes.py"


def load(source=None):
    """The script as a module; `source` lets the mutation proof load an altered copy of its text."""
    if source is None:
        spec = importlib.util.spec_from_file_location("chk_no_dao", SCRIPT)
        mod = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(mod)
        return mod
    mod = type(sys)("chk_no_dao_mutant")
    mod.__file__ = str(SCRIPT)
    exec(compile(source, "chk_no_dao_mutant", "exec"), mod.__dict__)
    return mod


chk = load()

FAKE_DAO = '''package fake.data

import androidx.room.*

@Dao
interface FakeDao {
    @Insert
    suspend fun insertThing(t: Thing): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLike(t: Thing)

    @Update suspend fun updateThing(t: Thing)

    @Delete
    suspend fun deleteThing(t: Thing)

    /** read: "UPDATE" in a doc must not make this a write. */
    @Query("SELECT * FROM things WHERE id = :id")
    suspend fun thing(id: Long): Thing?

    @Query(
        "SELECT * FROM things " +
            "WHERE x = 1"
    )
    fun things(): Flow<List<Thing>>

    @Query("""
        update things set x = 1
    """)
    suspend fun bump()

    @Query("DELETE " + "FROM things")
    suspend fun wipe()

    @Query("  replace into things values (1)")
    suspend fun replaceIt()

    @Query("WITH t AS (SELECT 1) INSERT INTO things SELECT * FROM t")
    suspend fun withInsert()

    @Query("WITH t AS (SELECT replace(name, 'a', 'b') AS n FROM things) SELECT n FROM t")
    suspend fun withReplaceFunction(): List<String>

    @Transaction
    open suspend fun wrapOne(t: Thing) {
        val id = insertThing(t)
        log(id)
    }

    @Transaction
    open suspend fun wrapTwo(t: Thing) = wrapOne(t)

    @Transaction
    open suspend fun readOnlyTransaction(id: Long): Thing? {
        val a = thing(id)
        return a
    }

    @Insert suspend fun log(id: Long)
}
'''

# The two files that must always be scanned, clean.
CLEAN_BODY = "package fake.data\nclass %s {\n    suspend fun answer(dao: FakeDao, id: Long) = dao.thing(id)\n}\n"


def make_tree(root, answer_book=None, dialogue=None, extra=None, dao=FAKE_DAO):
    """A tiny tree: the fake DAO, AnswerBook.kt and HudhudDialogue.kt (and `extra` {relpath: text})."""
    data = pathlib.Path(root) / "shared/src/jvmSharedMain/kotlin/fake/data"
    data.mkdir(parents=True, exist_ok=True)
    (data / "FakeDao.kt").write_text(dao)
    (data / "AnswerBook.kt").write_text(answer_book if answer_book is not None else CLEAN_BODY % "AnswerBook")
    (data / "HudhudDialogue.kt").write_text(dialogue if dialogue is not None else CLEAN_BODY % "HudhudDialogue")
    for rel, text in (extra or {}).items():
        p = pathlib.Path(root) / rel
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(text)
    return pathlib.Path(root)


def run_lib(root, module=None):
    out = []
    code = (module or chk).run(root, min_writes=1, min_files=1, out=out.append)
    return code, "\n".join(out)


def planted(call):
    return "package fake.data\nclass AnswerBook {\n    suspend fun answer(dao: FakeDao, t: Thing) {\n        %s\n    }\n}\n" % call


class FixtureTree(unittest.TestCase):
    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.root = pathlib.Path(self._tmp.name)

    def tearDown(self):
        self._tmp.cleanup()


class DeriveWrites(FixtureTree):
    def test_every_kind_of_write_and_no_reader(self):
        make_tree(self.root)
        writes, files = chk.write_methods(self.root)
        self.assertEqual(len(files), 1)
        want = {"insertThing", "upsertLike", "updateThing", "deleteThing", "bump", "wipe", "replaceIt", "withInsert",
                "wrapOne", "wrapTwo", "log"}
        self.assertEqual(writes, want)
        for reader in ("thing", "things", "withReplaceFunction", "readOnlyTransaction"):
            self.assertNotIn(reader, writes)

    def test_real_dao_agrees_with_gen_viewer_dao(self):
        """The same set the ViewerDao generator derives (its rule loaded without running its generation)."""
        text = (HERE / "gen_viewer_dao.py").read_text()
        cut = text.index("_all, _names = write_names(src)")
        ns = {"__name__": "gen_viewer_dao_rules", "__file__": str(HERE / "gen_viewer_dao.py")}
        exec(compile(text[:cut], "gen_viewer_dao.py", "exec"), ns)
        theirs = ns["write_names"](ns["src"])[1]
        ours, files = chk.write_methods(chk.ROOT)
        self.assertEqual(ours, theirs)
        self.assertGreaterEqual(len(ours), chk.MIN_WRITES)
        self.assertTrue(any(f.name == "KhataDao.kt" for f in files))
        for name in ("insertParty", "updateParty", "insertPartyAudited", "postSale", "softDeleteEntry"):
            self.assertIn(name, ours)


class CleanTree(FixtureTree):
    def test_clean_fixture_is_ok(self):
        make_tree(self.root)
        code, said = run_lib(self.root)
        self.assertEqual(code, 0, said)
        self.assertIn("violations=0", said)
        self.assertIn("write methods found=11", said)
        self.assertIn("files scanned=2", said)

    def test_real_tree_is_clean_by_library_and_by_command_line(self):
        code = chk.run(chk.ROOT, out=lambda s: None)
        self.assertEqual(code, 0)
        proc = subprocess.run([sys.executable, "-I", str(SCRIPT)], capture_output=True, text=True, cwd=str(HERE))
        self.assertEqual(proc.returncode, 0, proc.stdout + proc.stderr)
        self.assertIn("violations=0", proc.stdout)
        self.assertEqual(proc.stderr, "")


class Planted(FixtureTree):
    def flagged(self, call, name="insertThing", line=4):
        make_tree(self.root, answer_book=planted(call))
        code, said = run_lib(self.root)
        self.assertEqual(code, 1, said)
        self.assertIn(f"AnswerBook.kt:{line} {name}", said)
        self.assertIn("violations=1", said)

    def test_plain_dao_receiver(self):
        self.flagged("dao.insertThing(t)")

    def test_renamed_receiver_and_chained_dao(self):
        self.flagged("val d = dao\n        d.insertThing(t)", line=5)
        self.flagged("db.khataDao().insertThing(t)")

    def test_safe_call_and_line_break_before_the_dot(self):
        self.flagged("dao?.insertThing(t)")
        self.flagged("dao\n            .insertThing(t)", line=5)

    def test_bare_call(self):
        self.flagged("insertThing(t)")

    def test_call_of_a_wrapper_is_a_write(self):
        self.flagged("dao.wrapTwo(t)", name="wrapTwo")
        self.flagged("dao.wrapOne(t)", name="wrapOne")

    def test_call_inside_a_string_template_is_code(self):
        self.flagged('val s = "x ${dao.insertThing(t)} y"')

    def test_in_the_dialogue_file_too(self):
        make_tree(self.root, dialogue="package fake.data\nclass HudhudDialogue {\n  suspend fun x(dao: FakeDao) { dao.wipe() }\n}\n")
        code, said = run_lib(self.root)
        self.assertEqual(code, 1)
        self.assertIn("HudhudDialogue.kt:3 wipe", said)

    def test_output_carries_ids_only(self):
        make_tree(self.root, answer_book=planted('dao.insertThing(Thing("SECRET-TEXT-9317"))'))
        code, said = run_lib(self.root)
        self.assertEqual(code, 1)
        self.assertNotIn("SECRET-TEXT-9317", said)
        self.assertNotIn("Thing(", said)


class NotACall(FixtureTree):
    def clean(self, body):
        make_tree(self.root, answer_book=planted(body))
        code, said = run_lib(self.root)
        self.assertEqual(code, 0, said)

    def test_comments(self):
        self.clean("// dao.insertThing(t) would be a write\n        val a = 1")
        self.clean("/* dao.insertThing(t) */ val a = 1")
        self.clean("/** KDoc: call dao.wipe() never. */\n        val a = 1")
        self.clean("/* outer /* nested dao.insertThing(t) */ still comment dao.wipe() */ val a = 1")

    def test_strings_and_chars(self):
        self.clean('val s = "dao.insertThing(t)"')
        self.clean('val s = "quote \\" then dao.insertThing(t)"')
        self.clean('val s = """\n        dao.insertThing(t)\n        dao.wipe()\n        """')
        self.clean("val c = '\"'; val s = \"dao.wipe()\"")

    def test_url_in_string_does_not_start_a_comment(self):
        # "http://" must not blank the rest of the line as a comment: the real call after it must still be seen.
        make_tree(self.root, answer_book=planted('val u = "http://x"; dao.wipe()'))
        code, said = run_lib(self.root)
        self.assertEqual(code, 1, said)

    def test_a_declaration_and_the_files_own_function_of_that_name(self):
        make_tree(self.root, answer_book="package fake.data\nclass AnswerBook {\n    fun wipe() = 1\n    fun x() = wipe()\n}\n")
        code, said = run_lib(self.root)
        self.assertEqual(code, 0, said)
        # ... but a qualified call is still the DAO's, whatever the file declares
        make_tree(self.root, answer_book="package fake.data\nclass AnswerBook {\n    fun wipe() = 1\n    fun x(d: FakeDao) = d.wipe()\n}\n")
        code, said = run_lib(self.root)
        self.assertEqual(code, 1, said)

    def test_maths_receivers(self):
        make_tree(self.root, answer_book=planted("val a = StrictMath.log(2.0) + Math.log(3.0) + kotlin.math.log(4.0)"))
        code, said = run_lib(self.root)
        self.assertEqual(code, 0, said)

    def test_test_directories_and_other_names_are_not_scanned(self):
        extra = {
            "shared/src/jvmSharedTest/kotlin/fake/data/HudhudWriteTest.kt": "class T { fun f(dao: FakeDao) { dao.wipe() } }\n",
            "app/src/androidTest/java/fake/HudhudOnDeviceTest.kt": "class T { fun f(dao: FakeDao) { dao.wipe() } }\n",
            "shared/src/jvmSharedMain/kotlin/fake/data/Other.kt": "class T { fun f(dao: FakeDao) { dao.wipe() } }\n",
        }
        make_tree(self.root, extra=extra)
        code, said = run_lib(self.root)
        self.assertEqual(code, 0, said)
        self.assertIn("test files skipped=2", said)
        self.assertIn("files scanned=2", said)


class MutationProof(unittest.TestCase):
    """A real plant in a temp COPY of the real AnswerBook.kt, then the same plant against a copy of the script with the
    detection removed: the planted tree must fail the real script and pass the mutant, so the check has teeth."""

    def setUp(self):
        self._tmp = tempfile.TemporaryDirectory()
        self.root = pathlib.Path(self._tmp.name)
        scanned, _, _ = chk.answer_layer_files(chk.ROOT)
        for p in scanned:
            dest = self.root / p.relative_to(chk.ROOT)
            dest.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(p, dest)
        dao = chk.ROOT / "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/KhataDao.kt"
        dest = self.root / dao.relative_to(chk.ROOT)
        dest.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(dao, dest)
        self.book = self.root / "shared/src/jvmSharedMain/kotlin/com/innovation313/roshankhata/data/AnswerBook.kt"

    def tearDown(self):
        self._tmp.cleanup()

    def plant(self):
        text = self.book.read_text()
        self.book.write_text(text + "\n\nsuspend fun plantedByTheSelfTest(dao: KhataDao, p: Party) { dao.insertParty(p) }\n")
        return next(i for i, l in enumerate(self.book.read_text().split("\n"), 1) if "plantedByTheSelfTest" in l)

    def cli(self):
        return subprocess.run([sys.executable, "-I", str(SCRIPT), "--root", str(self.root)], capture_output=True, text=True,
                              cwd=str(HERE))

    def test_copy_of_the_real_files_is_clean_then_planted_is_caught(self):
        before = self.cli()
        self.assertEqual(before.returncode, 0, before.stdout)
        line = self.plant()
        after = self.cli()
        self.assertEqual(after.returncode, 1, after.stdout)
        self.assertIn(f"AnswerBook.kt:{line} insertParty", after.stdout)
        self.assertEqual(after.stderr, "")

    def test_the_plant_passes_when_the_detection_is_removed(self):
        self.plant()
        src = SCRIPT.read_text()
        self.assertEqual(src.count("def call_sites("), 1, "the detection function moved: update this mutation")
        mutated = src.replace("def call_sites(", "def _removed_call_sites(") + (
            "\n\ndef call_sites(code, names, local_funs):\n    return []  # MUTATION: detection removed\n")
        mutant = load(mutated)
        code, said = run_lib_real(self.root, mutant)
        self.assertEqual(code, 0, "the mutant must miss the plant, else the proof proves nothing: " + said)
        genuine, said2 = run_lib_real(self.root, chk)
        self.assertEqual(genuine, 1, said2)


def run_lib_real(root, module):
    out = []
    code = module.run(root, out=out.append)
    return code, "\n".join(out)


class Exclusions(unittest.TestCase):
    def test_list_never_holds_the_two_core_files(self):
        for rel in chk.EXCLUDED:
            name = pathlib.PurePosixPath(rel).name
            self.assertFalse(name.startswith("AnswerBook"), rel)
            self.assertFalse(name.startswith("HudhudDialogue"), rel)
            self.assertTrue((chk.ROOT / rel).is_file(), "an exclusion that names no file: " + rel)

    def test_every_exclusion_has_its_reason(self):
        for rel, why in chk.EXCLUDED.items():
            self.assertGreater(len(why.split()), 4, rel)

    def test_the_script_refuses_such_an_exclusion(self):
        for rel in ("shared/x/AnswerBook.kt", "shared/x/AnswerBookFacts.kt", "shared/x/HudhudDialogue.kt"):
            mod = load()
            mod.EXCLUDED[rel] = "a reason that is long enough to read"
            code, said = run_lib_real(chk.ROOT, mod)
            self.assertEqual(code, 2, said)
            self.assertIn("may never be excluded", said)


class ExitCodes(FixtureTree):
    def cli(self, *args):
        return subprocess.run([sys.executable, "-I", str(SCRIPT), *args], capture_output=True, text=True, cwd=str(HERE))

    def test_usage_is_2(self):
        for args in (("--bogus",), ("--root",), ("--root", "a", "b")):
            proc = self.cli(*args)
            self.assertEqual(proc.returncode, 2, args)
            self.assertNotIn("Traceback", proc.stdout + proc.stderr)

    def test_no_dao_or_no_files_is_2(self):
        proc = self.cli("--root", str(self.root))
        self.assertEqual(proc.returncode, 2, proc.stdout)
        make_tree(self.root)  # a DAO of 11 writes and two files: under the real floors (50 writes, 15 files)
        proc = self.cli("--root", str(self.root))
        self.assertEqual(proc.returncode, 2, proc.stdout)
        self.assertNotIn("Traceback", proc.stdout + proc.stderr)

    def test_an_unexpected_exception_is_named_by_type_only(self):
        mod = load()

        def boom(_root):
            raise ValueError("secret path /x/y and a protected byte")

        mod.run = boom
        buf = io.StringIO()
        with contextlib.redirect_stdout(buf):
            code = mod.guarded_main([])
        self.assertEqual(code, 2)
        self.assertIn("ValueError", buf.getvalue())
        self.assertNotIn("secret path", buf.getvalue())
        self.assertNotIn("Traceback", buf.getvalue())


if __name__ == "__main__":
    unittest.main(verbosity=1)
