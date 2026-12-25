# Security Scan Report (G6)

**Date:** 2026-12-25  
**Branch:** `gap/6-security-scans` (base `v6/work` `455e3c5`)  
**Label:** REAL

## 1. Secret Scans (`gitleaks 8.30.1`)

| Command | Scope | Result |
|---|---|---|
| `gitleaks git -v` (on `main` `184965b`) | 18 commits (~1.06 MB) | **0 leaks found** |
| `gitleaks git -v` (on `gap/6-security-scans`) | 19 commits (~1.08 MB) | **0 leaks found** |
| `gitleaks dir -v .` (working tree) | ~12.21 MB | **0 leaks found** |

## 2. `.gitignore` and Tracked Sensitive Files

Before G6, `.gitignore` only covered `local.properties` (missing `.vercel`, `*.jks`, `*keystore*`, `.env*`, `*.p12`, `*.pk8`, `*.pem`, `*.key`).

- Updated `.gitignore` to cover `.vercel/`, `.vercel`, `*.jks`, `*.keystore`, `*keystore*`, `keystore.properties`, `*.p12`, `*.pk8`, `*.pem`, `*.key`, `local.properties`, `.env`, `.env.*` (`!.env.example`).
- `git ls-files | grep -iE "\.vercel|\.jks|keystore|local\.properties|\.env|\.pem|\.key$|secret"` -> **0 tracked sensitive files**.

## 3. Dependency Vulnerability Scan (OSV.dev API)

- **Tool used:** Gradle `:app:dependencies --configuration releaseRuntimeClasspath` + OSV.dev batch API (`https://api.osv.dev/v1/querybatch`), reusable script at `tools/check_deps_osv.py`. (`osv-scanner`, `trivy`, `syft`, `grype` were not installed locally.)
- **Production dependencies (`releaseRuntimeClasspath`):** **104 unique resolved Maven artifacts**, **0 vulnerabilities found**.
- **Test-only dependencies (checked for G3 PR #2, not shipped in APK):**
  - `junit:junit:4.13.2`: 0 vulnerabilities
  - `org.xerial:sqlite-jdbc:3.41.2.2`: 0 vulnerabilities
  - `org.json:json:20240303`: **1 MODERATE** advisory (`GHSA-ghc9-756g-vrcv` — `JSONTokener` unbounded numeric string DoS, fixed in `20260719`). Test-only, not included in release APK; recommended bump in G3 PR #2.

## Gate Comparison
- Secrets gate (0 findings): **REAL — PASS**
- Production dependency audit (0 critical, 0 high): **REAL — PASS** (0 total across 104 artifacts)
