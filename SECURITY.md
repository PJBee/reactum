# Security

Reactum has no network access: the manifest declares no `INTERNET` permission,
and the app ships no analytics, advertising, or tracking SDKs. Your library
stays on the device except where you send an image yourself or where Android's
own device backup is enabled. See `docs/privacy-policy.md`.

The release signing key is kept offline, outside this repository. CI builds
releases only from stored secrets; no key material is committed.

## Reporting a vulnerability

Please report security issues privately through GitHub's private vulnerability
reporting for this repository (Security tab, "Report a vulnerability") rather
than opening a public issue. Include the version and a description of the
issue. There is no paid disclosure program.
