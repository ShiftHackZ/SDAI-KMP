#!/usr/bin/env python3
"""Keep native module test jobs independent of the application build."""

from pathlib import Path
import re
import unittest


ROOT = Path(__file__).resolve().parents[1]


def job_source(name):
    """Read a complete job block, including its commands, from the workflow."""
    workflow = (ROOT / ".github/workflows/project_tests.yml").read_text()
    remainder = workflow.split(f"\n  {name}:\n", 1)[1]
    return re.split(r"\n  [a-zA-Z0-9_-]+:\n", remainder, maxsplit=1)[0]


class NativeCiScopeTests(unittest.TestCase):
    def test_given_mnn_module_job_when_commands_are_selected_expected_no_application_build(self):
        # Given
        job = job_source("test-mnn")
        # When
        app_builds = re.findall(r":presentation:app:|(?:\s|[\"']):app:|app/ios/iosApp\.xcodeproj", job)
        # Then
        self.assertEqual([], app_builds)
        self.assertIn(":feature:mnn:iosSimulatorArm64Test", job)
        self.assertIn("swift test --package-path feature/mnn/swift", job)

    def test_given_iap_module_job_when_commands_are_selected_expected_only_kotlin_module_tests(self):
        # Given
        job = job_source("test-ios-iap")
        # When
        unrelated = re.findall(r":presentation:app:|(?:\s|[\"']):app:|app/ios/iosApp\.xcodeproj|build_mnn|:feature:mnn:|test_iap_storekit|xcodebuild", job)
        # Then
        self.assertEqual([], unrelated)
        self.assertIn(":feature:iap:iosSimulatorArm64Test", job)
        self.assertIn(":presentation:donate:iosSimulatorArm64Test", job)


if __name__ == "__main__":
    unittest.main()
