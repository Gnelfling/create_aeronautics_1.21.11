"""Negative tests against the assembled gameplay artifact. Run after distribution.py."""
from contextlib import redirect_stdout
from io import BytesIO, StringIO
import json
import unittest
from zipfile import ZipFile

from distribution import CODE, audit, encode, pack


def read(data):
    with ZipFile(BytesIO(data)) as jar:
        return {path: jar.read(path) for path in jar.namelist()}


class DistributionTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.code = CODE.read_bytes()
        cls.files = read(cls.code)

    def check_rejected(self, changes, message):
        with redirect_stdout(StringIO()), self.assertRaisesRegex(ValueError, message):
            audit(pack(self.files | changes))

    def test_no_reserved_asset(self):
        self.check_rejected({"assets/aeronautics/icon.png": b"example"}, "Unapproved entry")

    def test_no_embedded_library(self):
        self.check_rejected({"META-INF/jars/sable.jar": b"example"}, "Unapproved entry")

    def test_recursive_audit(self):
        path = "META-INF/jars/simulated.jar"
        simulated = read(self.files[path])
        simulated["dev/ryanhcode/sable/Sable.class"] = b"example"
        self.check_rejected({path: pack(simulated)}, "Unapproved entry")

    def test_notice_required(self):
        self.check_rejected({"LICENSE.md": b""}, "Missing notice")

    def test_local_dependency_required(self):
        metadata = json.loads(self.files["fabric.mod.json"])
        metadata["depends"].pop("aeronautics_local")
        self.check_rejected({"fabric.mod.json": encode(metadata)}, "Local input")


if __name__ == "__main__":
    unittest.main()
