# Contributing

Thank you for your interest in contributing to this project!

Contributions are welcome, including bug fixes, improvements, documentation updates, and new features.

## Getting Started

### 1. Fork the repository

Create your own fork of this repository using the **Fork** button on GitHub.

Your fork will be available at:

`https://github.com/YOUR_USERNAME/yourock-aem-cloud-tooling`

### 2. Clone your fork

```bash
git clone https://github.com/YOUR_USERNAME/yourock-aem-cloud-tooling.git
cd yourock-aem-cloud-tooling
```

### 3. Configure the upstream remote

Add the original repository as an upstream remote. This allows you to synchronize your fork with the latest project changes.

```bash
git remote add upstream https://github.com/yourock-bg/yourock-aem-cloud-tooling.git
```

### 4. Create a feature branch

Always create a separate branch for your changes. Do not work directly on `main`.

```bash
git checkout -b feature/my-feature
```

### 5. Implement your changes

Make your changes following the project's development guidelines.

### 6. Build and test

Run the project build and relevant tests to ensure your changes work correctly.

### 7. Commit and push your changes

```bash
git add .
git commit -m "feat: add new functionality"
git push origin feature/my-feature
```

### 8. Open a Pull Request

Open a Pull Request on GitHub. Please follow the [pull request template](.github/PULL_REQUEST_TEMPLATE.md) when submitting a pull request!

- **Base repository:** `yourock-bg/yourock-aem-cloud-tooling`
- **Base branch:** `main`
- **Head repository:** `YOUR_USERNAME/yourock-aem-cloud-tooling`
- **Compare branch:** `feature/my-feature`

Provide a clear description of your changes and reference related issues where applicable.

## Keeping Your Fork Up to Date

Before starting new work, synchronize your local `main` branch with the original repository:

```bash
git checkout main
git fetch upstream
git merge upstream/main
git push origin main
```

Then create a new feature branch.

## Development Guidelines

- Follow the existing project architecture and coding conventions.
- Keep changes focused and avoid unrelated modifications.
- Add or update tests when introducing or modifying functionality.
- Update documentation when necessary.
- Do not commit generated files, build artifacts, credentials, or secrets.

## Commit Messages

Use clear and descriptive commit messages.

Recommended format:

`<type>: <description>`

Examples:

- `feat: add new functionality`
- `fix: resolve configuration issue`
- `docs: update installation instructions`
- `test: add unit tests`
- `refactor: simplify service implementation`

## Pull Requests

Before submitting a Pull Request:

- Ensure the project builds successfully.
- Ensure all relevant tests pass.
- Provide a clear description of the changes.
- Reference related issues where applicable.
- Keep each Pull Request focused on one logical change.

All contributions are subject to maintainer review and approval.

## Reporting Issues

Use GitHub Issues to report bugs or request features.

Please provide enough information to reproduce the issue.

## Code of Conduct

By participating in this project, you agree to follow our Code of Conduct.

Thank you for helping improve this project!
