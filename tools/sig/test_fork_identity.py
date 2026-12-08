"""Packaging invariants for the experimental fork; no release signing identity is provisioned."""
import re
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


class ForkIdentity(unittest.TestCase):
    def test_debug_is_always_a_separate_application(self):
        script = (ROOT / 'app/build.gradle').read_text(encoding='utf-8')
        self.assertRegex(script, r"debug\s*\{\s*applicationIdSuffix '\.sig'\s+resValue 'string', 'app_name', 'SIG Harness Lab'")
        self.assertRegex(script, r"if \(debugPackage\) \{[^}]+applicationIdSuffix '\.sig\.debug'", re.S)

    def test_no_official_release_variant_in_lab_fork(self):
        script = (ROOT / 'app/build.gradle').read_text(encoding='utf-8')
        self.assertIn("beforeVariants(selector().withBuildType('release')) { variant -> variant.enable = false }", script)


if __name__ == '__main__':
    unittest.main()
