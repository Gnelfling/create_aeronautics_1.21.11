"""Run after release.py. Check the installer and exact production JAR before upload."""
import json
import unittest
from io import BytesIO
from zipfile import ZipFile
from release import JAR, OUT, VERSION, validate, pack


class ReleaseTest(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.jar = JAR.read_bytes()
        with ZipFile(BytesIO(cls.jar)) as z:
            cls.files = {n:z.read(n) for n in z.namelist()}

    def test_bootstrap_and_compat_sources(self):
        validate(self.jar)
        with ZipFile(BytesIO(self.files["META-INF/compat-sources.zip"])) as src:
            for module in ("conditions", "data", "models"):
                self.assertTrue(any(n.startswith("porting-lib/" + module + "/") for n in src.namelist()))
            self.assertTrue(any(n.endswith("/NonNullSupplier.java") for n in src.namelist()))
        for child in ["simulated", "offroad", "aeronautics"]:
            data = self.jar if child == "aeronautics" else self.files[f"META-INF/jars/{child}.jar"]
            with ZipFile(BytesIO(data)) as module:
                self.assertEqual(json.loads(module.read("fabric.mod.json"))["version"], VERSION)
                main = next(n for n in module.namelist() if n.endswith("/" + child.title() + ".class"))
                self.assertNotIn(b"NonNullSupplier", module.read(main))
                self.assertIn(b"RegistrateHolder", module.read(main))

    def test_legacy_reference_rejected(self):
        with self.assertRaises(ValueError):
            validate(pack(self.files | {"old.class": b"com/tterrag/registrate/util/nullness/NonNullSupplier"}))
        with self.assertRaises(ValueError):
            validate(pack(self.files | {"old_create.class": b"com/zurrtum/create/foundation/data/CreateRegistrate"}))
        with self.assertRaises(ValueError):
            validate(pack(self.files | {"aeronautics.refmap.json": b'{"mappings":{"x":{"a":"b{,1}:I"}}}'}))

    def test_nested_assets_rejected(self):
        key = "META-INF/jars/offroad.jar"
        with ZipFile(BytesIO(self.files[key])) as z:
            nested = {n:z.read(n) for n in z.namelist()}
        with self.assertRaises(ValueError):
            validate(pack(self.files | {key:pack(nested | {"assets/offroad/lang/test.json":b"{}"})}))

    def test_setup_is_self_contained(self):
        with ZipFile(OUT/f"Aeronautics-Fabric-{VERSION}-setup.zip") as kit:
            self.assertEqual(set(kit.namelist()), {JAR.name, "Install.jar", "INSTALL.txt", "Install-Windows.cmd", "LICENSE.md"})
            self.assertEqual(kit.read(JAR.name), self.jar)
            self.assertEqual(kit.read("Install.jar"), (OUT/"Install.jar").read_bytes())


if __name__ == "__main__":
    unittest.main()
