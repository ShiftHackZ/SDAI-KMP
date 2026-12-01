#!/usr/bin/env python3
"""Exercise the workflow's actual Bash selector against complete Git change ranges."""

import os
from pathlib import Path
import subprocess
import tempfile
import unittest


ROOT = Path(__file__).resolve().parents[1]


def detection_script():
    """Read the selector directly from the workflow so tests cannot drift from CI."""
    lines = (ROOT / ".github/workflows/project_tests.yml").read_text().splitlines()
    start = lines.index("      - name: Check complete IAP change range")
    start = lines.index("        run: |", start) + 1
    script = []
    for line in lines[start:]:
        if line and not line.startswith("          "):
            break
        script.append(line[10:] if line else "")
    return "\n".join(script) + "\n"


class IapChangeDetectionTests(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)
        self.root = Path(self.directory.name)
        self.env = {
            **os.environ,
            "GIT_CONFIG_GLOBAL": os.devnull,
            "GIT_CONFIG_NOSYSTEM": "1",
            "GIT_AUTHOR_NAME": "CI fixture",
            "GIT_AUTHOR_EMAIL": "ci@example.invalid",
            "GIT_COMMITTER_NAME": "CI fixture",
            "GIT_COMMITTER_EMAIL": "ci@example.invalid",
        }
        self.git("init", "-q")
        self.write("seed.txt", "Initial tree\n")
        self.base = self.commit()

    def git(self, *arguments):
        return subprocess.check_output(
            ["git", *arguments], cwd=self.root, env=self.env, stderr=subprocess.PIPE,
        ).decode().strip()

    def write(self, path, content):
        destination = self.root / path
        destination.parent.mkdir(parents=True, exist_ok=True)
        destination.write_text(content)

    def commit(self):
        self.git("add", ".")
        self.git("-c", "commit.gpgsign=false", "commit", "-qm", "Fixture change")
        return self.git("rev-parse", "HEAD")

    def detect(self, base=None, event="pull_request"):
        output = self.root / "output"
        summary = self.root / "summary"
        output.write_text("")
        summary.write_text("")
        head = self.git("rev-parse", "HEAD")
        base = self.base if base is None else base
        subprocess.run(
            ["bash", "-e", "-o", "pipefail", "-c", detection_script()],
            cwd=self.root,
            env={
                **self.env,
                "EVENT_NAME": event,
                "PR_BASE_SHA": base,
                "PR_HEAD_SHA": head,
                "PUSH_BASE_SHA": base,
                "PUSH_HEAD_SHA": head,
                "RUNNER_TEMP": str(self.root),
                "GITHUB_OUTPUT": str(output),
                "GITHUB_STEP_SUMMARY": str(summary),
            },
            check=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE,
        )
        return output.read_text().strip(), summary.read_text()


    def test_given_iap_sources_when_range_checked_expected_iap_checks_run(self):
        # Given
        paths = (
            "feature/iap/src/iosMain/kotlin/IosIapGateway.kt",
            "feature/iap/swift/AppBridge/StoreKitIapRuntime.swift",
            "feature/iap/src/iosTest/kotlin/IosIapGatewayTest.kt",
            "presentation/donate/src/commonMain/kotlin/DonateScreen.kt",
            "presentation/donate/src/iosTest/kotlin/IosDiModuleTest.kt",
            "domain/src/commonMain/kotlin/com/example/entity/IapProduct.kt",
            "domain/src/commonMain/kotlin/com/example/entity/TipProducts.kt",
            "domain/src/commonMain/kotlin/com/example/gateway/IapGateway.kt",
            "domain/src/commonMain/kotlin/com/example/usecase/donate/PurchaseTipUseCaseImpl.kt",
            "scripts/test_iap_change_detection.py",
            "scripts/test_iap_storekit.py",
        )
        for path in paths:
            with self.subTest(path=path):
                self.write(path, "changed\n")
                self.commit()
                # When
                output, summary = self.detect()
                # Then
                self.assertEqual("has-iap-changes=true", output)
                self.assertIn(path, summary)

    def test_given_native_wiring_when_iap_reference_added_or_removed_expected_iap_checks_run(self):
        for path, content in (
            ("app/ios/iosApp/AIStableDiffusionIOSApp.swift", "installIosIapRuntime(koin)\n"),
            ("app/ios/iosApp.xcodeproj/project.pbxproj", "StoreKitIapRuntime.swift in Sources\n"),
            ("app/ios/iosApp.xcodeproj/project.pbxproj", "com.apple.InAppPurchase = { enabled = 1; };\n"),
            ("presentation/app/build.gradle.kts", 'export(project(":feature:iap"))\n'),
            ("settings.gradle.kts", 'include(":feature:iap")\n'),
            ("presentation/app/src/commonMain/kotlin/KoinBootstrap.kt", "iapModule,\n"),
        ):
            with self.subTest(path=path):
                for value in (content, "unrelated configuration\n"):
                    # Given
                    self.base = self.git("rev-parse", "HEAD")
                    self.write(path, value)
                    self.commit()
                    # When
                    output, _ = self.detect()
                    # Then
                    self.assertEqual("has-iap-changes=true", output)

    def test_given_mnn_and_work_only_changes_when_range_checked_expected_iap_checks_skipped(self):
        # Given
        for path in (
            "feature/mnn/swift/Sources/Bridge.swift",
            "scripts/build_mnn_ios.py",
            "feature/work/src/iosMain/kotlin/Worker.kt",
            "domain/src/commonMain/kotlin/com/example/usecase/generation/Generate.kt",
            "README.md",
        ):
            self.write(path, "MNN background work\n")
        self.commit()
        # When
        output, _ = self.detect()
        # Then
        self.assertEqual("has-iap-changes=false", output)

    def test_given_unchanged_iap_wiring_when_unrelated_reference_added_expected_iap_checks_skipped(self):
        # Given
        path = "presentation/app/build.gradle.kts"
        self.write(path, 'export(project(":feature:iap"))\n')
        self.base = self.commit()
        self.write(path, 'export(project(":feature:iap"))\nexport(project(":feature:civitai"))\n')
        self.commit()
        # When
        output, _ = self.detect()
        # Then
        self.assertEqual("has-iap-changes=false", output)

    def test_given_multi_commit_push_when_earlier_iap_change_exists_expected_iap_checks_run(self):
        # Given
        self.write("feature/iap/src/iosMain/kotlin/IosIapGateway.kt", "updated\n")
        self.commit()
        self.write("README.md", "documentation\n")
        self.commit()
        # When
        output, _ = self.detect(event="push")
        # Then
        self.assertEqual("has-iap-changes=true", output)

    def test_given_unavailable_history_when_push_checked_expected_iap_checks_run_conservatively(self):
        # Given
        missing = "0" * 40
        # When
        output, summary = self.detect(base=missing, event="push")
        # Then
        self.assertEqual("has-iap-changes=true", output)
        self.assertIn("history unavailable", summary)


if __name__ == "__main__":
    unittest.main()
