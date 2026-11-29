# Contributing to ResqueGrid

ResqueGrid follows standard **GitHub Flow** collaboration practices used in production engineering teams: **Issues $\rightarrow$ Feature Branches $\rightarrow$ Pull Requests $\rightarrow$ Automated CI + Code Review $\rightarrow$ Squash & Merge**.

---

## 1. Branching Strategy (GitHub Flow)

Never commit directly to `main`. Every change starts from an up-to-date `main` branch using descriptive branch prefixes:

| Prefix | Purpose | Example |
| :--- | :--- | :--- |
| `feat/` | New capability or endpoint | `feat/specialized-cad-dispatch` |
| `fix/` | Bug fix | `fix/google-maps-origin-param` |
| `docs/` | Documentation / diagrams | `docs/architecture-sequence` |
| `refactor/` | Code cleanup without behavior change | `refactor/translation-service` |
| `test/` | Unit / integration tests | `test/voice-queue-dlq` |
| `chore/` | Build, CI, Docker, or config maintenance | `chore/github-actions-ci` |

```bash
git checkout main
git pull origin main
git checkout -b feat/your-feature-name
```

---

## 2. Commit Message Convention

We follow [Conventional Commits](https://www.conventionalcommits.org/):

```text
<type>(optional-scope): <short imperative summary>
```

Examples:
- `feat(dispatch): prioritize category-matched rescue units`
- `fix(ui): switch basemap tiles from Carto to OpenStreetMap`
- `test(service): verify RabbitMQ DLQ routing on listener failure`
- `docs: add sequence diagram for incident resolution redirection`

---

## 3. Local Verification Before Opening a PR

1. Run the full JUnit 5 + Mockito test suite:
   ```bash
   mvn clean test
   ```
2. Verify Docker Compose configuration:
   ```bash
   docker compose config -q
   ```
3. Do not commit secrets, `.env` files, IDE metadata (`.idea/`), or build outputs (`target/`).

---

## 4. Pull Request & Review Lifecycle

1. Push your branch and open a Pull Request targeting `main`:
   ```bash
   git push -u origin feat/your-feature-name
   ```
2. Fill out the **Pull Request Template** (Summary, Linked Issue `Closes #<num>`, Change Type, Verification checklist).
3. Wait for **GitHub Actions (`ResqueGrid CI`)** to compile and pass all tests automatically.
4. Address any **Code Review** inline comments from `@MSACE` (or teammates) by pushing follow-up commits to the same branch.
5. Once approved and all checks are green, use **Squash and merge** to keep `main` history clean, then delete the merged feature branch.
