import json
import shutil
import sys
import tempfile
import unittest
from pathlib import Path

ROOT=Path(__file__).resolve().parents[2]
sys.path.insert(0,str(ROOT/"scripts"))
from check_core_inventory import verify

class CoreInventoryTest(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root=Path(self.temp.name)
        for path in ("docs/core-inventory.json","app/src/main/java/com/example/pocketlauncher/engine/CoreRegistry.kt"):
            dest=self.root/path
            dest.parent.mkdir(parents=True,exist_ok=True)
            shutil.copyfile(ROOT/path,dest)
        self.inventory=self.root/"docs/core-inventory.json"

    def mutate(self,change):
        data=json.loads(self.inventory.read_text())
        change(data["cores"])
        self.inventory.write_text(json.dumps(data))

    def test_candidates_admitted_for_development_only(self):
        verify(root=self.root,built=False)
        with self.assertRaisesRegex(ValueError,"outstanding licence review"):
            verify(root=self.root,release=True,built=False)

    def test_noncommercial_rejected(self):
        self.mutate(lambda rows: rows[0].update(license="Non-commercial"))
        with self.assertRaisesRegex(ValueError,"Restricted"):
            verify(root=self.root,built=False)

    def test_unpinned_core_rejected(self):
        self.mutate(lambda rows: rows[0].update(revision="master"))
        with self.assertRaisesRegex(ValueError,"Unpinned"):
            verify(root=self.root,built=False)

    def test_missing_core_rejected(self):
        self.mutate(lambda rows: rows.pop())
        with self.assertRaisesRegex(ValueError,"registry/inventory mismatch"):
            verify(root=self.root,built=False)

    def test_missing_source_or_notice_rejected(self):
        with self.assertRaisesRegex(ValueError,"Missing primary licence"):
            verify(root=self.root,built=True)

if __name__=="__main__":
    unittest.main()
