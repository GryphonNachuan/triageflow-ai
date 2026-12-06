# Contributing & Git Workflow Guide

## 1. Branching Strategy (GitHub Flow)

- `main`: Always deployable, production-ready branch. Do not force-push to `main`.
- Feature / Fix branches: Always branch off `main` using a descriptive prefix:
  - `feat/<short-name>` — New feature (e.g., `feat/pii-masking-service`)
  - `fix/<short-name>` — Bug fix (e.g., `fix/sse-timeout`)
  - `docs/<short-name>` — Documentation updates
  - `refactor/<short-name>` — Code refactoring without behavior changes
  - `chore/<short-name>` — Tooling, dependencies, or config updates

## 2. Commit Message Convention (Conventional Commits)

Format: `<type>(<optional-scope>): <imperative summary>`

Common types:
- `feat`: A new feature
- `fix`: A bug fix
- `docs`: Documentation only changes
- `refactor`: Code change that neither fixes a bug nor adds a feature
- `test`: Adding or updating tests
- `chore`: Build process, tooling, or dependency maintenance
- `ci`: CI/CD workflow changes

Examples:
- `feat(pipeline): add regex-based PII masking service`
- `fix(frontend): prevent SSE reconnect loop on auth expiry`
- `chore(repo): initialize GitHub engineering templates`

## 3. Pull Request Workflow

1. Create a branch from latest `main`: `git checkout -b feat/your-feature`
2. Keep commits atomic and well-scoped.
3. Push your branch and open a PR using the repository PR template (`gh pr create`).
4. Squash-merge into `main` after review/checks pass, and delete the feature branch.

## 4. Security & Secrets Hygiene

- Never commit `.env`, API keys, JWT secrets, or database passwords.
- Use `.env.example` as the committed template with placeholder values only.
