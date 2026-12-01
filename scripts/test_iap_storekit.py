#!/usr/bin/env python3
"""Run the unchanged native IAP runtime's StoreKit unit suite on an iOS simulator."""

import argparse
import json
from pathlib import Path
import subprocess


ROOT = Path(__file__).resolve().parents[1]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--device", help="Exact available iOS simulator UDID; defaults to an available iPhone.")
    parser.add_argument("--derived-data", type=Path, default=ROOT / "build/ios-iap-tests/DerivedData")
    parser.add_argument("--result-bundle", type=Path, default=ROOT / "build/reports/ios-iap-tests.xcresult")
    args = parser.parse_args()
    if args.result_bundle.exists():
        parser.error("Result bundle already exists; pass a new --result-bundle path.")

    devices = json.loads(subprocess.check_output(["xcrun", "simctl", "list", "devices", "available", "--json"]))
    phones = [
        device
        for runtime, entries in devices["devices"].items() if ".iOS-" in runtime
        for device in entries if device.get("isAvailable") and "iPhone" in device["name"]
    ]
    selected = next((device for device in phones if device["udid"] == args.device), None) if args.device else next(
        (device for device in phones if device["state"] == "Booted"), phones[0] if phones else None
    )
    if selected is None:
        parser.error("No matching available iPhone simulator. Install an iOS runtime or pass a listed simulator UDID.")
    args.result_bundle.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(
        ["./gradlew", ":presentation:app:linkDebugFrameworkIosSimulatorArm64", "--no-daemon"],
        cwd=ROOT, check=True,
    )
    subprocess.run(
        [
            "xcodebuild", "-project", "feature/iap/swift/Tests/IapRuntimeTests.xcodeproj",
            "-scheme", "IapRuntimeTests", "-destination", "id=" + selected["udid"],
            "-derivedDataPath", str(args.derived_data.resolve()),
            "-resultBundlePath", str(args.result_bundle.resolve()),
            "-parallel-testing-enabled", "NO", "-test-timeouts-enabled", "YES",
            "-default-test-execution-time-allowance", "30",
            "-maximum-test-execution-time-allowance", "30", "test",
        ], cwd=ROOT, check=True,
    )


if __name__ == "__main__":
    main()
