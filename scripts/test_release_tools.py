import json
from pathlib import Path
import tempfile
import unittest
import zipfile
import re
import xml.etree.ElementTree as ET
import yaml

import catalog_maintenance
import package_release


class ReleaseToolsTest(unittest.TestCase):
    def test_contract_packaging_avoids_resolver_cache_regression(self):
        """Keep the temporary transport workaround and cold-cache packaging check together."""
        root = package_release.ROOT
        ns = {"m": "http://maven.apache.org/POM/4.0.0"}
        pom = ET.parse(root / "verification/contracts/pom.xml").getroot()
        plugin = next(p for p in pom.findall("m:build/m:plugins/m:plugin", ns)
                      if p.findtext("m:artifactId", namespaces=ns) == "spring-cloud-contract-maven-plugin")
        transport = next(d for d in plugin.findall("m:dependencies/m:dependency", ns)
                         if d.findtext("m:artifactId", namespaces=ns) == "maven-resolver-transport-http")
        self.assertEqual(transport.findtext("m:version", namespaces=ns), "1.9.25")
        self.assertEqual({g.text for g in plugin.findall("m:executions/m:execution/m:goals/m:goal", ns)},
                         {"generateTests", "convert", "generateStubs"})
        workflow = yaml.load((root / ".github/workflows/validate.yml").read_text(), Loader=yaml.BaseLoader)
        command = next(step["run"] for step in workflow["jobs"]["behavior"]["steps"]
                       if "verification/contracts/pom.xml" in step.get("run", ""))
        self.assertIn('-Dmaven.repo.local="${{ runner.temp }}/contract-repository"', command)
        self.assertTrue(command.endswith("clean verify"))
        self.assertNotIn("skip", command.lower())

    def test_inventory_baselines_match_fixture_poms(self):
        root = package_release.ROOT
        record = catalog_maintenance.check(root)
        ns = {"m": "http://maven.apache.org/POM/4.0.0"}
        for fixture in ("behavior", "ai", "security", "workflows", "contracts"):
            pom = ET.parse(root / f"verification/{fixture}/pom.xml").getroot()
            self.assertEqual(pom.findtext("m:properties/m:boot.version", namespaces=ns), record["baselines"]["4"]["boot"])
            boot3 = next(p for p in pom.findall("m:profiles/m:profile", ns) if p.findtext("m:id", namespaces=ns) == "boot3")
            self.assertEqual(boot3.findtext("m:properties/m:boot.version", namespaces=ns), record["baselines"]["3"]["boot"])

    def test_documented_fixtures_match_inventory(self):
        """Keep example versions independent, but enforce claims about our own fixtures."""
        root = package_release.ROOT
        baselines = catalog_maintenance.check(root)["baselines"]
        for boot, baseline in baselines.items():
            version = baseline["boot"]
            for skill in (root / f"skills/spring-boot-{boot}").glob("*/SKILL.md"):
                for claim in re.findall(r"fixture (?:targets|pairs)\s+Boot ([\d.]+) with", skill.read_text()):
                    self.assertEqual(version, claim, str(skill))
            fixture = "boot3" if boot == "3" else "loan-service"
            pom = ET.parse(root / f"evaluations/codegen/fixtures/{fixture}/pom.xml")
            self.assertEqual(pom.findtext("{*}parent/{*}version"), version)
        self.assertIn(f"CI runs Boot {baselines['3']['boot']} and Boot {baselines['4']['boot']}",
                      (root / "README.md").read_text())
        ai = ET.parse(root / "verification/ai/pom.xml").findtext("{*}properties/{*}spring-ai.version")
        mcp = ET.parse(root / "verification/spring-boot-4-mcp/pom.xml")
        self.assertEqual(ai, mcp.findtext("{*}properties/{*}spring-ai.version"))
        self.assertEqual(baselines["4"]["boot"], mcp.findtext("{*}parent/{*}version"))
        self.assertIn(f"<version>{ai}</version>", (root / "skills/spring-boot-4/spring-ai-integration/SKILL.md").read_text())

    def test_model_runs_are_separate_from_pr_checks(self):
        """Never expose live evaluation credentials or transcript artifacts on pull requests."""
        root = package_release.ROOT
        workflow = yaml.load((root / ".github/workflows/skill-quality.yml").read_text(), Loader=yaml.BaseLoader)
        self.assertEqual(list(workflow["on"]), ["workflow_dispatch"])
        job = workflow["jobs"]["skill-quality"]
        self.assertEqual(job["if"], "github.ref == 'refs/heads/main'")
        self.assertEqual(job["environment"], "skill-evaluations")
        self.assertNotIn("secrets.", str(job.get("env")))
        self.assertEqual([step["name"] for step in job["steps"] if "secrets." in str(step)],
                         ["Evaluate reviewed cases"])
        self.assertEqual(job["steps"][-1]["with"]["path"], "evaluations/codegen/results/*/summary.json")

    def test_workflows_pin_actions_and_release_requires_manual_main_run(self):
        root = package_release.ROOT
        for path in (root / ".github/workflows").glob("*.yml"):
            workflow = yaml.load(path.read_text(), Loader=yaml.BaseLoader)
            for job in workflow["jobs"].values():
                for step in job.get("steps", []):
                    if "uses" in step:
                        self.assertRegex(step["uses"], r"^[\w.-]+/[\w.-]+@[a-f0-9]{40}$")
        release = yaml.load((root / ".github/workflows/release.yml").read_text(), Loader=yaml.BaseLoader)
        self.assertEqual(set(release["on"]), {"workflow_dispatch"})
        self.assertEqual(release["jobs"]["package"]["if"], "github.ref == 'refs/heads/main'")

    def test_inventory_has_both_versions_and_detects_content_drift(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            (root / "verification").mkdir()
            (root / "verification/MATRIX.md").write_text("| sample | No | No |\n")
            for boot in (3, 4):
                skill = root / f"skills/spring-boot-{boot}/sample"
                skill.mkdir(parents=True)
                (skill / "SKILL.md").write_text("Original")
            entries = catalog_maintenance.inventory(root)
            self.assertEqual([item["boot"] for item in entries], [3, 4])
            (root / "verification/compatibility.json").write_text(json.dumps({
                "inventory_reviewed_on": "2026-12-10", "skills": entries}))
            catalog_maintenance.check(root)
            (skill / "SKILL.md").write_text("Changed")
            with self.assertRaisesRegex(ValueError, "drift"):
                catalog_maintenance.check(root)

    def test_archives_are_reproducible_and_do_not_mix_boot_trees(self):
        with tempfile.TemporaryDirectory() as folder:
            first, second = Path(folder) / "first", Path(folder) / "second"
            self.assertEqual(package_release.package("1.7.0", first), package_release.package("1.7.0", second))
            for boot in (3, 4):
                with zipfile.ZipFile(first / f"spring-boot-{boot}-skills-1.7.0.zip") as archive:
                    names = archive.namelist()
                    self.assertIn(f"skills/spring-boot-{boot}/secure-file-storage/SKILL.md", names)
                    self.assertIn(f"skills/spring-boot-{boot}/api-contract-testing/SKILL.md", names)
                    self.assertFalse(any(f"skills/spring-boot-{7-boot}/" in name for name in names))
                    self.assertFalse(any("results/" in name or "__pycache__" in name for name in names))

    def test_mismatched_versions_are_rejected_before_output(self):
        with tempfile.TemporaryDirectory() as folder:
            output = Path(folder) / "output"
            with self.assertRaises(ValueError):
                package_release.package("9.9.9", output)
            self.assertFalse(output.exists())

    def test_symlinked_skill_content_is_rejected(self):
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            base = root / "skills/spring-boot-3/sample"
            base.mkdir(parents=True)
            (base / "linked").symlink_to(root / "outside")
            with self.assertRaisesRegex(ValueError, "symlink"):
                package_release.release_files(root, 3)

    def test_explicit_sources_and_tree_ancestors_reject_symlinks(self):
        """Reject links in listed guides and in every selected tree's ancestor chain."""
        for relative in ("README.md", "verification/MATRIX.md", "verification",
                         "skills", "templates", "specialists"):
            with self.subTest(relative=relative), tempfile.TemporaryDirectory() as folder:
                root = Path(folder) / "checkout"
                link = root / relative
                link.parent.mkdir(parents=True)
                target = Path(folder) / "outside"
                if relative.endswith(".md"):
                    target.write_text("Must not be packaged")
                else:
                    target.mkdir()
                link.symlink_to(target)
                with self.assertRaisesRegex(ValueError, "symlink"):
                    package_release.release_files(root, 3)

    def test_manifest_symlinks_are_rejected_before_output(self):
        """Manifest reads must obey the same source boundary as archive payloads."""
        for relative in ("plugins", "plugins/spring-boot-3-skills/.codex-plugin/plugin.json"):
            with self.subTest(relative=relative), tempfile.TemporaryDirectory() as folder:
                root = Path(folder) / "checkout"
                link = root / relative
                link.parent.mkdir(parents=True)
                target = Path(folder) / "outside"
                target.write_text('{"version": "1.7.0"}')
                link.symlink_to(target)
                output = Path(folder) / "dist"
                with self.assertRaisesRegex(ValueError, "symlink"):
                    package_release.package("1.7.0", output, root)
                self.assertFalse(output.exists())

    def test_archive_exclusions_are_relative_to_checkout(self):
        """Checkout directory names must not remove distributable skill files."""
        for parent in ("results", "target", "__pycache__"):
            with self.subTest(parent=parent), tempfile.TemporaryDirectory() as folder:
                root = Path(folder) / parent / "checkout"
                expected = set()
                for tree in ("skills/spring-boot-3", "templates/spring-boot-3", "specialists"):
                    base = root / tree
                    base.mkdir(parents=True)
                    (base / "guide.md").write_text("Included")
                    expected.add(f"{tree}/guide.md")
                    for excluded in ("results", "target", "__pycache__"):
                        (base / excluded).mkdir()
                        (base / excluded / "private.txt").write_text("Excluded")
                    (base / "cached.pyc").write_bytes(b"Excluded")
                selected = {p.relative_to(root).as_posix() for p in package_release.release_files(root, 3)}
                self.assertTrue(expected.issubset(selected))
                self.assertFalse(any(p.endswith(("private.txt", ".pyc")) for p in selected))


if __name__ == "__main__":
    unittest.main()
