"""Execute the small, dependency-free examples from the coverage matrix."""

from pathlib import Path
import subprocess
import unittest


class DecisionExamplesTest(unittest.TestCase):
    def test_standalone_contracts(self):
        """Require the same executable decisions on each side of the catalog."""
        root = Path(__file__).resolve().parents[1]
        rows = (root / "verification/MATRIX.md").read_text().splitlines()
        topics = [line.split("|")[1].strip() for line in rows if "| Standalone Java example," in line]
        self.assertTrue(topics)
        for boot in (3, 4):
            for topic in topics:
                with self.subTest(boot=boot, topic=topic):
                    folder = root / "skills" / f"spring-boot-{boot}" / topic
                    subprocess.run(["java", "-ea", f"examples/good-{topic}.java"],
                                   cwd=folder, check=True, timeout=30)
