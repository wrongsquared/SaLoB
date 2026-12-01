# Manual TODO — pick up on desktop

> **Temporary file.** Delete once the steps below are done.
> Context: branch `docs/architecture-map`, forked from `working`. Nothing committed yet.

---

## 1. Copy the new env vars into your real `.env` files

`.env` is gitignored, so this could not be done for you. Both files need:

```
POSTGRES_READONLY_USER=salob_ro
POSTGRES_READONLY_PASSWORD=<pick-something-not-reused>
```

- `backend/user-service/.env`
- `backend/food-service/.env`

Then restart the DB containers so the vars land in their environment:

```bash
cd backend
docker compose up -d postgres_user postgres_food
```

---

## 2. Create the read-only roles on your EXISTING volumes

The init script only runs on an empty data directory, so run the helper once:

```bash
./backend/scripts/create-readonly-role.sh salob-db-user
./backend/scripts/create-readonly-role.sh salob-db-food
```

---

## 3. Verify read-only actually works

```bash
docker exec -it salob-db-user psql -U salob_ro -d db_user_name
# should connect; then try:
#   SELECT 1;                                   -- works
#   CREATE TABLE nope (id int);                 -- should FAIL (permission denied)
```

If `CREATE TABLE` succeeds, stop — the role has too much privilege.

---

## 4. Commit the work (suggested split: 3 commits)

```bash
cd /home/alexander-neo-427/Projects/SaLoB

# a) docs
git add docs/TECHNICAL.md docs/ROADMAP.md
git commit -m "docs: verify technical doc against code, triage backlog roadmap"

# b) supply chain
git add backend/*/build.gradle \
        backend/*/gradle.lockfile \
        backend/*/gradle/verification-metadata.xml
git commit -m "chore(build): add gradle dependency locking and checksum verification"

# c) read-only DB roles
git add backend/docker-compose.yaml \
        backend/user-service/.env.example \
        backend/food-service/.env.example \
        backend/user-service/init \
        backend/food-service/init \
        backend/scripts/create-readonly-role.sh
git commit -m "feat(db): add read-only postgres role for tooling access"
```

Pre-commit hooks will run. If `detect-secrets` flags the dev-default
`salob_ro_password`, add it to `.secrets.baseline` or move the value to `.env`
only.

---

## 5. Remember: shared-proto republishing invalidates checksums

Services depend on `com.salob:shared-proto:0.0.1-SNAPSHOT` via Maven Local.
Every time you republish it, builds fail checksum verification until you run,
inside each affected module:

```bash
./gradlew --write-verification-metadata sha256 assemble --write-locks
```

This will happen often during the refactor. If it becomes annoying, change the
dependency to a project dependency or bump the version on publish.

---

## 6. Optional follow-ups (not done yet)

- [ ] Add `frontend/.npmrc` with `save-exact=true` (npm currently writes `^`
      on new installs, violating the AGENTS.md pinning rule).
- [ ] Pin the three floating Docker tags: `minio/minio:latest`,
      `minio/mc:latest`, `rabbitmq:3-management`, and `eclipse-temurin:25-jre`
      (ideally by digest).
- [ ] Wire **OSV-Scanner** + `npm ci` into CI / pre-push.
- [ ] Decide whether the OpenCode permission floor should also live in the repo
      (`.opencode/opencode.json`) for teammates, or stay global-only.
- [ ] Add `{ "action": "shell", "resource": "docker exec *", "effect": "ask" }`
      to the global config if you want to stop superuser psql access.

---

## 7. Delete this file

```bash
rm MANUAL_TODOS.md
```
