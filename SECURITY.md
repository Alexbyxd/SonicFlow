# Security Policy

## Supported Versions

Only the latest release line of **SonicFlow** receives security updates and fixes. Older builds are unsupported.

| Version | Supported          |
| ------- | ------------------ |
| 0.1.x   | :white_check_mark: |
| < 0.1.0 | :x:                |

> **Platform Support:** Android 7.1+ (`minSdk 25`, `targetSdk 37`).

## Reporting a Vulnerability

Please **do not** report security vulnerabilities through public GitHub Issues or Discussions.

Instead, report vulnerabilities privately using **GitHub Security Advisories**:
- **Report here:** [https://github.com/Alexbyxd/SonicFlow/security/advisories/new](https://github.com/Alexbyxd/SonicFlow/security/advisories/new)

### What to Include
To help reproduce and resolve the issue quickly, please include:
- A clear description of the vulnerability and potential impact (e.g., token/credential exposure, deep-link/OAuth hijack, unsafe intent handling, native/JNI crash).
- SonicFlow app version (`versionName` / `versionCode`), Android version, and device model.
- Step-by-step reproduction instructions or a minimal proof of concept (PoC).

### Response Timeline & Process
- **Acknowledgment:** Within **48–72 hours** of submission.
- **Status Updates:** At least every **7 days** while the report is under investigation.
- **Accepted Reports:** We will work with you to validate a fix, issue a patched release, and publish an advisory/credit (if desired) once users have had time to update.
- **Declined Reports:** If a report is out of scope (e.g., third-party upstream API behavior, public client identifiers, or requires physical/root access on the device), we will explain the reasoning before closing the advisory.
