# Security policy

## Reporting a vulnerability

Please **do not open a public issue** for a security problem.

Report it privately instead: on this repository, open **Security → Report a vulnerability**. Include what you found, how to reproduce it, and what an attacker could do with it.

You will get a reply as soon as possible. Please give us reasonable time to fix the problem before you tell anyone else about it.

## Scope

In scope:

- the code in this repository
- the live system at https://ronsm-api.onrender.com

Out of scope: denial-of-service tests, spam, social engineering, and tests that touch other people's accounts or data. Test only with accounts you created yourself.

## How the system is protected

- **No secrets in the repository.** Every key and password is an environment variable on the host. GitHub secret scanning with push protection blocks commits that contain one.
- **Passwords are never stored as typed**, only as one-way hashes. Sign-in attempts and password-reset emails are rate-limited.
- **Payments are verified on the server** with the payment provider before any premium content opens.
- **Files are reached only through short-lived signed links**, and only staff can upload them.
- **Every response carries security headers**, and every administrative action is written to an audit log.
- **Dependencies are watched** by Dependabot alerts.
