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
    approval_bundle = args.result_bundle.with_name(args.result_bundle.stem + "-ask-to-buy.xcresult")
    if args.result_bundle.exists() or approval_bundle.exists():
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
    if selected["state"] != "Booted":
        subprocess.run(["xcrun", "simctl", "boot", selected["udid"]], check=True)
    subprocess.run(["xcrun", "simctl", "bootstatus", selected["udid"], "-b"], check=True)
    print("StoreKit test destination: " + selected["name"] + " (" + selected["udid"] + ")", flush=True)
    args.result_bundle.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(
        ["./gradlew", ":feature:iap:linkDebugFrameworkIosSimulatorArm64", "--no-daemon"],
        cwd=ROOT, check=True,
    )
    # Ask to Buy changes StoreKit's process-wide environment. Keep those scenarios
    # in a separate test-host process so they cannot affect normal payment settlement.
    approval_tests = [
        "IapRuntimeTests/StoreKitIapRuntimeTests/" + name
        for name in (
            "test_given_pending_approval_request_is_approved_expected_pending_then_one_verified_event",
            "test_given_purchase_in_flight_another_tip_is_requested_expected_second_request_rejected",
        )
    ]
    for action, bundle, selector in (
        ("test", args.result_bundle, "-skip-testing:"),
        ("test-without-building", approval_bundle, "-only-testing:"),
    ):
        subprocess.run([
            "xcodebuild", "-project", "feature/iap/swift/Tests/IapRuntimeTests.xcodeproj",
            "-scheme", "IapRuntimeTests", "-destination", "id=" + selected["udid"],
            "-derivedDataPath", str(args.derived_data.resolve()),
            "-resultBundlePath", str(bundle.resolve()),
            "-parallel-testing-enabled", "NO", "-test-timeouts-enabled", "YES",
            "-default-test-execution-time-allowance", "180",
            "-maximum-test-execution-time-allowance", "180",
            *[selector + name for name in approval_tests], action,
        ], cwd=ROOT, check=True)


if __name__ == "__main__":
    main()
