# Security and operational boundaries

Never commit tokens, signing material, chat contents or device reports to this public repository.
Keep the original signing identity in the protected GitHub secret and an owner-controlled offline backup.
The signing secret must never be rotated casually: installed APKs require the same signing certificate.

Reports belong only in private GEXOR-CGDS. Use a repository-scoped, least-privilege token and retain the ability to revoke it. Report vulnerabilities privately to the repository owner; do not include credentials or user data in a public issue.

CI checks common secret patterns, scans resolved Maven runtime dependencies against OSV and verifies the signed upgrade. These are not comprehensive security guarantees. Branch protection is excluded from the current owner-approved scope.
