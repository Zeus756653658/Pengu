# Security Policy — Pengu

## 🔐 Project Security

Pengu is an open-source Android downloader application. We take application security, user privacy, release integrity, and responsible vulnerability disclosure seriously.

We appreciate security researchers and community members who help us keep Pengu secure.

## 📱 Supported Versions

Security updates are prioritized for the latest stable or actively maintained release.

| Version | Security Support |
|---|---|
| Latest Stable | Supported |
| Active Beta | Best-effort support |
| Older Releases | Not guaranteed |

Users are encouraged to download updates only from official Pengu distribution channels.

## 🔏 APK Signing & Release Integrity

Pengu uses a dedicated production signing identity for official release APKs.

**Signing Configuration:**
- Keystore: `Pengu-Release.jks`
- Key Alias: `pengu-release`
- Algorithm: RSA
- Key Size: 4096 bits
- Signature Schemes: V1, V2 and V3 (where supported)

**Production Certificate SHA-256:**

`A5473C2DCB1E79F945B415BB843C9A4B3D10BEE9E1B7999201201A8742A22034`

Official release builds are expected to undergo APK signature verification and ZIP alignment checks before distribution.

### Important Signing Rules

- The production keystore must never be committed to Git.
- Keystore passwords and private keys must remain confidential.
- `keystore.properties` must never be published.
- Production signing credentials must not be embedded in application source code.
- Every official release must use the authorized production signing identity.
- Never install modified or unofficial APKs from untrusted sources.

## 🛡️ Credential Protection

The following files must remain excluded from version control:

```gitignore
keystore.properties
*.jks
*.keystore
```

Signing credentials should be stored securely outside the repository.

Production signing keys must have secure offline backups. Access should be restricted to authorized maintainers.

## 🐛 Reporting a Security Vulnerability

If you discover a security vulnerability in Pengu:

1. Do not publicly disclose the vulnerability before the maintainer has had an opportunity to investigate.
2. Provide a clear description of the issue.
3. Include reproducible steps where possible.
4. Include affected versions and relevant technical details.
5. Avoid sharing passwords, private keys, personal information, or sensitive user data.

For security-sensitive reports, use GitHub's private vulnerability reporting feature if enabled for the repository.

**GitHub Security Advisories:**  
https://github.com/Zeus756653658/Pengu/security/advisories/new

For general bugs and feature requests, use GitHub Issues:

https://github.com/Zeus756653658/Pengu/issues

## 🔍 Security Review

Security-related changes should be reviewed before merging.

Release maintainers should verify:

- APK signature validity.
- Signing certificate fingerprint.
- APK integrity.
- ZIP alignment.
- Dependencies and third-party libraries.
- Android permissions and network security configuration.
- No accidental exposure of secrets or credentials.

## 🔄 Security Updates

When a security issue is confirmed, maintainers will assess its severity and work towards an appropriate fix.

Security fixes may be distributed through official GitHub releases.

Users should keep Pengu updated to receive applicable security improvements.

## 📜 Responsible Disclosure

We support responsible disclosure and appreciate good-faith security research.

Please avoid:
- Accessing other users' private data.
- Disrupting services or infrastructure.
- Publishing exploit details before coordinated disclosure.
- Uploading malicious files or payloads.

## 📄 Disclaimer

This security policy describes the project's intended security practices. It does not guarantee that Pengu is free from vulnerabilities.

---

**Project:** Pengu Android Downloader  
**Repository:** https://github.com/Zeus756653658/Pengu  
**Maintained by:** Pengu Project Maintainers

*Last Updated: December 9, 2026*
