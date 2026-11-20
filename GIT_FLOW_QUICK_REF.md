# Git Flow Quick Reference

**⚠️ IMPORTANT: This project uses Git Flow. Never commit directly to master or develop.**

## 📋 Quick Cheat Sheet

### Starting a New Feature

```bash
# 1. Update develop from remote
git checkout develop
git pull origin develop

# 2. Create feature branch
git checkout -b feature/my-awesome-feature

# 3. Work and commit
git add .
git commit -m "feat(scope): description

Details about changes
- Point 1
- Point 2

Co-authored-by: Copilot <223556219+Copilot@users.noreply.github.com>"

# 4. Push to remote
git push origin feature/my-awesome-feature

# 5. Create PR on GitHub (base: develop)
# → Go to GitHub and create Pull Request
# → Select: feature/my-awesome-feature → develop

# 6. After approval, merge on GitHub
# → Use "Create a merge commit" (--no-ff)

# 7. Delete local branch
git branch -d feature/my-awesome-feature
git push origin --delete feature/my-awesome-feature
```

### Syncing with Latest Develop Changes

```bash
# Option 1: Rebase (recommended for clean history)
git fetch origin
git rebase origin/develop

# Option 2: Merge (simpler, keeps divergence clear)
git fetch origin
git merge origin/develop
```

---

## 🌳 Branch Structure

```
master/           ← Production only (releases with tags)
  ↑ merge from release branches (--no-ff)

develop/          ← Integration branch (development)
  ↑ merge from feature branches (--no-ff)
  ↑ merge from release branches (--no-ff)

feature/*         ← New features (from develop)
bugfix/*          ← Bug fixes (from develop)
release/*         ← Release prep (from develop, merge to master + develop)
hotfix/*          ← Urgent prod fixes (from master, merge to master + develop)
```

---

## ✅ Commit Message Format

```
type(scope): subject

Body with details (optional)
- Change 1
- Change 2

Co-authored-by: Copilot <223556219+Copilot@users.noreply.github.com>
```

### Types
- `feat` - New feature
- `fix` - Bug fix
- `docs` - Documentation
- `test` - Tests
- `refactor` - Code refactoring
- `chore` - Configuration/dependencies
- `style` - Formatting
- `perf` - Performance

### Examples
```
feat(auth): implement @RequiresRole annotation
fix(reservations): handle concurrent booking conflicts
docs(readme): update quick start instructions
test(payments): add edge case tests
```

---

## 🚫 STRICT RULES

```
❌ NEVER:
  • Commit directly to master
  • Commit directly to develop
  • Merge without --no-ff
  • Push directly without PR

✅ ALWAYS:
  • Create feature branch from develop
  • Create Pull Request for review
  • Merge with --no-ff (preserves history)
  • Use annotated tags for releases
  • Delete branch after merge
```

---

## 📚 Full Documentation

For complete details, see:
- **[AGENTS.md](./AGENTS.md)** - Comprehensive Git Flow section
- **[README.md](./README.md)** - Git Flow warning
- **[DEV_SETUP.md](./DEV_SETUP.md)** - Git Flow quick reference

---

## 🆘 Troubleshooting

### "I accidentally committed to develop"
```bash
# If not pushed yet:
git reset HEAD~1              # Undo last commit
git checkout -b feature/name  # Create feature branch
git commit -m "..."           # Re-commit on feature
```

### "My branch is out of sync with develop"
```bash
git fetch origin
git rebase origin/develop
git push -f origin feature/my-branch  # Force push after rebase
```

### "I need to merge latest develop into my feature"
```bash
git fetch origin
git merge origin/develop
# Or rebase if you prefer clean history
git rebase origin/develop
```

---

**Questions? See [AGENTS.md](./AGENTS.md) for the complete Git Flow workflow guide.**
