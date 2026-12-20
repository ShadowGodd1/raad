# Security Policy

Raad is built around local encryption and an offline-only design. We take security reports
seriously and appreciate responsible disclosure.

## Supported versions

| Version | Supported |
|---|---|
| 1.0.x | Yes (current release) |

## Reporting a vulnerability

**Do not open a public issue for security problems.**

Once the repository is published on GitHub, use **Security → Advisories → Report a vulnerability**
(GitHub private vulnerability reporting) on the repository. Include:

- a description of the issue and its impact;
- steps to reproduce, or a proof of concept that does not contain personal data;
- affected version and Android version/device type;
- any suggested fix or mitigation.

You can expect an acknowledgement within a few days. We will keep the report private while we
investigate, prepare a fix and coordinate a disclosure date with you. Credit will be given in the
release notes and advisory unless you prefer otherwise.

## In scope

- Database/key handling: SQLCipher usage, Argon2id/PBKDF2/HKDF key derivation, recovery-key
  envelopes, Android Keystore wrapping, biometric envelope handling.
- Authentication: passcode verification, lockout counters, lock-screen bypass, private-entry gate
  and re-authentication bypasses.
- Backup and import safety: `.akos` container parsing, KDF/limit enforcement, zip/attachment limits,
  merge/restore logic, path traversal, malformed inputs.
- Local data exposure: exports, widgets, notifications, recents preview, screenshot protection,
  clipboard behavior, backup rules, logging of sensitive content.
- Privacy claims: any code path that sends data over the network or requests the `INTERNET`
  permission (both are architectural violations).
- Dependency vulnerabilities affecting the shipped app.

## Out of scope

- Attacks that require a rooted device, a modified OS, an unlocked bootloader or debugger access
  to a running unlocked process, unless they bypass a documented protection.
- Physical coercion or forgetting the passcode without a recovery key or backup (by design, Raad
  cannot recover data without them).
- Denial of service through extremely large unexpected files beyond the documented import limits
  (report those separately if they crash the app rather than being rejected).
- Third-party app store or distribution packaging issues outside this repository.
- Social engineering of the user or maintainer.

## Design notes relevant to triage

- Raad does not request the `INTERNET` permission. There is no account, telemetry, analytics, ads
  or remote AI. Any claim or code doing otherwise is a bug.
- App Lock is optional and off by default in onboarding; database encryption stays on regardless.
- Private entries are UI-gated within the same encrypted database; they are not a separate vault
  and the app's UI copy says so.
- Flash storage cannot guarantee forensic erasure; the app documents this for deletion flows.
- Release keystores and signing passwords are never stored in this repository. Maintainers must
  configure CI secrets or a local untracked `keystore.properties`.

## Safe harbor

We support good-faith security research that respects users' privacy and data, avoids service
disruption, and gives us reasonable time to fix an issue before public disclosure.
