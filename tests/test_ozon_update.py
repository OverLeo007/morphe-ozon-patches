from pathlib import Path
import sys
import tempfile
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / ".github/scripts"))
import ozon_update as update


class UpdateTests(unittest.TestCase):
    def test_only_upgrades(self):
        old = ("19.48.1", 2738)
        self.assertFalse(update.newer(old, old))
        self.assertTrue(update.newer(old, ("19.48.1", 2739)))
        self.assertTrue(update.newer(old, ("19.49.0", 2740)))
        self.assertTrue(update.newer(("19.9.9", 10), ("19.10.0", 11)))
        for candidate in [("19.48.0", 2740), ("19.49.0", 2738), ("19.48.1", 2737)]:
            with self.assertRaises(ValueError):
                update.newer(old, candidate)

    def test_invalid_inputs(self):
        for version, code in [("1.2.3\nx=y", "123"), ("1.2.3", "0"), ("1.2.3", "2147483648"),
                              ("1.2.beta", "123"), ("1.2.3", "-1"), ("1.2.3", "2\nx=y")]:
            with self.assertRaises(ValueError):
                update.details(version, code)

    def test_target_round_trip(self):
        with tempfile.TemporaryDirectory() as work, patch.object(update, "TARGET", Path(work) / "Target.kt"):
            update.TARGET.write_text(update.render("19.48.2", 2739))
            self.assertEqual(update.current(), ("19.48.2", 2739))
            update.TARGET.write_text("custom target\n")
            with self.assertRaises(ValueError):
                update.current()

    def test_identity(self):
        signer = f"Signer #1 certificate SHA-256 digest: {update.SIGNER}\n"
        info = "package: name='ru.ozon.app.android' versionCode='2738' versionName='19.48.1'\nminSdkVersion:'26'\n"
        def inspect(cert, manifest):
            with patch.object(update, "tool_output", side_effect=[cert, manifest]):
                return update.inspect_apk(Path("test.apk"), Path("tools"), True)
        self.assertEqual(inspect(signer, info), ("19.48.1", 2738))
        for cert, manifest in [(signer.replace(update.SIGNER, "0"*64), info), (signer * 2, info),
                               (signer, info.replace("ozon", "other")), (signer, info.replace("26", "28")),
                               (signer, info.replace("'\nmin", "' split='config.en'\nmin"))]:
            with self.assertRaises(ValueError):
                inspect(cert, manifest)

    def test_one_installable_bundle(self):
        with tempfile.TemporaryDirectory() as work:
            folder = Path(work)
            for suffix in ("-javadoc", "-sources"):
                (folder / f"patches-1.0.0{suffix}.mpp").touch()
            with self.assertRaises(ValueError):
                update.android_bundle(folder)
            expected = folder / "patches-1.0.0.mpp"
            expected.touch()
            self.assertEqual(update.android_bundle(folder), expected)
            (folder / "patches-2.0.0.mpp").touch()
            with self.assertRaises(ValueError):
                update.android_bundle(folder)

    def test_manager_catalog(self):
        def entry(name):
            target = dict(version="19.48.2", minSdk=26, isExperimental=False,
                          versionCodes=dict(ARM64_V8A=2739, X86=2739))
            app = dict(packageName=update.PACKAGE, apkFileType="APK", targets=[target])
            return dict(name=name, compatiblePackages=[app])

        patches = [entry(name) for name in sorted(update.PATCHES)]
        candidate = ("19.48.2", 2739)
        update.check_catalog({"patches": patches}, candidate)
        with self.assertRaises(ValueError):
            update.check_catalog({"patches": patches[:-1]}, candidate)
        stale = patches[-1]["compatiblePackages"][0]["targets"][0]
        stale["versionCodes"]["X86"] = 2738
        with self.assertRaises(ValueError):
            update.check_catalog({"patches": patches}, candidate)

    def test_incomplete_or_wrong_report(self):
        report = dict(success=True, packageName=update.PACKAGE, packageVersion="19.48.1",
                      appliedPatches=sorted(update.PATCHES), failedPatches=[],
                      stepResults=[dict(step=s, success=True) for s in ["PATCHING", "REBUILDING"]])
        update.check_report(report, "19.48.1")
        for change in [dict(success=False), dict(packageName="other"), dict(packageVersion="19.47.0"),
                       dict(failedPatches=["x"]), dict(appliedPatches=sorted(update.PATCHES)[:-1]),
                       dict(appliedPatches=sorted(update.PATCHES) + ["extra"]),
                       dict(stepResults=report["stepResults"][:1]),
                       dict(stepResults=report["stepResults"] + [dict(step="OTHER", success=False)])]:
            with self.assertRaises(ValueError):
                update.check_report({**report, **change}, "19.48.1")


if __name__ == "__main__":
    unittest.main()
