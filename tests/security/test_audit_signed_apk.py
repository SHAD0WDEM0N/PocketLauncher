import io
import struct
import sys
import tempfile
import unittest
from pathlib import Path
import xml.etree.ElementTree as ET
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parents[2] / "scripts"))
import audit_signed_apk as gate

A=gate.ANDROID
class SecurityGateTest(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.apk=Path(self.temp.name)/"app.apk"
        self.manifest=Path(self.temp.name)/"manifest.xml"
        self.root=ET.Element("manifest",{"package":gate.PACKAGE,A+"versionCode":"56",A+"versionName":"0.24.7"})
        ET.SubElement(self.root,"uses-sdk",{A+"minSdkVersion":"26",A+"targetSdkVersion":"36"})
        for permission in gate.EXPECTED_PERMISSIONS:
            ET.SubElement(self.root,"uses-permission",{A+"name":permission})
        ET.SubElement(self.root,"permission",{A+"name":gate.INTERNAL_PERMISSION,A+"protectionLevel":"signature"})
        self.app=ET.SubElement(self.root,"application",{A+"allowBackup":"false"})
        for (kind,name),permission in gate.EXPORTED.items():
            fields={A+"name":name,A+"exported":"true"}
            if permission:fields[A+"permission"]=permission
            ET.SubElement(self.app,kind,fields)
        ET.SubElement(self.app,"provider",{A+"name":"androidx.core.content.FileProvider",A+"authorities":gate.PACKAGE+".updates",A+"exported":"false",A+"grantUriPermissions":"true"})
        ET.SubElement(self.app,"provider",{A+"name":"androidx.startup.InitializationProvider",A+"authorities":gate.PACKAGE+".androidx-startup",A+"exported":"false"})
        elf=bytearray(64);elf[:6]=b"\x7fELF\x02\x01";struct.pack_into("<HH",elf,16,3,183)
        assets=io.BytesIO()
        with zipfile.ZipFile(assets,"w") as z:z.writestr("runtime.txt","test")
        with zipfile.ZipFile(self.apk,"w") as z:
            for lib in gate.LIBS:z.writestr("lib/arm64-v8a/"+lib,bytes(elf))
            for core in gate.CORE_IDS:z.writestr("assets/licenses/"+core+"-source.txt","https://github.com/example/"+core+"/tree/"+"a"*40)
            z.writestr("assets/ppsspp-system.zip",assets.getvalue())

    def run_audit(self):
        ET.ElementTree(self.root).write(self.manifest,encoding="utf-8")
        return gate.audit(self.apk,self.manifest)

    def test_expected_surface(self):
        report=self.run_audit()
        self.assertEqual(report["security_surface_gate"],"PASS")
        self.assertEqual(len(report["native_libraries"]),18)
        self.assertEqual(set(report["core_source_notices"]),{"mgba","fceumm","bsnesmercury","blastem","gearsystem","pcsx","ppsspp","flycast","mupen64","dolphin","beetlepce","beetlengp","beetlewswan","melondsds","yabasanshiro"})

    def test_namespace_matches_gradle(self):
        """The app ID may differ from the namespace that component class names use."""
        gradle=(Path(__file__).resolve().parents[2]/"app/build.gradle.kts").read_text()
        self.assertIn('namespace  = "'+gate.NAMESPACE+'"',gradle)
        self.assertIn('applicationId = "'+gate.PACKAGE+'"',gradle)
        self.assertIn(("activity",gate.NAMESPACE+".MainActivity"),gate.EXPORTED)

    def test_unexpected_permission(self):
        ET.SubElement(self.root,"uses-permission",{A+"name":"android.permission.READ_SMS"})
        with self.assertRaisesRegex(ValueError,"Permission allowlist changed"):self.run_audit()

    def test_debuggable(self):
        self.app.set(A+"debuggable","true")
        with self.assertRaisesRegex(ValueError,"Debuggable"):self.run_audit()

    def test_exported_provider(self):
        self.app.find("provider").set(A+"exported","true")
        with self.assertRaisesRegex(ValueError,"Exported component"):self.run_audit()

    def test_cleartext(self):
        self.app.set(A+"usesCleartextTraffic","true")
        with self.assertRaisesRegex(ValueError,"Cleartext"):self.run_audit()

    def test_bundled_apk(self):
        with zipfile.ZipFile(self.apk,"a") as z:z.writestr("assets/other.apk",b"test")
        with self.assertRaisesRegex(ValueError,"Unexpected bundled installer"):self.run_audit()

    def test_restricted_legacy_core_rejected(self):
        for name in ("snes9x","genesis"):
            with zipfile.ZipFile(self.apk,"a") as z:z.writestr("lib/arm64-v8a/lib"+name+"_libretro.so",b"test")
        with self.assertRaisesRegex(ValueError,"Native library allowlist"):self.run_audit()

    def test_unexpected_native_lib(self):
        with zipfile.ZipFile(self.apk,"a") as z:z.writestr("lib/arm64-v8a/libunknown.so",b"test")
        with self.assertRaisesRegex(ValueError,"Native library allowlist"):self.run_audit()

if __name__=="__main__":
    unittest.main()
