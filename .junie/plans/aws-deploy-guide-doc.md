---
sessionId: session-261130-093300-1ix7
---

# Requirements

### Overview & Goals
A step-by-step guide, given in chat, for the first manual deploy of `https://shift-cover.pinkkila.com` to AWS. It has two parts: what to do in the AWS console, and which commands to run on the EC2 instance after logging in with SSH.

The user decided **not** to save the guide in the repo. No project files change.

### Scope
#### In Scope (in chat only)
- Prerequisites:
  - a green `main` image build
  - a public GHCR package
  - the region
- AWS console:
  - EC2 `t4g.small` (Ubuntu 24.04 Arm, 20 GiB gp3)
  - Elastic IP
  - security group (22 from your own IP, 80/443 from anywhere)
  - Route 53 `A` record and CAA check
- Server:
  - OS update
  - Docker from Docker's apt repository, with log rotation and the `docker` group
  - 2 GB swap
  - clone and `.env` (password generated with `sed` + `openssl rand -hex 32`)
  - pre-flight checks
  - `pull` / `up -d` / log lines to look for
  - reboot test
- Laptop checks, day-to-day commands, troubleshooting.

#### Out of Scope
- `docs/deploy-aws.md` or any other repo change (dropped at the user's request).
- Automating the deploy (SSH from CI, Terraform, etc.).

### Functional Requirements
- Every command matches the repo:
  - compose file path `deploy/docker-compose.prod.yml`
  - project name `shift-cover-prod`
  - volume `shift-cover-prod_postgres-data`
  - image `ghcr.io/pinkkila/shift-cover`
  - tags `latest` / `sha-<short>`
  - health endpoint `/actuator/health`
  - log lines `The following 1 profile is active: "prod"`, `Started BackendApplication`, Caddy `certificate obtained successfully`
- The guide warns:
  - never run `down -v`, because it deletes `caddy-data` and the certificates
  - Postgres reads `POSTGRES_PASSWORD` only when its volume is first created
  - don't start the stack before DNS resolves (Let's Encrypt rate limits)

# Technical Design

### Current Implementation
- `deploy/docker-compose.prod.yml` runs Caddy (80/443), the app (no host ports, `mem_limit: 1g`) and Postgres 18 (no host ports, healthcheck).
- `deploy/Caddyfile` serves `shift-cover.pinkkila.com`, proxies to `app:8080` and sets the security headers.
- `.env.example` defines the required `POSTGRES_PASSWORD` and the optional `APP_TAG`.
- In `.github/workflows/ci.yml`, the `image` job builds `linux/arm64` on `ubuntu-24.04-arm` and pushes `latest` and `sha-<short>`. It runs only on `main`.
- `docs/plans/main-plan.md` (Deployment) and `docs/plans/implementation_plans/milestone-1-skeleton-and-foundations.md` (AWS steps and "Done when") describe the target state.

### Proposed Changes
- None in the repo. The guide was delivered in chat, and the user carries out the steps by hand.

# Delivery Steps

###   Step 1: AWS console setup (manual, by the user)
The instance, the fixed IP, the firewall and DNS are ready for the stack.

- Launch EC2 `t4g.small`:
  - Ubuntu 24.04, 64-bit (Arm)
  - an ED25519 `.pem` key
  - 20 GiB gp3
  - a new security group with SSH from My IP, plus HTTP and HTTPS from the internet
- Allocate an Elastic IP and associate it with the instance.
- Check the inbound rules: 22 from your own IP `/32`, 80 and 443 from `0.0.0.0/0`.
- Route 53:
  - `A` record `shift-cover` → the Elastic IP, TTL 300
  - no `AAAA` record
  - any CAA record allows `letsencrypt.org`

###   Step 2: Server setup and first start (manual, by the user, over SSH)
The stack runs at `https://shift-cover.pinkkila.com` with a valid certificate and comes back after a reboot.

- Update the OS.
- Install Docker:
  - Docker's apt repository (deb822 `docker.sources`)
  - Docker Engine and the Compose plugin
  - `daemon.json` log rotation
  - the `docker` group, then log in again
- Create the 2 GB swap file.
- Clone the repo and create `.env` with a generated `POSTGRES_PASSWORD`.
- Pre-flight checks: `dig` returns the IP, and `docker pull` gets a `linux/arm64` image.
- Start the stack with `pull` / `up -d` / `ps`.
- Check the logs for Caddy's `certificate obtained successfully` and the app's `The following 1 profile is active: "prod"`.
- Verify from the laptop:
  - `/actuator/health`
  - the security headers
  - the HTTP→HTTPS redirect
  - 8080 and 5432 closed
- Do the reboot test.