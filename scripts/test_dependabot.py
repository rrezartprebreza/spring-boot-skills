"""Check the repository's dependency-update grouping policy."""

from pathlib import Path
import unittest

import yaml


ROOT = Path(__file__).resolve().parents[1]


class DependabotPolicyTest(unittest.TestCase):
    def setUp(self):
        self.config = yaml.safe_load((ROOT / ".github/dependabot.yml").read_text())

    def test_weekly_groups_keep_major_and_security_updates_separate(self):
        """Keep major updates separate with only the documented broken-transport exception."""
        self.assertEqual(self.config["version"], 2)
        updates = self.config["updates"]
        self.assertCountEqual([item["package-ecosystem"] for item in updates],
                              ["github-actions", "npm", "pip", "maven"])
        for update in updates:
            with self.subTest(ecosystem=update["package-ecosystem"]):
                self.assertEqual(update["schedule"]["interval"], "weekly")
                self.assertEqual(update["open-pull-requests-limit"], 5)
                expected_ignores = ([{
                    "dependency-name": "org.apache.maven.resolver:maven-resolver-transport-http",
                    "versions": ["1.9.26", "1.9.27"],
                }] if update["package-ecosystem"] == "maven" else [])
                self.assertEqual(update.get("ignore", []), expected_ignores)
                self.assertNotIn("allow", update)
                self.assertEqual(len(update["groups"]), 1)
                group = next(iter(update["groups"].values()))
                self.assertEqual(group["applies-to"], "version-updates")
                self.assertEqual(group["patterns"], ["*"])
                self.assertCountEqual(group["update-types"], ["minor", "patch"])

    def test_grouping_preserves_all_manifest_locations(self):
        """Keep all verification fixtures in one Maven update entry and retain other ecosystems."""
        updates = {item["package-ecosystem"]: item for item in self.config["updates"]}
        self.assertEqual(updates["github-actions"]["directory"], "/")
        self.assertEqual(updates["npm"]["directory"], "/website")
        self.assertEqual(updates["pip"]["directory"], "/scripts")
        fixtures = ["/" + path.parent.relative_to(ROOT).as_posix()
                    for folder in ("verification", "evaluations/codegen")
                    for path in (ROOT / folder).rglob("pom.xml") if "target" not in path.parts]
        self.assertTrue(fixtures)
        self.assertCountEqual(updates["maven"]["directories"], fixtures)


if __name__ == "__main__":
    unittest.main()
